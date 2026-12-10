-- STAN (System Trace Audit Number) for PSP -> bank requests (spec Table 2).
-- Starts at 200000 because the seed data already uses 100001-100005.
CREATE SEQUENCE stan_seq START WITH 200000 INCREMENT BY 1;
