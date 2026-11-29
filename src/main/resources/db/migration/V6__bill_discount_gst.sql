-- Copyright (c) 2026 IANEL Technologies. All rights reserved.
-- A discount on the total (quotations and sales invoices) and one GST rate for the whole quotation:
--   * bill_discount_type / bill_discount_value: as entered, PCT (a percent) or AMT (rupees).
--   * bill_discount: the rupees it came to. It is shared over the lines in proportion to their value, so each line's
--     taxable value (and its GST) is after it, and the books stay as they are for any invoice.
--   * bill_gst_rate: quotations only, one GST rate for every line (null = each line's own rate).
-- Undo: db/undo/U6__bill_discount_gst.sql (run by hand with db-tools/revert-last-migration.ps1).

alter table vouchers add column bill_discount_type varchar(3) check (bill_discount_type in ('PCT','AMT'));
alter table vouchers add column bill_discount_value numeric(18,2);
alter table vouchers add column bill_discount numeric(18,2) not null default 0;
alter table vouchers add column bill_gst_rate numeric(5,2);
