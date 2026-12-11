-- Drop enum check constraint on roles.name to allow user-managed custom roles
ALTER TABLE roles DROP CONSTRAINT IF EXISTS roles_name_check;
