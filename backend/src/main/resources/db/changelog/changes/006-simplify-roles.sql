--liquibase formatted sql

--changeset invoiceiq:019-simplify-roles-to-user-manager-admin
UPDATE organization_membership
SET role_code = CASE role_code
    WHEN 'PLATFORM_ADMIN'   THEN 'ADMIN'
    WHEN 'ORG_ADMIN'        THEN 'ADMIN'
    WHEN 'APPROVER'         THEN 'MANAGER'
    WHEN 'REVIEWER'         THEN 'MANAGER'
    WHEN 'FINANCE_OPERATOR' THEN 'USER'
    WHEN 'AUDITOR'          THEN 'USER'
    ELSE role_code
END
WHERE role_code IN ('PLATFORM_ADMIN', 'ORG_ADMIN', 'FINANCE_OPERATOR', 'REVIEWER', 'APPROVER', 'AUDITOR');

UPDATE approval_task
SET assignee_role_code = 'MANAGER'
WHERE assignee_role_code = 'APPROVER';

ALTER TABLE organization_membership
    DROP CONSTRAINT IF EXISTS chk_org_membership_role;

ALTER TABLE organization_membership
    ADD CONSTRAINT chk_org_membership_role CHECK (role_code IN ('USER', 'MANAGER', 'ADMIN'));
