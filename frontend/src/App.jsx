/**
 * File: App.jsx
 * Muc dich: Thanh phan goc cua ung dung React quan ly Route va phien dang nhap toan cuc.
 */
import React, { useState, useEffect, useCallback, Suspense, lazy } from 'react';
import { BrowserRouter, Routes, Route, Navigate, Link } from 'react-router-dom';
import { apiDichVu } from './dichvu/api';

import ThanhDieuHuong from './thanhphan/ThanhDieuHuong';
import ToastThongBao from './thanhphan/ToastThongBao';
import { hienToast } from './tienich/thongBao';
import { dongBoYeuThichTuServer, xoaCacheYeuThich } from './tienich/sanYeuThich';
import { dongBoKhoVoucherTuServer } from './tienich/thanhVien';

const TrangChu = lazy(() => import('./trang/TrangChu'));
const TrangTimSan = lazy(() => import('./trang/TrangTimSan'));
const TrangChiTietSan = lazy(() => import('./trang/TrangChiTietSan'));
const TrangThanhToan = lazy(() => import('./trang/TrangThanhToan'));
const TrangVeCuaToi = lazy(() => import('./trang/TrangVeCuaToi'));
const TrangDangNhapDangKy = lazy(() => import('./trang/TrangDangNhapDangKy'));
const TrangHoSoCaNhan = lazy(() => import('./trang/TrangHoSoCaNhan'));
const TrangQuetCheckIn = lazy(() => import('./trang/TrangQuetCheckIn'));
const TrangQuanTriAdmin = lazy(() => import('./trang/TrangQuanTriAdmin'));
const TrangTaiLieuApi = lazy(() => import('./trang/TrangTaiLieuApi'));
const NutGoiDichVuFAB = lazy(() => import('./thanhphan/NutGoiDichVuFAB'));

function ManHinhDangTai() {
  return (
    <div className="min-h-[60vh] flex items-center justify-center text-slate-400 font-semibold text-xs">
      <div className="flex flex-col items-center gap-2.5">
        <div className="w-8 h-8 border-3 border-brand-200 border-t-brand-600 rounded-full animate-spin" />
        <span>Đang tải trang...</span>
      </div>
    </div>
  );
}

function TrangKhongTimThay() {
  return (
    <div className="min-h-[70vh] flex items-center justify-center p-6">
      <div className="bg-white rounded-3xl border border-slate-200 p-8 sm:p-10 text-center max-w-md w-full shadow-sm space-y-4">
        <div className="text-5xl font-black text-brand-600">404</div>
        <h1 className="text-xl font-black text-slate-900">Không Tìm Thấy Trang</h1>
        <p className="text-xs text-slate-500 font-medium">
          Đường dẫn bạn truy cập không tồn tại hoặc đã được di chuyển.
        </p>
        <div className="pt-2 flex justify-center gap-3">
          <Link to="/" className="px-5 py-2.5 bg-brand-600 hover:bg-brand-700 text-white rounded-xl text-xs font-black transition">
            Về Trang Chủ
          </Link>
          <Link to="/tim-san" className="px-5 py-2.5 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-xl text-xs font-bold transition">
            Tìm Sân Ngay
          </Link>
        </div>
      </div>
    </div>
  );
}

function YeuCauDangNhap({ user, children }) {
  if (!user) {
    return <Navigate to="/dang-nhap" replace />;
  }
  return children;
}

