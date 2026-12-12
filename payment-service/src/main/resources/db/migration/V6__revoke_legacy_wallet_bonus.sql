-- Remove only the old 1,000,000 VND welcome bonus. Keep other transactions
-- and an explicit debit in the ledger, without allowing a negative balance.
CREATE TEMPORARY TABLE legacy_wallet_bonus_reversals (
    wallet_id BIGINT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    balance_before DECIMAL(19, 2) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL
);

START TRANSACTION;

INSERT INTO legacy_wallet_bonus_reversals (wallet_id, user_id, balance_before, amount)
SELECT w.id, w.user_id, w.balance, LEAST(w.balance, 1000000.00)
FROM wallets w
WHERE w.balance > 0
  AND NOT EXISTS (
      SELECT 1 FROM wallet_transactions r
      WHERE r.wallet_id = w.id AND r.reference_id = CONCAT('REVOKE-INIT-', w.user_id)
  )
  AND (
      EXISTS (
          SELECT 1 FROM wallet_transactions t
          WHERE t.wallet_id = w.id AND t.type = 'TOP_UP'
            AND t.reference_id = CONCAT('INIT-', w.user_id)
            AND t.amount = 1000000.00 AND t.balance_before = 0.00
      )
      -- Old demo seed wallets had no INIT row: their first recorded
      -- transaction started with the unrecorded welcome balance.
      OR EXISTS (
          SELECT 1 FROM wallet_transactions t
          WHERE t.wallet_id = w.id AND t.balance_before = 1000000.00
            AND t.id = (SELECT MIN(first_tx.id) FROM wallet_transactions first_tx WHERE first_tx.wallet_id = w.id)
      )
      OR (w.balance = 1000000.00 AND NOT EXISTS (
          SELECT 1 FROM wallet_transactions t WHERE t.wallet_id = w.id
      ))
  );

INSERT INTO wallet_transactions
    (wallet_id, user_id, type, amount, balance_before, balance_after, description, reference_id)
SELECT wallet_id, user_id, 'BONUS_REVERSAL', amount, balance_before, balance_before - amount,
       'Thu hồi số dư tặng trải nghiệm 1.000.000đ từ phiên bản cũ', CONCAT('REVOKE-INIT-', user_id)
FROM legacy_wallet_bonus_reversals;

UPDATE wallets w
JOIN legacy_wallet_bonus_reversals r ON r.wallet_id = w.id
SET w.balance = r.balance_before - r.amount, w.updated_at = CURRENT_TIMESTAMP;

COMMIT;
DROP TEMPORARY TABLE legacy_wallet_bonus_reversals;
