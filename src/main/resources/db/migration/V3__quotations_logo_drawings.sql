-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
-- Quotations, company logos and door / window drawings on lines.
--   * QUOTATION: a new voucher class. It has item lines and GST like a sales invoice but posts nothing and moves no stock.
--   * brands.logo: the company's logo as a data URL (image/png or jpeg, at most ~600 KB), printed on invoices and quotations.
--   * voucher_lines.design: a door / window drawing (JSON of the web app's Design), printed in the Design style.
--   * vouchers.terms: terms and conditions printed under a quotation or invoice.
-- Undo: db/undo/U3__quotations_logo_drawings.sql (run by hand with db-tools/revert-last-migration.ps1).

alter table voucher_types drop constraint if exists voucher_types_voucher_class_check;
alter table voucher_types add constraint voucher_types_voucher_class_check check (voucher_class in ('SALES','PURCHASE',
    'RECEIPT','PAYMENT','JOURNAL','CONTRA','CREDIT_NOTE','DEBIT_NOTE','QUOTATION'));

-- every company that exists already gets its quotation series
insert into voucher_types (brand_id, voucher_class, name, prefix, next_number)
select b.id, 'QUOTATION', 'Quotation', 'QTN/', 1
from brands b
where not exists (select 1 from voucher_types t where t.brand_id = b.id and t.voucher_class = 'QUOTATION');

-- billing staff who make sales invoices may make quotations (checkpoint 2011 = VCH_QUOTATION in Menus.java)
insert into menu_access (subject_type, subject_key, checkpoint)
select distinct a.subject_type, a.subject_key, '2011'
from menu_access a
where a.checkpoint = '2001'
  and not exists (select 1 from menu_access x where x.subject_type = a.subject_type and x.subject_key = a.subject_key
                  and x.checkpoint = '2011');

alter table brands add column logo text;
alter table brands add column logo_updated_at timestamp(6);

alter table voucher_lines add column design text;

alter table vouchers add column terms varchar(4000);
