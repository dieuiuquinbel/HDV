/**
 * File: dinhDang.js
 * Muc dich: Cac ham tien ich dung chung (DRY): format tien VND, sinh ma QR Data URL va phat am bao Web Audio API.
 */
import QRCode from 'qrcode';

export function dinhDangTien(soTien, donVi = 'đ') {
  const num = Number(soTien || 0);
  return `${num.toLocaleString('vi-VN')} ${donVi}`;
}

export async function taoAnhQr(noiDung, width = 300, margin = 1) {
  if (!noiDung) return '';
  return QRCode.toDataURL(noiDung, {
    width,
    margin,
    color: {
      dark: '#0f172a',
      light: '#ffffff'
    }
  });
}

let sharedAudioCtx = null;

export function phatChuongThongBao(tanSo = 1046.5, thoiLuong = 0.8) {
  try {
    const AudioContextClass = window.AudioContext || window.webkitAudioContext;
    if (!AudioContextClass) return;
    if (!sharedAudioCtx || sharedAudioCtx.state === 'closed') {
      sharedAudioCtx = new AudioContextClass();
    }
    if (sharedAudioCtx.state === 'suspended') {
      sharedAudioCtx.resume().catch(() => {});
    }
    const now = sharedAudioCtx.currentTime;
    const osc = sharedAudioCtx.createOscillator();
    const gain = sharedAudioCtx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(tanSo, now);
    gain.gain.setValueAtTime(0.28, now);
    gain.gain.exponentialRampToValueAtTime(0.001, now + thoiLuong);
    osc.connect(gain);
    gain.connect(sharedAudioCtx.destination);
    osc.start(now);
    osc.stop(now + thoiLuong);
  } catch {}
}
