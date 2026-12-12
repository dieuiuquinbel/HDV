-- V5__add_invoice_columns.sql
-- Bo sung thong tin hoa don PDF cho giao dich thanh toan
ALTER TABLE payment_transactions
    ADD COLUMN invoice_code VARCHAR(64) NULL,
    ADD COLUMN invoice_file_path VARCHAR(255) NULL,
    ADD COLUMN invoice_generated_at TIMESTAMP NULL,
    ADD CONSTRAINT uk_payment_invoice_code UNIQUE (invoice_code);
