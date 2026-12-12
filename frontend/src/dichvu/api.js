/**
 * File: api.js
 * Muc dich: Xu ly goi API toi API Gateway (http://localhost:8080/api/v1).
 * Chuc nang: Cau hinh withCredentials: true de tu dong gui cookie HttpOnly access_token; tu dong chen header X-CSRF-Token tu cookie XSRF-TOKEN.
 */
import axios from 'axios';

const GATEWAY_BASE_URL = import.meta.env.VITE_API_GATEWAY_URL || '/api/v1';

const api = axios.create({
  baseURL: GATEWAY_BASE_URL,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Ham lay gia tri cookie bang ten
function layGiaTriCookie(name) {
  const value = `; ${document.cookie}`;
  const parts = value.split(`; ${name}=`);
  if (parts.length === 2) return parts.pop().split(';').shift();
  return null;
}

// Cac POST dong thoi phai dung chung mot lan lay token de tranh ghi de cookie.
let csrfRequest;
function layCsrfDungChung() {
  if (!csrfRequest) {
    csrfRequest = axios.get(`${GATEWAY_BASE_URL}/auth/csrf`, { withCredentials: true })
      .finally(() => { csrfRequest = null; });
  }
  return csrfRequest;
}

// Request Interceptor: Tu dong lay cookie XSRF-TOKEN va gan vao header X-CSRF-Token
api.interceptors.request.use(async (config) => {
  // Neu chua co cookie XSRF-TOKEN tren trinh duyet, chu dong lay truoc khi gui request thay doi
  let csrfToken = layGiaTriCookie('XSRF-TOKEN');
  if (!csrfToken && ['post', 'put', 'patch', 'delete'].includes(config.method?.toLowerCase())) {
    const res = await layCsrfDungChung();
    csrfToken = res.data?.token || layGiaTriCookie('XSRF-TOKEN');
  }

  if (csrfToken) {
    config.headers['X-CSRF-Token'] = csrfToken;
  }
  return config;
}, (error) => {
  return Promise.reject(error);
});

// Response Interceptor: Xu ly phien het han (401) toan cuc
api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const status = error?.response?.status;
    const url = error?.config?.url || '';
    const isAuthRequest = url.includes('/auth/') || url.includes('/users/me');
    if (status === 403 && error.response?.data?.code === 'CSRF_TOKEN_INVALID' && !error.config._csrfRetried) {
      error.config._csrfRetried = true;
      await layCsrfDungChung();
      return api.request(error.config);
    }
    if (status === 401 && !isAuthRequest) {
      try {
        localStorage.removeItem('esportking_user');
        window.dispatchEvent(new CustomEvent('esportking_session_expired'));
      } catch {
        // Bo qua loi storage
      }
    }
    return Promise.reject(error);
  }
);

export async function taiVaLuuHoaDonPdf({ paymentId, bookingId }) {
  const res = paymentId
    ? await apiDichVu.taiHoaDonTheoPayment(paymentId)
    : await apiDichVu.taiHoaDonTheoBooking(bookingId);

  const disposition = res.headers?.['content-disposition'] || '';
  const match = disposition.match(/filename="?([^"]+)"?/i);
  const fileName = match?.[1] || `HD-ESportKing-BK${bookingId || paymentId}.pdf`;

  const blob = new Blob([res.data], { type: 'application/pdf' });
  const url = window.URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.setAttribute('download', fileName);
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => window.URL.revokeObjectURL(url), 1000);
  return fileName;
}

