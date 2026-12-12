/**
 * File: TrangHoSoCaNhan.jsx
 * Muc dich: Trang Dashboard ca nhan (/me) chia 2 cot da Tab kieu DieuBel/Airbnb.
 * Chuc nang: Thong tin ca nhan, the hang thanh vien & diem thuong, kho voucher, quan ly don dat san kem ma QR check-in thuc te va lich su hoan tien.
 */
import React, { useState, useEffect } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { 
  Trophy, 
  LogOut, 
  CheckCircle2, 
  QrCode, 
  Copy, 
  X,
  Navigation,
  Heart,
  Gift,
  Sparkles,
  MapPin
} from 'lucide-react';
import { apiDichVu } from '../dichvu/api';
import { layThongTinGoogleMapsCoSo } from '../hangso/coSoSportKing';
import ModalHuyHoanTien from '../thanhphan/ModalHuyHoanTien';
import { hienToast } from '../tienich/thongBao';
import { taoAnhQr } from '../tienich/dinhDang';
import { DANH_SACH_VOUCHERS_CHUAN } from '../hangso/danhSachVoucher';
import { DANH_SACH_30_SAN_VAT_LY, THONG_TIN_CO_SO_CO_BAN } from '../hangso/danhSach30San';
import { layDanhSachYeuThich, toggleSanYeuThich, langNgheYeuThich, dongBoYeuThichTuServer } from '../tienich/sanYeuThich';
import {
  CAC_HANG_THANH_VIEN,
  GOI_DOI_VOUCHER_THANH_VIEN,
  MA_VOUCHER_DOI_DIEM_SET,
  tinhThongTinThanhVien,
  duDieuKienHang,
  doiDiemLayVoucherServer,
  dongBoKhoVoucherTuServer,
  layMaVoucherDaLuu
} from '../tienich/thanhVien';

const MUC_THANH_BEN = [
  { id: 'profile', label: 'Tổng quan' },
  { id: 'bookings', label: 'Đặt chỗ của tôi' },
  { id: 'favorites', label: 'Sân yêu thích' },
  { id: 'wallet', label: 'Kho voucher', coChamDo: true },
  { id: 'membership', label: 'Hạng thành viên' },
  { id: 'refunds', label: 'Hoàn tiền' },
];

const laDonDaHuy = (status) =>
  status === 'CANCELLED' || status === 'CANCELLED_REFUNDED' || status === 'EXPIRED';

const nhanTrangThaiDon = (status) => {
  switch (status) {
    case 'CONFIRMED': return 'Đã xác nhận';
    case 'CHECKED_IN': return 'Đang nhận sân';
    case 'COMPLETED': return 'Hoàn tất';
    case 'PENDING_PAYMENT': return 'Chờ thanh toán';
    case 'CANCELLED_REFUNDED': return 'Đã hủy & Hoàn tiền';
    case 'EXPIRED': return 'Hết hạn thanh toán';
    case 'CANCELLED': return 'Đã hủy';
    default: return status;
  }
};

