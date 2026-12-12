-- V8__add_refund_columns_to_bookings.sql
ALTER TABLE bookings
    ADD COLUMN refund_amount DECIMAL(19, 2) NULL,
    ADD COLUMN refund_reason VARCHAR(255) NULL;
