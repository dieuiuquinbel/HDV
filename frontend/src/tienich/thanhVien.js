/**
 * File: thanhVien.js
 * Muc dich: He thong Hang thanh vien (Dong -> Bac -> Vang -> Kim Cuong), tich diem (10.000d = 10 diem),
 * luu kho voucher & doi diem lay Voucher dong bo truc tiep voi MySQL.
 */
import { apiDichVu } from '../dichvu/api';

export const CAC_HANG_THANH_VIEN = [
  {
    id: 'BRONZE',
    name: 'Đồng',
    icon: '🥉',
    minPoints: 0,
    maxPoints: 499,
    cardClass: 'border-amber-200 bg-amber-50/40',
    titleClass: 'text-amber-800',
    badgeClass: 'bg-amber-100 text-amber-800 border-amber-200',
    perks: [
      'Tích 10 điểm mỗi 10.000đ tiêu dùng',
      'Đổi điểm lấy mã giảm giá từ 20k - 40k',
      'Nhận đầy đủ mã ưu đãi thành viên mới'
    ]
  },
  {
    id: 'SILVER',
    name: 'Bạc',
    icon: '🥈',
    minPoints: 500,
    maxPoints: 1499,
    cardClass: 'border-slate-300 bg-slate-50/80',
    titleClass: 'text-slate-700',
    badgeClass: 'bg-slate-200 text-slate-800 border-slate-300',
    perks: [
      'Tích 10 điểm mỗi 10.000đ tiêu dùng',
      'Mở khóa đổi mã VANG70K giảm 70.000đ',
      'Ưu tiên hỗ trợ đổi lịch sân nhanh'
    ]
  },
  {
    id: 'GOLD',
    name: 'Vàng',
    icon: '🥇',
    minPoints: 1500,
    maxPoints: 3499,
    cardClass: 'border-yellow-300 bg-yellow-50/60',
    titleClass: 'text-yellow-700',
    badgeClass: 'bg-yellow-100 text-yellow-800 border-yellow-300',
    perks: [
      'Tích 10 điểm mỗi 10.000đ tiêu dùng',
      'Mở khóa đổi mã KIMCUONG100K giảm 100.000đ',
      'Ưu tiên giữ khung giờ cao điểm 17h - 21h'
    ]
  },
  {
    id: 'DIAMOND',
    name: 'Kim Cương',
    icon: '💎',
    minPoints: 3500,
    maxPoints: null,
    cardClass: 'border-cyan-300 bg-gradient-to-br from-cyan-50 via-sky-50 to-indigo-50',
    titleClass: 'text-cyan-700',
    badgeClass: 'bg-cyan-100 text-cyan-800 border-cyan-300',
    perks: [
      'Đặc quyền VIP tối đa tại cả 3 cơ sở Hà Nội',
      'Đổi không giới hạn toàn bộ mã voucher VIP',
      'Hỗ trợ phục vụ nước & dụng cụ ưu tiên tại sân'
    ]
  }
];

export const GOI_DOI_VOUCHER_THANH_VIEN = [
  {
    code: 'DONG20K',
    title: 'Voucher Giảm 20.000đ',
    description: 'Giảm ngay 20.000đ cho đơn đặt sân từ 100.000đ',
    desc: 'Mã đổi điểm thành viên: Giảm 20k đơn từ 100k',
    discountPercent: 0,
    discountAmount: 20000,
    maxDiscount: 20000,
    minOrderAmount: 100000,
    pointsCost: 200,
    minTierId: 'BRONZE',
    minTierLabel: 'Hạng Đồng+',
    tag: 'ĐỔI ĐIỂM',
    badgeBg: 'bg-amber-600 text-white'
  },
  {
    code: 'BAC40K',
    title: 'Voucher Giảm 40.000đ',
    description: 'Giảm ngay 40.000đ cho đơn đặt sân từ 150.000đ',
    desc: 'Mã đổi điểm thành viên: Giảm 40k đơn từ 150k',
    discountPercent: 0,
    discountAmount: 40000,
    maxDiscount: 40000,
    minOrderAmount: 150000,
    pointsCost: 400,
    minTierId: 'BRONZE',
    minTierLabel: 'Hạng Đồng+',
    tag: 'ĐỔI ĐIỂM',
    badgeBg: 'bg-slate-700 text-white'
  },
  {
    code: 'VANG70K',
    title: 'Voucher Giảm 70.000đ',
    description: 'Giảm ngay 70.000đ cho đơn đặt sân từ 200.000đ',
    desc: 'Mã đổi điểm Hạng Bạc+: Giảm 70k đơn từ 200k',
    discountPercent: 0,
    discountAmount: 70000,
    maxDiscount: 70000,
    minOrderAmount: 200000,
    pointsCost: 700,
    minTierId: 'SILVER',
    minTierLabel: 'Hạng Bạc+',
    tag: 'HẠNG BẠC+',
    badgeBg: 'bg-yellow-600 text-white'
  },
  {
    code: 'KIMCUONG100K',
    title: 'Voucher VIP Giảm 100.000đ',
    description: 'Giảm ngay 100.000đ cho đơn đặt sân từ 250.000đ',
    desc: 'Mã đổi điểm VIP Hạng Vàng+: Giảm 100k đơn từ 250k',
    discountPercent: 0,
    discountAmount: 100000,
    maxDiscount: 100000,
    minOrderAmount: 250000,
    pointsCost: 1000,
    minTierId: 'GOLD',
    minTierLabel: 'Hạng Vàng+',
    tag: 'VIP ĐỔI ĐIỂM',
    badgeBg: 'bg-cyan-600 text-white'
  }
];

