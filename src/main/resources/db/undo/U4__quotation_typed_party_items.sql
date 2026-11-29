-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
--
-- UNDO of V4__quotation_typed_party_items.sql. Never run at start-up: run by hand with
-- db-tools/revert-last-migration.ps1 -Version 4 (after a backup, and after deploying a backend without V4). In the
-- Supabase SQL editor instead: run "set search_path to ledgiq;" first.
-- LOSES DATA: quotations to a typed customer or with a typed item are deleted whole (they cannot exist without these
-- columns); quotations to ledgers with items from the masters stay. Quotations post nothing, so the books do not change.

create temporary table typed_quotes on commit drop as
select v.id from vouchers v
where v.voucher_class = 'QUOTATION'
  and (v.party_ledger_id is null
       or exists (select 1 from voucher_lines l where l.voucher_id = v.id and l.item_id is null and l.ledger_id is null));
delete from voucher_lines where voucher_id in (select id from typed_quotes);
delete from vouchers where id in (select id from typed_quotes);

alter table voucher_lines drop column if exists unit;
alter table voucher_lines drop column if exists hsn_sac;
alter table voucher_lines drop column if exists item_name;

alter table vouchers drop column if exists party_phone;
alter table vouchers drop column if exists party_gstin;
alter table vouchers drop column if exists party_address;
alter table vouchers drop column if exists party_name;

delete from flyway_schema_history where version = '4';
