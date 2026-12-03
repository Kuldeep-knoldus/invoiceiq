--liquibase formatted sql

--changeset invoiceiq:003-force-rls-on-tenant-tables
-- Ensure PostgreSQL Row-Level Security applies even to the table owner role (defense in depth).
ALTER TABLE organization_setting FORCE ROW LEVEL SECURITY;