export const apiDichVu = {
  // 1. Xac thuc & Tai khoan
  layCsrf: layCsrfDungChung,
  dangKy: (data) => api.post('/auth/register', data),
  xacMinhOtp: (data) => api.post('/auth/verify-otp', data),
  guiLaiOtp: (email) => api.post('/auth/resend-otp', { email }),
  dangNhap: (data) => api.post('/auth/login', data),
  dangXuat: () => api.post('/auth/logout'),
  layThongTinToi: () => api.get('/users/me'),
  layDanhSachNguoiDung: (params) => api.get('/users', { params }),
  capNhatTrangThaiUser: (id, status) => api.patch(`/users/${id}/status`, { status }),
  taoNguoiDungAdmin: (data) => api.post('/users', data),
  capNhatNguoiDungAdmin: (id, data) => api.put(`/users/${id}`, data),
  xoaNguoiDungAdmin: (id) => api.delete(`/users/${id}`),

  // 2. Cum san & San con
  layDanhSachCumSan: (params) => api.get('/venues', { params }),
  layChiTietCumSan: (id) => api.get(`/venues/${id}`),
  layCumSanCuaToi: () => api.get('/venues/my-venues'),
  taoCumSan: (data) => api.post('/venues', data),
  capNhatCumSan: (id, data) => api.put(`/venues/${id}`, data),
  doiTrangThaiCumSan: (id, status) => api.patch(`/venues/${id}/status`, { status }),
  taoSanCon: (venueId, data) => api.post(`/venues/${venueId}/courts`, data),
  capNhatSanCon: (id, data) => api.put(`/courts/${id}`, data),
  doiTrangThaiSanCon: (id, status) => api.patch(`/courts/${id}/status`, { status }),
  capNhatKhungGio: (id, data) => api.put(`/courts/${id}/operating-hours`, data),
  capNhatQuyTacGia: (id, data) => api.put(`/courts/${id}/price-rules`, data),

  // 3. Dat san & Kha dung
  layKhungGioKhaDung: (courtId, date) => api.get('/availability', { params: { courtId, date } }),
  layDanhSachUuDai: () => api.get('/vouchers/available'),
  layKhoVoucherCuaToi: () => api.get('/vouchers/me'),
  luuVoucherCuaToi: (code) => api.post('/vouchers/me/save', { code }),
  doiDiemLayVoucher: (code) => api.post('/vouchers/me/redeem', { code }),
  laySanYeuThichCuaToi: () => api.get('/bookings/favorites'),
  toggleSanYeuThich: (courtCode) => api.post('/bookings/favorites/toggle', { courtCode }),
  taoDonDat: (data, idempotencyKey) => api.post('/bookings', data, {
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {}
  }),
  tinhBaoGiaSan: (data) => api.post('/bookings/preview', data),
  layDonDatCuaToi: (params) => api.get('/bookings/me', { params }),
  layChiTietDonDat: (id) => api.get(`/bookings/${id}`),
  huyDonDat: (id) => api.post(`/bookings/${id}/cancel`),
  checkinDonDat: (data) => {
    const payload = typeof data === 'string' ? { token: data } : data;
    return api.post('/bookings/checkin', payload);
  },
  traSanDonDat: (id) => api.post(`/bookings/${id}/complete`),
  layDanhSachDonTheoTram: (params) => api.get('/bookings/station', { params }),
  taoYeuCauDichVuTaiSan: (bookingId, data) => api.post(`/bookings/${bookingId}/service-requests`, data),
  layDanhSachYeuCauDichVu: (params) => api.get('/bookings/service-requests', { params }),
  layYeuCauDichVuCuaToi: () => api.get('/bookings/service-requests/me'),
  capNhatTrangThaiYeuCauDichVu: (id, status) => api.patch(`/bookings/service-requests/${id}/status`, { status }),
  troChuyenTroLyAi: (data) => api.post('/bookings/assistant/chat', data, { timeout: 45000 }),
  layDonDatAdmin: (params) => api.get('/admin/bookings', { params }),
  layThongKeDonDat: (params) => api.get('/admin/statistics/bookings', { params }),

  // 4. Thanh toan
  taoThanhToan: (bookingId) => api.post('/payments', { bookingId }),
  layVietQR: (paymentId) => api.get(`/payments/${paymentId}/vietqr`),
  moPhongThanhCong: (id) => api.post(`/payments/${id}/simulate-success`),
  moPhongThatBai: (id) => api.post(`/payments/${id}/simulate-failure`),
  thuLaiThanhToan: (id) => api.post(`/payments/${id}/retry`),
  layThanhToanTheoBooking: (bookingId) => api.get(`/payments/booking/${bookingId}`),
  taiHoaDonTheoPayment: (paymentId) => api.get(`/payments/${paymentId}/invoice`, { responseType: 'blob' }),
  taiHoaDonTheoBooking: (bookingId) => api.get(`/payments/booking/${bookingId}/invoice`, { responseType: 'blob' }),
  layThanhToanAdmin: (params) => api.get('/admin/payments', { params }),
  layThongKeDoanhThu: (params) => api.get('/admin/statistics/revenue', { params }),

  // 4.1. Vi dien tu SportPay
  layThongTinVi: () => api.get('/payments/wallet'),
  rutTienVi: (data) => api.post('/payments/wallet/withdraw', data),
  napTienVi: (data, idempotencyKey) => api.post('/payments/wallet/topup', data, {
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {}
  }),
  thanhToanBangVi: (bookingId) => api.post('/payments/wallet/pay', { bookingId }),

  // 5. Thong bao (Notification Service)
  layThongBaoCuaToi: (params) => api.get('/notifications/me', { params }),
  demThongBaoChuaDoc: () => api.get('/notifications/me/unread-count'),
  danhDauDaDocThongBao: (id) => api.patch(`/notifications/${id}/read`),
  danhDauTatCaDaDocThongBao: () => api.patch('/notifications/read-all'),
};

export default api;
