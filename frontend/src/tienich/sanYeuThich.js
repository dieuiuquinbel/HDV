/**
 * File: sanYeuThich.js
 * Muc dich: Quan ly danh sach san the thao yeu thich, dong bo truc tiep voi MySQL khi da dang nhap va cache cuc bo.
 */
import { apiDichVu } from '../dichvu/api';

const STORAGE_KEY = 'sportbooking_favorites';
const EVENT_NAME = 'cap_nhat_yeu_thich';

function ghiCacheYeuThich(list) {
  const normalized = [...new Set((Array.isArray(list) ? list : []).map(String))];
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(normalized));
    window.dispatchEvent(new CustomEvent(EVENT_NAME, { detail: normalized }));
  } catch {
    // Bo qua loi storage
  }
  return normalized;
}

export function layDanhSachYeuThich() {
  try {
    const raw = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]');
    if (!Array.isArray(raw)) return [];
    return [...new Set(raw.map(String))];
  } catch {
    return [];
  }
}

export function laSanYeuThich(courtCode) {
  if (!courtCode) return false;
  return layDanhSachYeuThich().includes(String(courtCode));
}

export async function dongBoYeuThichTuServer() {
  try {
    const res = await apiDichVu.laySanYeuThichCuaToi();
    if (Array.isArray(res.data)) {
      return ghiCacheYeuThich(res.data);
    }
  } catch {
    // Giu cache cuc bo khi chua dang nhap hoac tam mat ket noi
  }
  return layDanhSachYeuThich();
}

export async function toggleSanYeuThich(courtCode, daDangNhap = false) {
  if (!courtCode) return { added: false, list: layDanhSachYeuThich() };
  const code = String(courtCode).trim().toUpperCase();

  const coPhien = daDangNhap || Boolean(localStorage.getItem('esportking_user'));
  if (coPhien) {
    try {
      const res = await apiDichVu.toggleSanYeuThich(code);
      if (res.data && Array.isArray(res.data.favorites)) {
        const list = ghiCacheYeuThich(res.data.favorites);
        return { added: Boolean(res.data.added), list, synced: true };
      }
    } catch {
      // Fallback sang localStorage neu khong goi duoc API
    }
  }

  const current = layDanhSachYeuThich();
  const exists = current.includes(code);
  const next = exists ? current.filter((item) => item !== code) : [...current, code];
  const saved = ghiCacheYeuThich(next);
  return { added: !exists, list: saved, synced: false };
}

export function xoaCacheYeuThich() {
  try {
    localStorage.removeItem(STORAGE_KEY);
    window.dispatchEvent(new CustomEvent(EVENT_NAME, { detail: [] }));
  } catch {}
}

export function langNgheYeuThich(callback) {
  const onUpdate = () => callback(layDanhSachYeuThich());
  window.addEventListener(EVENT_NAME, onUpdate);
  window.addEventListener('storage', onUpdate);
  return () => {
    window.removeEventListener(EVENT_NAME, onUpdate);
    window.removeEventListener('storage', onUpdate);
  };
}
