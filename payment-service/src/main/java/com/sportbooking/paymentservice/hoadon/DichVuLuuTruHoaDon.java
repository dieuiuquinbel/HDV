package com.sportbooking.paymentservice.hoadon;

/**
 * Truu tuong luu tru tep hoa don (SOA Stateless-ready).
 * Hien tai cai dat luu tru thu muc local (LuuTruHoaDonLocal);
 * khi deploy production da instance co the thay the bang S3/MinIO ma khong sua nghiep vu.
 */
public interface DichVuLuuTruHoaDon {

    String luuFile(String tenFile, byte[] noiDung);

    byte[] docFile(String duongDanTuongDoi);

    boolean tonTai(String duongDanTuongDoi);
}
