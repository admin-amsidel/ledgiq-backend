-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- UNDO of V2__report_indexes.sql. Never run at start-up: run by hand with db-tools/revert-last-migration.ps1 -Version 2
-- (after a backup, and after deploying a backend without V2). In the Supabase SQL editor instead: run
-- "set search_path to ledgiq;" first. Only indexes are dropped: no data is lost.

drop index if exists ix_stock_move_item_date;
drop index if exists ix_voucher_brand_date;
drop index if exists ix_posting_voucher;
drop index if exists ix_posting_ledger_date;

delete from flyway_schema_history where version = '2';
