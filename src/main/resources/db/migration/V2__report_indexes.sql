-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
-- Indexes the reports read by: ledger balances to a date, day book by date, stock by item and date.
-- Undo: db/undo/U2__report_indexes.sql (run by hand with db-tools/revert-last-migration.ps1).

create index ix_posting_ledger_date on postings (brand_id, ledger_id, posting_date);
create index ix_posting_voucher on postings (voucher_id);
create index ix_voucher_brand_date on vouchers (brand_id, voucher_date);
create index ix_stock_move_item_date on stock_moves (brand_id, item_id, move_date);