export const MA_VOUCHER_DOI_DIEM_SET = new Set(GOI_DOI_VOUCHER_THANH_VIEN.map((v) => v.code));

const TIER_ORDER = ['BRONZE', 'SILVER', 'GOLD', 'DIAMOND'];
const SAVED_VOUCHERS_KEY = 'sportbooking_saved_vouchers';

function getHistoryKey(userId) {
  return `esportking_member_redemptions_${userId || 'guest'}`;
}

export function ghiCacheKhoVoucherServer(userId, serverData) {
  if (!serverData) return;
  try {
    if (Array.isArray(serverData.savedCodes)) {
      localStorage.setItem(SAVED_VOUCHERS_KEY, JSON.stringify([...new Set(serverData.savedCodes)]));
    }
    if (Array.isArray(serverData.redemptions)) {
      localStorage.setItem(getHistoryKey(userId), JSON.stringify(serverData.redemptions));
    }
    window.dispatchEvent(new CustomEvent('cap_nhat_thanh_vien', { detail: serverData }));
  } catch {
    // Bo qua loi storage
  }
}

export async function dongBoKhoVoucherTuServer(userId) {
  try {
    const res = await apiDichVu.layKhoVoucherCuaToi();
    if (res.data) {
      ghiCacheKhoVoucherServer(userId, res.data);
      return res.data;
    }
  } catch {
    // Giu cache cuc bo khi chua dang nhap hoac tam mat ket noi
  }
  return null;
}

export function layMaVoucherDaLuu() {
  try {
    const raw = JSON.parse(localStorage.getItem(SAVED_VOUCHERS_KEY) || '["CHAOBANMOI"]');
    return Array.isArray(raw) ? [...new Set(raw)] : ['CHAOBANMOI'];
  } catch {
    return ['CHAOBANMOI'];
  }
}

export async function luuVoucherDongBo(code, daDangNhap = false, userId = null) {
  const normalized = String(code || '').trim().toUpperCase();
  if (!normalized) return layMaVoucherDaLuu();

  if (daDangNhap) {
    try {
      const res = await apiDichVu.luuVoucherCuaToi(normalized);
      if (res.data) {
        ghiCacheKhoVoucherServer(userId, res.data);
        return res.data.savedCodes || layMaVoucherDaLuu();
      }
    } catch {
      // Fallback sang localStorage
    }
  }

  const cur = layMaVoucherDaLuu();
  if (!cur.includes(normalized)) {
    const next = [...cur, normalized];
    try {
      localStorage.setItem(SAVED_VOUCHERS_KEY, JSON.stringify(next));
      window.dispatchEvent(new CustomEvent('cap_nhat_thanh_vien'));
    } catch {}
    return next;
  }
  return cur;
}

export function layLichSuDoiDiem(userId) {
  try {
    const raw = JSON.parse(localStorage.getItem(getHistoryKey(userId)) || '[]');
    return Array.isArray(raw) ? raw : [];
  } catch {
    return [];
  }
}

