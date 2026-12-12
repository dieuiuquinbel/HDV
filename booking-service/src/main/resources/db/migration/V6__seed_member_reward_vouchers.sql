-- V6__seed_member_reward_vouchers.sql
-- Bo sung 4 ma voucher doi diem hang thanh vien (Dong / Bac / Vang / Kim Cuong)
INSERT INTO vouchers (code, description, discount_percent, discount_amount, max_discount, min_order_amount, is_active)
VALUES
('DONG20K', 'Voucher đổi điểm thành viên: Giảm ngay 20k đơn từ 100k', 0, 20000, 20000, 100000, true),
('BAC40K', 'Voucher đổi điểm thành viên: Giảm ngay 40k đơn từ 150k', 0, 40000, 40000, 150000, true),
('VANG70K', 'Voucher đổi điểm Hạng Bạc+: Giảm ngay 70k đơn từ 200k', 0, 70000, 70000, 200000, true),
('KIMCUONG100K', 'Voucher VIP đổi điểm Hạng Vàng+: Giảm ngay 100k đơn từ 250k', 0, 100000, 100000, 250000, true)
ON DUPLICATE KEY UPDATE
    description = VALUES(description),
    discount_percent = VALUES(discount_percent),
    discount_amount = VALUES(discount_amount),
    max_discount = VALUES(max_discount),
    min_order_amount = VALUES(min_order_amount),
    is_active = true;
