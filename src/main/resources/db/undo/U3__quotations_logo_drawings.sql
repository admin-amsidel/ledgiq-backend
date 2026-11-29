-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- UNDO of V3__quotations_logo_drawings.sql. Never run at start-up: run by hand with
-- db-tools/revert-last-migration.ps1 -Version 3 (after a backup, and after deploying a backend without V3). In the
-- Supabase SQL editor instead: run "set search_path to ledgiq;" first.
-- LOSES DATA: every quotation, the company logos, the drawings on lines and the terms on entries.

alter table vouchers drop column if exists terms;
alter table voucher_lines drop column if exists design;
alter table brands drop column if exists logo_updated_at;
alter table brands drop column if exists logo;

delete from menu_access where checkpoint = '2011';

-- quotations post nothing, so removing them leaves the books as they are
delete from voucher_lines where voucher_id in (select id from vouchers where voucher_class = 'QUOTATION');
delete from vouchers where voucher_class = 'QUOTATION';
delete from voucher_types where voucher_class = 'QUOTATION';

alter table voucher_types drop constraint if exists voucher_types_voucher_class_check;
alter table voucher_types add constraint voucher_types_voucher_class_check check (voucher_class in ('SALES','PURCHASE',
    'RECEIPT','PAYMENT','JOURNAL','CONTRA','CREDIT_NOTE','DEBIT_NOTE'));

delete from flyway_schema_history where version = '3';