export default function TrangHoSoCaNhan({ user, onDangXuat }) {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get('tab') || 'profile';
  const [tabHienTai, setTabHienTai] = useState(tabParam);

  // Thong tin ca nhan form
  const [displayName, setDisplayName] = useState(user?.fullName || '');
  const [daLuu, setDaLuu] = useState(false);

  // Du lieu don dat san & vouchers
  const [danhSachDon, setDanhSachDon] = useState([]);
  const [danhSachVoucher, setDanhSachVoucher] = useState([]);
  const [savedVouchers, setSavedVouchers] = useState(() => layMaVoucherDaLuu());
  const [boLocVoucher, setBoLocVoucher] = useState('ALL'); // 'ALL' hoac 'SAVED'
  const [favoriteCodes, setFavoriteCodes] = useState(() => layDanhSachYeuThich());
  const [donDangHuy, setDonDangHuy] = useState(null);
  const [duLieuTvServer, setDuLieuTvServer] = useState(null);
  const [dangDoiMa, setDangDoiMa] = useState('');
  const [phienBanDiem, setPhienBanDiem] = useState(0);

  // QR Modal
  const [donChonQr, setDonChonQr] = useState(null);
  const [anhQrDataUrl, setAnhQrDataUrl] = useState('');

  useEffect(() => {
    const t = searchParams.get('tab');
    if (t) setTabHienTai(t);
  }, [searchParams]);

  const chuyenTab = (id) => {
    setTabHienTai(id);
    setSearchParams({ tab: id });
  };

  useEffect(() => {
    if (user) {
      // Lay toan bo don dat san de tinh diem thanh tich, diem tieu dung & lich su dat/huy
      apiDichVu.layDonDatCuaToi({ page: 0, size: 100 })
        .then(res => setDanhSachDon(res.data?.content || []))
        .catch(console.error);

      // Dong bo kho voucher ca nhan, lich su doi diem & san yeu thich tu DB MySQL
      dongBoKhoVoucherTuServer(user.id).then((data) => {
        if (data) {
          setDuLieuTvServer(data);
          if (Array.isArray(data.savedCodes)) setSavedVouchers(data.savedCodes);
        }
      });
      dongBoYeuThichTuServer().then((list) => setFavoriteCodes(list));

      // Lay danh sach voucher kha dung va dong bo voi he thong
      apiDichVu.layDanhSachUuDai()
        .then(res => {
          const apiList = Array.isArray(res.data) ? res.data : [];
          const map = new Map();
          DANH_SACH_VOUCHERS_CHUAN.forEach(v => map.set(v.code, { ...v }));
          apiList.forEach(v => {
            if (MA_VOUCHER_DOI_DIEM_SET.has(v.code)) return;
            const cur = map.get(v.code) || {};
            map.set(v.code, { ...cur, ...v });
          });
          setDanhSachVoucher(Array.from(map.values()));
        })
        .catch(() => {
          setDanhSachVoucher(DANH_SACH_VOUCHERS_CHUAN);
        });
    }
  }, [user]);

  useEffect(() => {
    setFavoriteCodes(layDanhSachYeuThich());
    return langNgheYeuThich((list) => setFavoriteCodes(list));
  }, []);

  useEffect(() => {
    const onMemberChange = (event) => {
      if (event?.detail && typeof event.detail.achievementPoints === 'number') {
        setDuLieuTvServer(event.detail);
      }
      setPhienBanDiem((n) => n + 1);
      setSavedVouchers(layMaVoucherDaLuu());
    };
    window.addEventListener('cap_nhat_thanh_vien', onMemberChange);
    return () => window.removeEventListener('cap_nhat_thanh_vien', onMemberChange);
  }, []);

  // Tao ma QR khi bam xem
  const moModalQr = async (don) => {
    setDonChonQr(don);
    const token = don.checkinToken;
    if (!token) {
      setAnhQrDataUrl('');
      return;
    }
    try {
      const url = await taoAnhQr(token, 280, 2);
      setAnhQrDataUrl(url);
    } catch (err) {
      console.error('Loi tao QR:', err);
    }
  };

  // Mo popup xac nhan huy don & hoan tien
  const xuLyHuyDon = (don) => {
    if (!don) return;
    setDonDangHuy(don);
  };

  const taiLaiDanhSachDon = async () => {
    try {
      const res = await apiDichVu.layDonDatCuaToi({ page: 0, size: 100 });
      setDanhSachDon(res.data?.content || []);
      if (user?.id) {
        const data = await dongBoKhoVoucherTuServer(user.id);
        if (data) setDuLieuTvServer(data);
      }
    } catch {}
  };

  useEffect(() => {
    if (!user) return;
    const onSync = () => taiLaiDanhSachDon();
    window.addEventListener('cap_nhat_ve', onSync);
    window.addEventListener('focus', onSync);
    return () => {
      window.removeEventListener('cap_nhat_ve', onSync);
      window.removeEventListener('focus', onSync);
    };
  }, [user]);

  const donHoatDong = danhSachDon.filter(d => !laDonDaHuy(d.status));
  const donDaHuy = danhSachDon.filter(d => laDonDaHuy(d.status));

  // Thong tin hang thanh vien & diem tich luy thuc te (dong bo MySQL, 10.000d = 10 diem)
  const thongTinTv = React.useMemo(
    () => tinhThongTinThanhVien(user?.id, danhSachDon, duLieuTvServer),
    [user?.id, danhSachDon, duLieuTvServer, phienBanDiem]
  );

  // Danh sach san vat ly yeu thich (khop theo courtCode hoac legacy venueId)
  const sanYeuThichList = React.useMemo(() => {
    if (!favoriteCodes.length) return [];
    return DANH_SACH_30_SAN_VAT_LY.filter(
      (san) => favoriteCodes.includes(san.courtCode) || favoriteCodes.includes(String(san.venueId))
    );
  }, [favoriteCodes]);

  // Kho voucher gom voucher chung + cac voucher thanh vien da doi bang diem
  const voucherKhoHienThi = React.useMemo(() => {
    const map = new Map();
    danhSachVoucher.forEach((v) => map.set(v.code, v));
    GOI_DOI_VOUCHER_THANH_VIEN.forEach((v) => {
      if (thongTinTv.maDaDoi.includes(v.code)) {
        map.set(v.code, { ...v, isMemberReward: true });
      }
    });
    return Array.from(map.values());
  }, [danhSachVoucher, thongTinTv.maDaDoi]);

  const xuLyDoiVoucher = async (code) => {
    if (dangDoiMa) return;
    setDangDoiMa(code);
    try {
      const kq = await doiDiemLayVoucherServer(user?.id, code);
      if (!kq.ok) {
        hienToast(kq.message, 'warning');
        return;
      }
      if (kq.serverData) {
        setDuLieuTvServer(kq.serverData);
        if (Array.isArray(kq.serverData.savedCodes)) {
          setSavedVouchers(kq.serverData.savedCodes);
        }
      }
      setPhienBanDiem((n) => n + 1);
      hienToast(`Đổi thành công mã ${kq.goi.code} (-${kq.goi.pointsCost} điểm)! Mã đã lưu vào Kho voucher.`, 'success');
    } finally {
      setDangDoiMa('');
    }
  };

  const xuLyBoYeuThich = async (san) => {
    const { list } = await toggleSanYeuThich(san.courtCode, true);
    setFavoriteCodes(list);
    hienToast(`Đã bỏ ${san.name} khỏi Sân yêu thích`, 'info');
  };

  const copyMaVoucher = (code) => {
    navigator.clipboard.writeText(code);
    hienToast(`Đã sao chép mã ưu đãi: ${code}`, 'success');
  };

  if (!user) {
    return (
      <div className="min-h-[60vh] flex flex-col items-center justify-center p-6 text-center">
        <Trophy className="w-12 h-12 text-slate-300 mb-3" />
        <h2 className="text-xl font-bold text-slate-800">Vui lòng đăng nhập để xem hồ sơ cá nhân</h2>
        <button
          onClick={() => navigate('/login')}
          className="mt-4 px-6 py-2.5 bg-brand-600 text-white font-bold rounded-full shadow hover:bg-brand-700"
        >
          Đăng nhập ngay
        </button>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-[#fbf7f5] py-8 sm:py-12">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8">
        
        {/* TOP GREETING HEADER CHUAN DIEUBEL */}
        <div className="bg-white rounded-[26px] p-6 sm:p-8 shadow-sm border border-slate-200/80 mb-8 flex flex-col sm:flex-row items-center sm:items-start justify-between gap-6">
          <div className="flex items-center gap-5 text-center sm:text-left">
            <div className="w-20 h-20 rounded-full bg-slate-900 text-white flex items-center justify-center font-black text-2xl uppercase shadow-md flex-shrink-0">
              {user.fullName ? user.fullName.charAt(0) : 'U'}
            </div>
            <div>
              <div className="flex items-center gap-2 justify-center sm:justify-start">
                <h1 className="text-2xl sm:text-3xl font-black text-slate-900 tracking-tight">
                  Xin chào, {user.fullName || 'Vận động viên'} 🏅
                </h1>
              </div>
              <p className="text-xs sm:text-sm font-semibold text-slate-500 mt-1">
                Hạng {thongTinTv.hangHienTai.name} {thongTinTv.hangHienTai.icon} •{' '}
                <span className="text-amber-600 font-bold">
                  {thongTinTv.diemThanhTich.toLocaleString('vi-VN')} điểm thành tích
                </span>{' '}
                •{' '}
                <span className="text-emerald-600 font-bold">
                  {thongTinTv.diemTieuDung.toLocaleString('vi-VN')} điểm tiêu dùng
                </span>
              </p>
            </div>
          </div>

          <div className="flex gap-2">
            {user.role === 'ADMIN' && (
              <button onClick={() => navigate('/admin')} className="px-4 py-2 bg-slate-900 text-white text-xs font-bold rounded-full shadow hover:bg-slate-800 transition">
                👑 Quản trị hệ thống
              </button>
            )}
          </div>
        </div>

        {/* 2-COLUMN DASHBOARD LAYOUT CHUAN DIEUBEL */}
        <div className="grid grid-cols-1 lg:grid-cols-4 gap-8">
          
          {/* COT TRAI: THANH BEN (SIDEBAR) */}
          <div className="lg:col-span-1 space-y-4">
            
            {/* The Hang Thanh Vien */}
            <div className="bg-white rounded-[22px] p-5 border border-slate-200/80 shadow-sm text-left">
              <span className="text-[11px] font-black uppercase text-slate-400 tracking-wider">Hạng Thành Viên</span>
              <div className="mt-2 flex items-baseline justify-between gap-2">
                <span className="text-lg font-black text-slate-900">
                  {thongTinTv.hangHienTai.name} {thongTinTv.hangHienTai.icon}
                </span>
                <span className="text-xs font-bold text-amber-600">
                  {thongTinTv.diemTieuDung.toLocaleString('vi-VN')} điểm
                </span>
              </div>
              
              {/* Progress bar */}
              <div className="w-full bg-slate-100 rounded-full h-2 mt-3 overflow-hidden">
                <div
                  className="bg-gradient-to-r from-brand-600 to-amber-500 h-2 rounded-full transition-all duration-500"
                  style={{ width: `${Math.max(thongTinTv.phanTramTienDo, 4)}%` }}
                />
              </div>
              <p className="text-[10px] text-slate-500 font-semibold mt-2">
                {thongTinTv.hangKeTiep
                  ? `Còn ${thongTinTv.diemConThieu.toLocaleString('vi-VN')} điểm nữa để lên hạng ${thongTinTv.hangKeTiep.name} ${thongTinTv.hangKeTiep.icon}`
                  : 'Chúc mừng! Bạn đã đạt hạng cao nhất Kim Cương 💎'}
              </p>
            </div>

            {/* Menu cac Tab chuc nang */}
            <div className="bg-white rounded-[22px] p-3 border border-slate-200/80 shadow-sm space-y-1">
              {MUC_THANH_BEN.map((item) => {
                const active = tabHienTai === item.id;
                return (
                  <button
                    key={item.id}
                    onClick={() => chuyenTab(item.id)}
                    className={`w-full flex items-center justify-between px-4 py-3 rounded-xl text-xs font-bold text-left transition-all ${
                      active
                        ? 'bg-brand-600 text-white shadow-md shadow-brand-500/25 font-bold'
                        : 'text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <span>{item.label}</span>
                    {item.coChamDo && !active && (
                      <span className="w-2 h-2 rounded-full bg-brand-600 ring-2 ring-white" />
                    )}
                  </button>
                );
              })}
            </div>

            {/* Nut Dang Xuat */}
            <button
              onClick={onDangXuat}
              className="w-full py-3 bg-white hover:bg-red-50 text-red-600 border border-red-100 rounded-[20px] text-xs font-bold shadow-sm transition flex items-center justify-center gap-2"
            >
              <LogOut className="w-4 h-4" />
              Đăng xuất
            </button>

          </div>

          {/* COT PHAI: NOI DUNG CHINH CAC TAB */}
          <div className="lg:col-span-3">
            
            {/* TAB 1: TONG QUAN & THONG TIN CA NHAN */}
            {tabHienTai === 'profile' && (
              <div className="space-y-6">
                
                {/* Form Thong Tin Ca Nhan */}
                <div className="bg-white rounded-[26px] p-6 sm:p-8 border border-slate-200/80 shadow-sm text-left">
                  <div className="flex items-center justify-between mb-6">
                    <div>
                      <h3 className="text-lg font-black text-slate-900">Thông Tin Cá Nhân</h3>
                      <p className="text-xs text-slate-400 font-semibold">Cập nhật tên hiển thị và liên hệ của bạn.</p>
                    </div>
                    <button
                      onClick={() => setDaLuu(true)}
                      className="px-5 py-2.5 bg-brand-600 hover:bg-brand-700 text-white rounded-xl text-xs font-bold shadow-md shadow-brand-500/20 transition"
                    >
                      Lưu thay đổi
                    </button>
                  </div>

                  {daLuu && (
                    <div className="mb-4 p-3 bg-emerald-50 text-emerald-800 border border-emerald-200 rounded-xl text-xs font-bold flex items-center gap-2">
                      <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                      Đã lưu thông tin thành công!
                    </div>
                  )}

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div>
                      <label className="block text-xs font-bold text-slate-700 mb-1.5">Tên hiển thị</label>
                      <input
                        type="text"
                        value={displayName}
                        onChange={(e) => setDisplayName(e.target.value)}
                        className="w-full px-4 py-3 bg-slate-50 border border-slate-200 rounded-xl text-xs font-bold text-slate-900 outline-none focus:bg-white focus:ring-2 focus:ring-brand-500/20 focus:border-brand-500"
                      />
                    </div>

                    <div>
                      <label className="block text-xs font-bold text-slate-700 mb-1.5">Email</label>
                      <input
                        type="text"
                        value={user.email}
                        disabled
                        className="w-full px-4 py-3 bg-slate-100 border border-slate-200 rounded-xl text-xs font-bold text-slate-500 cursor-not-allowed"
                      />
                    </div>
                  </div>

                  <div className="mt-4">
                    <label className="block text-xs font-bold text-slate-700 mb-1.5">Trạng thái xác thực email</label>
                    <div className="p-3 bg-emerald-50 border border-emerald-200 rounded-xl flex items-center gap-2 text-xs font-bold text-emerald-700">
                      <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                      Đã xác minh (Tài khoản chính thức)
                    </div>
                  </div>
                </div>

                {/* 2 The Thong Ke Nhanh Chuan DieuBel */}
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">
                  <div className="bg-white rounded-[24px] p-6 border border-slate-200/80 shadow-sm text-left">
                    <span className="text-[11px] font-black uppercase text-slate-400 tracking-wider">Đặt chỗ</span>
                    <p className="text-3xl font-black text-slate-900 mt-2">{donHoatDong.length}</p>
                    <p className="text-xs text-slate-500 font-semibold mt-1">Sân đang đặt & đã chơi</p>
                  </div>

                  <div className="bg-white rounded-[24px] p-6 border border-slate-200/80 shadow-sm text-left">
                    <span className="text-[11px] font-black uppercase text-slate-400 tracking-wider">Kho Voucher</span>
                    <p className="text-3xl font-black text-brand-600 mt-2">{voucherKhoHienThi.length}</p>
                    <p className="text-xs text-slate-500 font-semibold mt-1">Mã ưu đãi khả dụng</p>
                  </div>
                </div>

              </div>
            )}

            {/* TAB 2: KHO VOUCHER */}
            {tabHienTai === 'wallet' && (
              <div className="bg-white rounded-[26px] p-6 sm:p-8 border border-slate-200/80 shadow-sm text-left">
                <div className="mb-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                  <div>
                    <h3 className="text-lg font-black text-slate-900">Kho Voucher Của Bạn</h3>
                    <p className="text-xs text-slate-400 font-semibold">Sử dụng các mã giảm giá dưới đây khi thanh toán đặt sân.</p>
                  </div>
                  {/* Filter tabs: Tat ca / Da luu */}
                  <div className="flex items-center gap-2 bg-slate-100 p-1 rounded-xl self-start sm:self-auto">
                    <button
                      onClick={() => setBoLocVoucher('ALL')}
                      className={`px-3 py-1.5 rounded-lg text-xs font-bold transition ${boLocVoucher === 'ALL' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-500 hover:text-slate-800'}`}
                    >
                      Tất cả ({voucherKhoHienThi.length})
                    </button>
                    <button
                      onClick={() => setBoLocVoucher('SAVED')}
                      className={`px-3 py-1.5 rounded-lg text-xs font-bold transition flex items-center gap-1.5 ${boLocVoucher === 'SAVED' ? 'bg-white text-brand-600 shadow-sm' : 'text-slate-500 hover:text-slate-800'}`}
                    >
                      <span>Mã đã lưu</span>
                      <span className="px-1.5 py-0.2 bg-brand-100 text-brand-700 text-[10px] font-black rounded-full">
                        {voucherKhoHienThi.filter(v => savedVouchers.includes(v.code)).length}
                      </span>
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  {voucherKhoHienThi
                    .filter(v => boLocVoucher === 'ALL' || savedVouchers.includes(v.code))
                    .map((v) => {
                      const daLuuVoucher = savedVouchers.includes(v.code);
                      const isPercent = v.discountPercent && Number(v.discountPercent) > 0;
                      const textGiam = isPercent
                        ? `Giảm ${v.discountPercent}%${v.maxDiscount ? ` (Tối đa ${Number(v.maxDiscount).toLocaleString('vi-VN')}đ)` : ''}`
                        : `Giảm ${Number(v.discountAmount || 0).toLocaleString('vi-VN')}đ`;

                      return (
                        <div key={v.code} className="p-5 border-2 border-dashed border-brand-200 rounded-2xl bg-gradient-to-tr from-rose-50/50 to-white flex flex-col justify-between relative overflow-hidden">
                          {v.isMemberReward ? (
                            <div className="absolute top-0 right-0 bg-cyan-600 text-white text-[10px] font-black px-3 py-0.5 rounded-bl-xl shadow-xs">
                              🎁 ĐỔI TỪ ĐIỂM
                            </div>
                          ) : daLuuVoucher && (
                            <div className="absolute top-0 right-0 bg-emerald-500 text-white text-[10px] font-black px-3 py-0.5 rounded-bl-xl shadow-xs">
                              ✓ ĐÃ LƯU TRONG VÍ
                            </div>
                          )}
                          <div>
                            <div className="flex items-center justify-between gap-2">
                              <span className="px-3 py-1 bg-brand-600 text-white text-xs font-black rounded-lg tracking-wider">
                                {v.code}
                              </span>
                              <span className="text-xs font-black text-rose-600">
                                {textGiam}
                              </span>
                            </div>
                            <p className="text-xs font-bold text-slate-800 mt-3">{v.description}</p>
                            <p className="text-[11px] text-slate-400 font-semibold mt-1">
                              Đơn tối thiểu: {Number(v.minOrderAmount || 100000).toLocaleString('vi-VN')}đ
                            </p>
                          </div>

                          <div className="mt-4 flex gap-2">
                            <button
                              onClick={() => copyMaVoucher(v.code)}
                              className="flex-1 py-2 bg-white hover:bg-slate-50 border border-slate-200 text-slate-700 text-xs font-bold rounded-xl transition flex items-center justify-center gap-1.5"
                            >
                              <Copy className="w-3.5 h-3.5 text-slate-500" />
                              Sao chép
                            </button>
                            <button
                              onClick={() => navigate(`/tim-san?voucher=${v.code}`)}
                              className="flex-1 py-2 bg-brand-600 hover:bg-brand-700 text-white text-xs font-bold rounded-xl transition flex items-center justify-center gap-1.5 shadow-sm"
                            >
                              Dùng ngay
                            </button>
                          </div>
                        </div>
                      );
                    })}
                </div>
              </div>
            )}

            {/* TAB 3: DAT CHO CUA TOI */}
            {tabHienTai === 'bookings' && (
              <div className="bg-white rounded-[26px] p-6 sm:p-8 border border-slate-200/80 shadow-sm text-left">
                <div className="mb-6 flex items-center justify-between">
                  <div>
                    <h3 className="text-lg font-black text-slate-900">Lịch Đặt Chỗ Của Tôi</h3>
                    <p className="text-xs text-slate-400 font-semibold">Theo dõi vé đặt sân, mã QR nhận sân và quản lý hủy vé.</p>
                  </div>
                  <button onClick={() => navigate('/')} className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold rounded-full transition">
                    + Đặt thêm sân
                  </button>
                </div>

                {donHoatDong.length === 0 ? (
                  <div className="p-8 text-center text-slate-400 text-xs font-semibold space-y-3 bg-slate-50 rounded-2xl">
                    <p>Bạn chưa có lịch đặt sân nào đang hoạt động.</p>
                    {donDaHuy.length > 0 && (
                      <button
                        type="button"
                        onClick={() => chuyenTab('refunds')}
                        className="px-4 py-2 bg-white hover:bg-slate-100 text-slate-700 border border-slate-200 rounded-xl text-xs font-bold transition cursor-pointer"
                      >
                        Xem {donDaHuy.length} đơn đã hủy & hoàn tiền
                      </button>
                    )}
                  </div>
                ) : (
                  <div className="space-y-4">
                    {donHoatDong.map((don) => (
                      <div key={don.id} className="p-5 border border-slate-200 rounded-2xl hover:border-brand-300 transition flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
                        <div>
                          <div className="flex items-center gap-2">
                            <span className="font-black text-slate-900 text-sm">Đơn đặt #{don.id}</span>
                            <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-black uppercase ${
                              don.status === 'CONFIRMED' ? 'bg-emerald-100 text-emerald-800' :
                              don.status === 'CHECKED_IN' ? 'bg-blue-100 text-blue-800' :
                              don.status === 'COMPLETED' ? 'bg-emerald-50 text-emerald-700' :
                              don.status === 'PENDING_PAYMENT' ? 'bg-amber-100 text-amber-800' :
                              'bg-slate-100 text-slate-600'
                            }`}>
                              {nhanTrangThaiDon(don.status)}
                            </span>
                          </div>

                          <p className="text-xs font-bold text-slate-600 mt-1">
                            📅 Ngày chơi: <span className="text-slate-900">{don.bookingDate}</span> ({don.startSlot} - {don.endSlot})
                          </p>
                          <p className="text-xs font-black text-brand-600 mt-1">
                            Tổng tiền: {Number(don.totalAmount).toLocaleString('vi-VN')} {don.currency}
                          </p>
                        </div>

                        <div className="flex flex-wrap items-center gap-2 w-full sm:w-auto">
                          {/* Nut Chi duong Google Maps */}
                          <a
                            href={layThongTinGoogleMapsCoSo(don.venueId, don.venueName).mapsUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="px-3 py-2 bg-blue-50 hover:bg-blue-100 text-blue-700 border border-blue-200 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5 transition"
                            title="Mở Google Maps chỉ đường đến sân"
                          >
                            <Navigation className="w-3.5 h-3.5" />
                            Chỉ đường
                          </a>

                          {/* Nut xem ma QR Check-in (chi hien voi don da xac nhan / check-in) */}
                          {['CONFIRMED', 'CHECKED_IN', 'COMPLETED'].includes(don.status) && (
                            <button
                              onClick={() => moModalQr(don)}
                              className="flex-1 sm:flex-initial px-4 py-2 bg-slate-900 hover:bg-slate-800 text-white rounded-xl text-xs font-bold flex items-center justify-center gap-1.5 shadow-sm transition cursor-pointer"
                            >
                              <QrCode className="w-3.5 h-3.5" />
                              Mã QR Nhận Sân
                            </button>
                          )}

                          {/* Nut huy don neu con han */}
                          {don.status === 'CONFIRMED' && (
                            <button
                              onClick={() => xuLyHuyDon(don)}
                              className="px-3 py-2 bg-red-50 hover:bg-red-100 text-red-600 border border-red-200 rounded-xl text-xs font-bold transition cursor-pointer"
                            >
                              Hủy & Hoàn tiền
                            </button>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

            {/* TAB: SAN YEU THICH */}
            {tabHienTai === 'favorites' && (
              <div className="bg-white rounded-[26px] p-6 sm:p-8 border border-slate-200/80 shadow-sm text-left">
                <div className="mb-6 flex items-center justify-between gap-3">
                  <div>
                    <h3 className="text-lg font-black text-slate-900">Sân Yêu Thích Của Bạn ({sanYeuThichList.length})</h3>
                    <p className="text-xs text-slate-400 font-semibold">Các sân thể thao bạn đã bấm nút ❤️ để theo dõi và đặt lại nhanh.</p>
                  </div>
                  <button onClick={() => navigate('/tim-san')} className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold rounded-full transition cursor-pointer shrink-0">
                    + Khám phá thêm sân
                  </button>
                </div>

                {sanYeuThichList.length === 0 ? (
                  <div className="p-8 text-center text-slate-400 text-xs font-semibold bg-slate-50 rounded-2xl space-y-3">
                    <p>Bạn chưa lưu sân nào vào danh sách yêu thích. Hãy bấm vào biểu tượng ❤️ trên thẻ sân ở mục Tìm sân hoặc trang Chi tiết sân nhé!</p>
                    <button
                      type="button"
                      onClick={() => navigate('/tim-san')}
                      className="px-4 py-2 bg-brand-600 hover:bg-brand-700 text-white rounded-xl text-xs font-bold transition cursor-pointer"
                    >
                      Đi tới Tìm sân ngay
                    </button>
                  </div>
                ) : (
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    {sanYeuThichList.map((san) => {
                      const cs = THONG_TIN_CO_SO_CO_BAN[san.venueId] || THONG_TIN_CO_SO_CO_BAN[1];
                      return (
                        <div key={san.courtCode} className="border border-slate-200 rounded-2xl hover:border-brand-500/50 transition overflow-hidden flex flex-col justify-between bg-white shadow-2xs">
                          <div>
                            <div className="relative h-36 bg-slate-900 overflow-hidden">
                              <img src={san.image} alt={san.name} className="w-full h-full object-cover" />
                              <span className="absolute top-2.5 left-2.5 px-2.5 py-0.5 rounded-full bg-slate-900/75 text-white text-[10px] font-black">
                                {san.courtCode}
                              </span>
                              <button
                                type="button"
                                onClick={() => xuLyBoYeuThich(san)}
                                title="Bỏ khỏi Sân yêu thích"
                                className="absolute top-2.5 right-2.5 w-8 h-8 rounded-full bg-white text-rose-500 border border-rose-200 shadow flex items-center justify-center hover:scale-105 transition cursor-pointer"
                              >
                                <Heart className="w-4 h-4 fill-rose-500 text-rose-500" />
                              </button>
                            </div>
                            <div className="p-4">
                              <h4 className="font-black text-slate-900 text-sm line-clamp-1">{san.name}</h4>
                              <p className="text-[11px] text-slate-500 mt-1 flex items-center gap-1 line-clamp-1">
                                <MapPin className="w-3 h-3 text-slate-400 shrink-0" />
                                <span>{cs.diaChiNgan}</span>
                              </p>
                              <p className="text-[11px] text-slate-400 mt-1 line-clamp-1">{san.surface}</p>
                            </div>
                          </div>
                          <div className="px-4 pb-4 pt-2 border-t border-slate-100 flex items-center justify-between gap-2">
                            <div>
                              <span className="text-[10px] text-slate-400 block font-bold">Giá từ</span>
                              <span className="text-sm font-black text-brand-600">
                                {Number(san.basePrice).toLocaleString('vi-VN')}đ/giờ
                              </span>
                            </div>
                            <button
                              type="button"
                              onClick={() => navigate(`/venue/${san.venueId}?sport=${san.sportCode}&courtCode=${san.courtCode}&size=${san.quyMoCode}`)}
                              className="px-4 py-2 bg-brand-600 hover:bg-brand-700 text-white text-xs font-bold rounded-xl shadow-sm transition cursor-pointer"
                            >
                              Đặt sân ngay
                            </button>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            )}

            {/* TAB 4: HOAN TIEN */}
            {tabHienTai === 'refunds' && (
              <div className="bg-white rounded-[26px] p-6 sm:p-8 border border-slate-200/80 shadow-sm text-left space-y-6">
                <div>
                  <h3 className="text-lg font-black text-slate-900">Lịch Sử Hủy Sân & Hoàn Tiền</h3>
                  <p className="text-xs text-slate-400 font-semibold">Theo dõi các đơn đã hủy và tiền hoàn tự động về Ví SportPay.</p>
                </div>

                {donDaHuy.length > 0 ? (
                  <div className="space-y-3">
                    {donDaHuy.map((don) => (
                      <div key={don.id} className="p-4 border border-slate-200 rounded-2xl bg-slate-50/70 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                        <div>
                          <div className="flex items-center gap-2">
                            <span className="font-black text-slate-900 text-sm">Đơn đặt #{don.id}</span>
                            <span className="px-2.5 py-0.5 rounded-full text-[10px] font-black uppercase bg-slate-200 text-slate-700">
                              {nhanTrangThaiDon(don.status)}
                            </span>
                          </div>
                          <p className="text-xs font-semibold text-slate-500 mt-1">
                            📅 Ngày chơi: {don.bookingDate} ({don.startSlot} - {don.endSlot})
                          </p>
                        </div>
                        <div className="text-left sm:text-right">
                          <p className="text-xs font-black text-slate-700">
                            Giá trị đơn: {Number(don.totalAmount).toLocaleString('vi-VN')} {don.currency}
                          </p>
                          {don.status === 'CANCELLED_REFUNDED' && (
                            <p className="text-[11px] font-bold text-emerald-600 mt-0.5">
                              ✓ Đã hoàn tiền về Ví SportPay
                            </p>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>
                ) : (
                  <div className="p-6 text-center text-slate-400 text-xs font-semibold bg-slate-50 rounded-2xl">
                    Bạn chưa có đơn hủy hoặc hoàn tiền nào.
                  </div>
                )}

                <div className="p-6 bg-slate-50 border border-slate-200 rounded-2xl text-xs text-slate-600 leading-relaxed space-y-1">
                  <p className="font-bold text-slate-800 mb-1">Chính sách hoàn tiền ESportKing (tự động vào Ví SportPay):</p>
                  <p>• Hủy trước ≥ 12 giờ: <strong>Hoàn 100%</strong> giá trị đơn đặt.</p>
                  <p>• Hủy từ 5 giờ đến dưới 12 giờ: <strong>Hoàn 80%</strong> giá trị đơn đặt.</p>
                  <p>• Hủy dưới 5 giờ trước giờ chơi: <strong>Hoàn 50%</strong> giá trị đơn đặt.</p>
                  <p>• Tiền hoàn được cộng tức thì vào Ví SportPay, có thể dùng đặt lại hoặc rút về ngân hàng.</p>
                </div>
              </div>
            )}

            {/* TAB 5: HANG THANH VIEN, TICH DIEM & DOI VOUCHER */}
            {tabHienTai === 'membership' && (
              <div className="space-y-6 text-left">
                {/* Tong quan diem & quy che */}
                <div className="bg-white rounded-[26px] p-6 sm:p-8 border border-slate-200/80 shadow-sm space-y-5">
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div>
                      <h3 className="text-lg font-black text-slate-900">Hạng Thành Viên & Tích Điểm</h3>
                      <p className="text-xs text-slate-500 font-semibold mt-0.5">
                        Quy chế tích điểm: <strong className="text-brand-600">10.000đ tiêu dùng = 10 điểm</strong> (tính tự động trên mọi đơn đặt sân).
                      </p>
                    </div>
                    <span className={`px-3.5 py-1.5 rounded-full text-xs font-black border self-start sm:self-auto ${thongTinTv.hangHienTai.badgeClass}`}>
                      {thongTinTv.hangHienTai.icon} Hạng {thongTinTv.hangHienTai.name}
                    </span>
                  </div>

                  {/* 3 o chi so diem thuc te */}
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                    <div className="p-4 rounded-2xl bg-amber-50/70 border border-amber-200/70">
                      <span className="text-[11px] font-black uppercase text-amber-700">Điểm thành tích (xét hạng)</span>
                      <p className="text-2xl font-black text-slate-900 mt-1">
                        {thongTinTv.diemThanhTich.toLocaleString('vi-VN')} <span className="text-xs font-bold text-slate-500">điểm</span>
                      </p>
                      <p className="text-[11px] text-slate-500 mt-1">Từ {thongTinTv.soDonTinhDiem} đơn đã đặt</p>
                    </div>
                    <div className="p-4 rounded-2xl bg-emerald-50/70 border border-emerald-200/70">
                      <span className="text-[11px] font-black uppercase text-emerald-700">Điểm tiêu dùng (đổi quà)</span>
                      <p className="text-2xl font-black text-emerald-700 mt-1">
                        {thongTinTv.diemTieuDung.toLocaleString('vi-VN')} <span className="text-xs font-bold text-emerald-600">điểm</span>
                      </p>
                      <p className="text-[11px] text-slate-500 mt-1">Đã dùng đổi: {thongTinTv.diemDaDoi.toLocaleString('vi-VN')} điểm</p>
                    </div>
                    <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200">
                      <span className="text-[11px] font-black uppercase text-slate-500">Tổng giá trị đơn tích điểm</span>
                      <p className="text-2xl font-black text-slate-900 mt-1">
                        {thongTinTv.tongChiTieu.toLocaleString('vi-VN')} <span className="text-xs font-bold text-slate-500">đ</span>
                      </p>
                      <p className="text-[11px] text-slate-500 mt-1">
                        {thongTinTv.hangKeTiep
                          ? `Thiếu ${thongTinTv.diemConThieu.toLocaleString('vi-VN')}đ lên ${thongTinTv.hangKeTiep.name}`
                          : 'Đã đạt mốc cao nhất'}
                      </p>
                    </div>
                  </div>

                  {/* 4 moc hang Dong -> Bac -> Vang -> Kim Cuong */}
                  <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
                    {CAC_HANG_THANH_VIEN.map((hang) => {
                      const laHienTai = thongTinTv.hangHienTai.id === hang.id;
                      const daDatMoc = thongTinTv.diemThanhTich >= hang.minPoints;
                      return (
                        <div
                          key={hang.id}
                          className={`p-4 rounded-2xl border-2 relative transition ${hang.cardClass} ${
                            laHienTai ? 'ring-2 ring-brand-500/30 border-brand-500 shadow-sm' : ''
                          }`}
                        >
                          {laHienTai && (
                            <span className="absolute -top-2.5 right-3 px-2 py-0.5 rounded-full bg-brand-600 text-white text-[9px] font-black shadow-xs">
                              HIỆN TẠI
                            </span>
                          )}
                          <span className={`text-sm font-black block ${hang.titleClass}`}>
                            {hang.icon} Hạng {hang.name}
                          </span>
                          <span className="text-[11px] text-slate-500 font-bold mt-1 block">
                            {hang.maxPoints !== null
                              ? `${hang.minPoints.toLocaleString('vi-VN')} – ${hang.maxPoints.toLocaleString('vi-VN')} điểm`
                              : `${hang.minPoints.toLocaleString('vi-VN')}+ điểm`}
                          </span>
                          <ul className="mt-2.5 space-y-1 text-[11px] text-slate-600">
                            {hang.perks.map((p, idx) => (
                              <li key={idx}>• {p}</li>
                            ))}
                          </ul>
                          {daDatMoc && !laHienTai && (
                            <span className="inline-block mt-2 text-[10px] font-bold text-emerald-600">✓ Đã mở khóa</span>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>

                {/* Cua hang doi diem lay ma Voucher */}
                <div className="bg-white rounded-[26px] p-6 sm:p-8 border border-slate-200/80 shadow-sm space-y-5">
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                    <div>
                      <h3 className="text-lg font-black text-slate-900 flex items-center gap-2">
                        <Gift className="w-5 h-5 text-brand-600" />
                        <span>Đổi Điểm Lấy Mã Voucher</span>
                      </h3>
                      <p className="text-xs text-slate-500 font-semibold mt-0.5">
                        Dùng điểm tiêu dùng đổi ngay mã giảm giá áp dụng trực tiếp khi đặt sân.
                      </p>
                    </div>
                    <span className="px-3 py-1.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-700 text-xs font-black self-start sm:self-auto">
                      Số dư: {thongTinTv.diemTieuDung.toLocaleString('vi-VN')} điểm
                    </span>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    {GOI_DOI_VOUCHER_THANH_VIEN.map((goi) => {
                      const duHang = duDieuKienHang(thongTinTv.hangHienTai.id, goi.minTierId);
                      const duDiem = thongTinTv.diemTieuDung >= goi.pointsCost;
                      const coTheDoi = duHang && duDiem;
                      const daDoiTruocDo = thongTinTv.maDaDoi.includes(goi.code);

                      return (
                        <div
                          key={goi.code}
                          className="p-4 rounded-2xl border-2 border-dashed border-slate-200 hover:border-brand-300 bg-gradient-to-br from-white to-slate-50/70 flex flex-col justify-between gap-3 transition"
                        >
                          <div>
                            <div className="flex items-center justify-between gap-2">
                              <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-black ${goi.badgeBg}`}>
                                {goi.minTierLabel}
                              </span>
                              <span className="text-xs font-black text-amber-600 flex items-center gap-1">
                                <Sparkles className="w-3.5 h-3.5" />
                                {goi.pointsCost.toLocaleString('vi-VN')} điểm
                              </span>
                            </div>
                            <h4 className="text-sm font-black text-slate-900 mt-2">{goi.title}</h4>
                            <p className="text-xs text-slate-500 mt-0.5">{goi.description}</p>
                            <div className="mt-2 inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-slate-100 border border-slate-200 text-[11px] font-mono font-black text-slate-800">
                              Mã: {goi.code}
                            </div>
                          </div>

                          <div className="flex items-center gap-2 pt-2 border-t border-slate-100">
                            <button
                              type="button"
                              disabled={!coTheDoi || dangDoiMa === goi.code}
                              onClick={() => xuLyDoiVoucher(goi.code)}
                              className={`flex-1 py-2 px-3 rounded-xl text-xs font-black transition ${
                                coTheDoi && dangDoiMa !== goi.code
                                  ? 'bg-brand-600 hover:bg-brand-700 text-white shadow-sm cursor-pointer'
                                  : 'bg-slate-100 text-slate-400 cursor-not-allowed'
                              }`}
                            >
                              {dangDoiMa === goi.code
                                ? 'Đang đổi điểm...'
                                : !duHang
                                  ? `Cần ${goi.minTierLabel}`
                                  : !duDiem
                                    ? `Thiếu ${(goi.pointsCost - thongTinTv.diemTieuDung).toLocaleString('vi-VN')} điểm`
                                    : `Đổi ngay (-${goi.pointsCost} điểm)`}
                            </button>
                            {daDoiTruocDo && (
                              <button
                                type="button"
                                onClick={() => navigate(`/tim-san?voucher=${goi.code}`)}
                                className="px-3 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-black transition cursor-pointer shrink-0"
                              >
                                Dùng ngay
                              </button>
                            )}
                          </div>
                        </div>
                      );
                    })}
                  </div>

                  {/* Lich su doi diem */}
                  {thongTinTv.lichSuDoi.length > 0 && (
                    <div className="pt-4 border-t border-slate-100 space-y-2.5">
                      <h4 className="text-xs font-black uppercase tracking-wider text-slate-500">
                        Lịch sử đổi mã voucher ({thongTinTv.lichSuDoi.length})
                      </h4>
                      <div className="space-y-2">
                        {thongTinTv.lichSuDoi.slice(0, 6).map((item) => (
                          <div
                            key={item.id}
                            className="p-3 rounded-xl bg-slate-50 border border-slate-200/80 flex flex-wrap items-center justify-between gap-2 text-xs"
                          >
                            <div>
                              <span className="font-mono font-black text-brand-600 mr-2">{item.code}</span>
                              <span className="font-bold text-slate-700">{item.title}</span>
                              <span className="block text-[10px] text-slate-400 mt-0.5">
                                {new Date(item.createdAt).toLocaleString('vi-VN')}
                              </span>
                            </div>
                            <div className="flex items-center gap-2">
                              <span className="font-black text-rose-600">-{item.pointsSpent} điểm</span>
                              <button
                                type="button"
                                onClick={() => copyMaVoucher(item.code)}
                                className="px-2.5 py-1 rounded-lg bg-white border border-slate-200 text-slate-700 hover:bg-slate-100 text-[11px] font-bold cursor-pointer"
                              >
                                Sao chép
                              </button>
                              <button
                                type="button"
                                onClick={() => navigate(`/tim-san?voucher=${item.code}`)}
                                className="px-2.5 py-1 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white text-[11px] font-bold cursor-pointer"
                              >
                                Dùng ngay
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}
                </div>
              </div>
            )}

          </div>

        </div>

      </div>

      {/* MODAL MA QR CHECK-IN NHO GỌN */}
      {donChonQr && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/70 backdrop-blur-sm animate-in fade-in duration-200">
          <div className="w-full max-w-sm bg-white rounded-[28px] p-7 shadow-2xl border border-slate-100 text-center relative">
            <button
              onClick={() => setDonChonQr(null)}
              className="absolute top-4 right-4 p-2 text-slate-400 hover:text-slate-600 rounded-full hover:bg-slate-100"
            >
              <X className="w-5 h-5" />
            </button>

            <div className="w-12 h-12 rounded-full bg-brand-50 text-brand-600 flex items-center justify-center mx-auto mb-3">
              <QrCode className="w-6 h-6" />
            </div>

            <h3 className="text-xl font-black text-slate-900">Mã QR Nhận Sân</h3>
            <p className="text-xs text-slate-500 mt-1">
              Đơn đặt <strong className="text-slate-900">#{donChonQr.id}</strong> • {donChonQr.bookingDate}
            </p>

            {/* Anh QR Code render thuc te */}
            <div className="my-5 p-4 bg-slate-50 border-2 border-slate-200 rounded-2xl inline-block shadow-inner">
              {anhQrDataUrl ? (
                <img src={anhQrDataUrl} alt="Mã QR Check-in" className="w-56 h-56 mx-auto rounded-lg" />
              ) : (
                <div className="w-56 h-56 flex items-center justify-center text-xs text-slate-400">Đang tạo mã QR...</div>
              )}
            </div>

            <p className="text-[11px] text-slate-500 font-semibold leading-relaxed">
              Xuất trình mã này cho chủ sân hoặc nhân viên lễ tân quét tại sân để nhận chỗ thi đấu.
            </p>

            <button
              onClick={() => setDonChonQr(null)}
              className="mt-5 w-full py-3 bg-brand-600 hover:bg-brand-700 text-white rounded-xl text-xs font-bold shadow-md transition"
            >
              Đã hiểu, đóng lại
            </button>
          </div>
        </div>
      )}

      {/* MODAL XÁC NHẬN HỦY VÉ & HOÀN TIỀN CÓ ANIMATION */}
      <ModalHuyHoanTien
        don={donDangHuy}
        onDong={() => setDonDangHuy(null)}
        onHuyThanhCong={taiLaiDanhSachDon}
      />

    </div>
  );
}
