-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
-- Quotations to customers and for items that are not in the masters: the customer's details and an item's name, HSN /
-- SAC and unit are kept on the quotation itself (its party_ledger_id or item_id is then empty). Invoices and the other
-- entries still use ledgers and items only (VoucherService checks it).
-- Undo: db/undo/U4__quotation_typed_party_items.sql (run by hand with db-tools/revert-last-migration.ps1).

alter table vouchers add column party_name varchar(150);
alter table vouchers add column party_address varchar(500);
alter table vouchers add column party_gstin varchar(15);
alter table vouchers add column party_phone varchar(20);

alter table voucher_lines add column item_name varchar(150);
alter table voucher_lines add column hsn_sac varchar(10);
alter table voucher_lines add column unit varchar(10);
