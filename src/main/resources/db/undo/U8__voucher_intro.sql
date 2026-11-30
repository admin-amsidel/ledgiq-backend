-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- UNDO of V8__voucher_intro.sql. Never run at start-up: run by hand with db-tools/revert-last-migration.ps1 -Version 8
-- (after a backup, and after deploying a backend without V8). In the Supabase SQL editor instead: run
-- "set search_path to ledgiq;" first.
-- LOSES DATA: the text typed before the items on quotations and invoices.

alter table vouchers drop column if exists intro;

delete from flyway_schema_history where version = '8';