export function layMaVoucherDaDoi(userId) {
  const history = layLichSuDoiDiem(userId);
  return [...new Set(history.map((item) => item.code))];
}

// Quy che: 10.000d tieu dung = 10 diem (tinh tren tat ca don da dat, khong phan biet co huy hay khong)
export function tinhDiemTuSoTien(amount) {
  const value = Number(amount || 0);
  if (!Number.isFinite(value) || value <= 0) return 0;
  return Math.floor(value / 10000) * 10;
}

export function tinhThongTinThanhVien(userId, danhSachDon = [], duLieuServer = null) {
  const list = Array.isArray(danhSachDon) ? danhSachDon : [];
  const hasServer = duLieuServer && typeof duLieuServer.achievementPoints === 'number';

  const tongChiTieu = hasServer
    ? Number(duLieuServer.totalSpend || 0)
    : list.reduce((sum, d) => sum + Number(d?.totalAmount || 0), 0);
  const soDonTinhDiem = hasServer ? Number(duLieuServer.orderCount || 0) : list.length;
  const diemThanhTich = hasServer
    ? Number(duLieuServer.achievementPoints || 0)
    : list.reduce((sum, d) => sum + tinhDiemTuSoTien(d?.totalAmount), 0);

  const lichSuDoi = hasServer && Array.isArray(duLieuServer.redemptions)
    ? duLieuServer.redemptions
    : layLichSuDoiDiem(userId);
  const diemDaDoi = hasServer
    ? Number(duLieuServer.spentPoints || 0)
    : lichSuDoi.reduce((sum, item) => sum + Number(item?.pointsSpent || 0), 0);
  const diemTieuDung = hasServer
    ? Number(duLieuServer.availablePoints || 0)
    : Math.max(0, diemThanhTich - diemDaDoi);

  let hangHienTai = CAC_HANG_THANH_VIEN[0];
  let idxHienTai = 0;
  for (let i = 0; i < CAC_HANG_THANH_VIEN.length; i++) {
    if (diemThanhTich >= CAC_HANG_THANH_VIEN[i].minPoints) {
      hangHienTai = CAC_HANG_THANH_VIEN[i];
      idxHienTai = i;
    }
  }

  const hangKeTiep = idxHienTai < CAC_HANG_THANH_VIEN.length - 1
    ? CAC_HANG_THANH_VIEN[idxHienTai + 1]
    : null;

  let phanTramTienDo = 100;
  let diemConThieu = 0;
  if (hangKeTiep) {
    const khoang = hangKeTiep.minPoints - hangHienTai.minPoints;
    const daDat = Math.max(0, diemThanhTich - hangHienTai.minPoints);
    phanTramTienDo = Math.min(100, Math.round((daDat / khoang) * 100));
    diemConThieu = Math.max(0, hangKeTiep.minPoints - diemThanhTich);
  }

  const maDaDoi = hasServer && Array.isArray(duLieuServer.redeemedCodes)
    ? duLieuServer.redeemedCodes
    : [...new Set(lichSuDoi.map((item) => item.code))];

  return {
    tongChiTieu,
    soDonTinhDiem,
    diemThanhTich,
    diemDaDoi,
    diemTieuDung,
    hangHienTai,
    hangKeTiep,
    phanTramTienDo,
    diemConThieu,
    lichSuDoi,
    maDaDoi
  };
}

export function duDieuKienHang(currentTierId, requiredTierId) {
  return TIER_ORDER.indexOf(currentTierId) >= TIER_ORDER.indexOf(requiredTierId);
}

export async function doiDiemLayVoucherServer(userId, rewardCode) {
  const goi = GOI_DOI_VOUCHER_THANH_VIEN.find((item) => item.code === rewardCode);
  if (!goi) {
    return { ok: false, message: 'Gói voucher đổi điểm không tồn tại.' };
  }

  try {
    const res = await apiDichVu.doiDiemLayVoucher(goi.code);
    if (res.data) {
      ghiCacheKhoVoucherServer(userId, res.data);
      return { ok: true, goi, serverData: res.data };
    }
    return { ok: false, message: 'Không nhận được phản hồi đổi điểm từ máy chủ.' };
  } catch (err) {
    return {
      ok: false,
      message: err.response?.data?.message || 'Không thể đổi điểm lúc này. Vui lòng thử lại.'
    };
  }
}
