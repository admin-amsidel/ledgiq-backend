-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- UNDO of V6__bill_discount_gst.sql. Never run at start-up: run by hand with db-tools/revert-last-migration.ps1 -Version 6
-- (after a backup, and after deploying a backend without V6). In the Supabase SQL editor instead: run
-- "set search_path to ledgiq;" first.
-- LOSES DATA: how a discount on the total and a quotation's single GST rate were entered. Line amounts, GST, totals and
-- the postings already include them and stay as they are; opening such an entry to change it shows the discount spread
-- over the lines no more, so re-enter it before saving.

alter table vouchers drop column if exists bill_gst_rate;
alter table vouchers drop column if exists bill_discount;
alter table vouchers drop column if exists bill_discount_value;
alter table vouchers drop column if exists bill_discount_type;

delete from flyway_schema_history where version = '6';