export default function App() {
  const [nguoiDung, setNguoiDung] = useState(null);
  const [dangKhoiDong, setDangKhoiDong] = useState(true);

  const capNhatNguoiDung = useCallback((user) => {
    setNguoiDung(user);
    try {
      if (user) {
        localStorage.setItem('esportking_user', JSON.stringify(user));
        dongBoYeuThichTuServer();
        dongBoKhoVoucherTuServer(user.id);
      } else {
        localStorage.removeItem('esportking_user');
        xoaCacheYeuThich();
      }
    } catch {}
  }, []);

  useEffect(() => {
    const khoiTaoPhien = async () => {
      try {
        await apiDichVu.layCsrf();
        const res = await apiDichVu.layThongTinToi();
        if (res.data) {
          capNhatNguoiDung(res.data);
        } else {
          capNhatNguoiDung(null);
        }
      } catch (e) {
        if (e?.response?.status === 401 || e?.response?.status === 403) {
          capNhatNguoiDung(null);
        } else {
          // Mang tam thoi gian doan: doc ban luu nhung khong cho phep leo quyen ADMIN/STAFF chua verify
          try {
            const saved = localStorage.getItem('esportking_user');
            const parsed = saved ? JSON.parse(saved) : null;
            setNguoiDung(parsed?.role === 'CUSTOMER' ? parsed : null);
          } catch {
            setNguoiDung(null);
          }
        }
      } finally {
        setDangKhoiDong(false);
      }
    };
    khoiTaoPhien();
  }, [capNhatNguoiDung]);

  useEffect(() => {
    const onExpired = () => {
      capNhatNguoiDung(null);
      hienToast('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.', 'warning');
    };
    window.addEventListener('esportking_session_expired', onExpired);
    return () => window.removeEventListener('esportking_session_expired', onExpired);
  }, [capNhatNguoiDung]);

  const xuLyDangXuat = async () => {
    try {
      await apiDichVu.dangXuat();
    } catch {
      // Bo qua loi mang khi dang xuat
    }
    capNhatNguoiDung(null);
    window.location.href = '/';
  };

  if (dangKhoiDong) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[#fbf7f5] text-slate-500 font-bold text-sm">
        <div className="flex flex-col items-center gap-3">
          <div className="w-10 h-10 border-4 border-brand-200 border-t-brand-600 rounded-full animate-spin" />
          <span>Đang kết nối hệ thống ESportKing...</span>
        </div>
      </div>
    );
  }

  return (
    <BrowserRouter>
      <div className="min-h-screen flex flex-col bg-[#fbf7f5] text-[#241f21]">
        <ThanhDieuHuong user={nguoiDung} onDangXuat={xuLyDangXuat} />
        <ToastThongBao />

        <main className="flex-1">
          <Suspense fallback={<ManHinhDangTai />}>
            <Routes>
              {/* Trang chu & Tim san */}
              <Route path="/" element={<TrangChu user={nguoiDung} />} />
              <Route path="/tim-san" element={<TrangTimSan user={nguoiDung} />} />
              <Route path="/tim-kiem" element={<TrangTimSan user={nguoiDung} />} />
              <Route path="/courts" element={<TrangTimSan user={nguoiDung} />} />
              <Route path="/api-docs" element={<TrangTaiLieuApi />} />
              <Route path="/api" element={<Navigate to="/api-docs" replace />} />

              {/* Chi tiet san dau */}
              <Route path="/venue/:id" element={<TrangChiTietSan user={nguoiDung} />} />
              <Route path="/san/:id" element={<TrangChiTietSan user={nguoiDung} />} />

              {/* Thanh toan (Yeu cau dang nhap) */}
              <Route path="/thanh-toan" element={<YeuCauDangNhap user={nguoiDung}><TrangThanhToan user={nguoiDung} /></YeuCauDangNhap>} />
              <Route path="/thanh-toan/:bookingId" element={<YeuCauDangNhap user={nguoiDung}><TrangThanhToan user={nguoiDung} /></YeuCauDangNhap>} />

              {/* Dat san cua toi va lich dat rieng biet */}
              <Route path="/ve-cua-toi" element={<YeuCauDangNhap user={nguoiDung}><TrangVeCuaToi user={nguoiDung} /></YeuCauDangNhap>} />
              <Route path="/dat-san-cua-toi" element={<Navigate to="/ve-cua-toi" replace />} />
              <Route path="/dat-ve-cua-toi" element={<Navigate to="/ve-cua-toi" replace />} />
              <Route path="/don-dat-cua-toi" element={<Navigate to="/ve-cua-toi" replace />} />
              <Route path="/lich-dat" element={<Navigate to="/ve-cua-toi" replace />} />

              {/* Xac thuc (Dang nhap / Dang ky) */}
              <Route path="/login" element={<TrangDangNhapDangKy onDangNhapThanhCong={capNhatNguoiDung} />} />
              <Route path="/register" element={<TrangDangNhapDangKy onDangNhapThanhCong={capNhatNguoiDung} />} />
              <Route path="/dang-nhap" element={<TrangDangNhapDangKy onDangNhapThanhCong={capNhatNguoiDung} />} />
              <Route path="/dang-ky" element={<TrangDangNhapDangKy onDangNhapThanhCong={capNhatNguoiDung} />} />

              {/* Dashboard ca nhan (/me - Tab "Toi") */}
              <Route path="/me" element={<YeuCauDangNhap user={nguoiDung}><TrangHoSoCaNhan user={nguoiDung} onDangXuat={xuLyDangXuat} /></YeuCauDangNhap>} />

              {/* Quet ma QR Check-in (chi STAFF / ADMIN) */}
              <Route
                path="/checkin"
                element={
                  ['STAFF', 'ADMIN'].includes(nguoiDung?.role)
                    ? <TrangQuetCheckIn user={nguoiDung} />
                    : <Navigate to="/" replace />
                }
              />

              {/* Quan tri Admin */}
              <Route
                path="/admin"
                element={
                  nguoiDung?.role === 'ADMIN'
                    ? <TrangQuanTriAdmin nguoiDung={nguoiDung} onDangXuat={xuLyDangXuat} />
                    : <Navigate to="/" replace />
                }
              />
              <Route path="/quan-tri-admin" element={<Navigate to="/admin" replace />} />
              <Route path="/owner" element={<Navigate to="/admin" replace />} />
              <Route path="/quan-ly-san" element={<Navigate to="/admin" replace />} />

              {/* 404 Fallback */}
              <Route path="*" element={<TrangKhongTimThay />} />
            </Routes>
          </Suspense>
        </main>
        {(!nguoiDung || nguoiDung.role === 'CUSTOMER') && (
          <Suspense fallback={null}>
            <NutGoiDichVuFAB user={nguoiDung} />
          </Suspense>
        )}
      </div>
    </BrowserRouter>
  );
}
