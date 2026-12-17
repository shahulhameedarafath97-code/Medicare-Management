-- MedNexus Flyway V2: Core Roles, Permissions, Platform Settings & Future Subscription Templates

INSERT INTO roles (id, code, name, scope, description) VALUES
('10000000-0000-0000-0000-000000000001', 'SUPER_ADMIN', 'Super Admin', 'PLATFORM', 'Complete platform-level management access'),
('10000000-0000-0000-0000-000000000002', 'HOSPITAL_ADMIN', 'Hospital Admin', 'HOSPITAL', 'Full administrative control over assigned hospital'),
('10000000-0000-0000-0000-000000000003', 'DOCTOR', 'Doctor', 'HOSPITAL', 'Consultations, diagnoses, prescriptions, lab/scan ordering'),
('10000000-0000-0000-0000-000000000004', 'NURSE', 'Nurse', 'HOSPITAL', 'Vitals, nursing notes, assigned queue management'),
('10000000-0000-0000-0000-000000000005', 'RECEPTIONIST', 'Receptionist', 'HOSPITAL', 'Patient registration, appointments, token booking and queue'),
('10000000-0000-0000-0000-000000000006', 'LAB_ADMIN', 'Lab Admin', 'HOSPITAL', 'Laboratory catalog configuration and report verification'),
('10000000-0000-0000-0000-000000000007', 'LAB_TECHNICIAN', 'Lab Technician', 'HOSPITAL', 'Sample collection, processing, result entry, draft reports'),
('10000000-0000-0000-0000-000000000008', 'RADIOLOGY_ADMIN', 'Radiology Admin', 'HOSPITAL', 'Scan centre services configuration and report verification'),
('10000000-0000-0000-0000-000000000009', 'RADIOLOGY_TECHNICIAN', 'Radiology Technician', 'HOSPITAL', 'Scan processing, image upload, draft radiology reports'),
('10000000-0000-0000-0000-000000000010', 'PHARMACIST', 'Pharmacist', 'HOSPITAL', 'View authorized prescriptions and manage pharmacy queue'),
('10000000-0000-0000-0000-000000000011', 'PATIENT', 'Patient', 'PATIENT', 'Global patient profile, appointments, tokens, records, consent');

INSERT INTO permissions (id, code, module, description) VALUES
('20000000-0000-0000-0000-000000000001', 'PLATFORM_HOSPITALS_MANAGE', 'PLATFORM', 'Create, edit, activate, suspend hospitals'),
('20000000-0000-0000-0000-000000000002', 'PLATFORM_USERS_MANAGE', 'PLATFORM', 'Manage platform and hospital admin accounts'),
('20000000-0000-0000-0000-000000000003', 'PLATFORM_CONFIG_MANAGE', 'PLATFORM', 'Manage global platform configuration'),
('20000000-0000-0000-0000-000000000004', 'HOSPITAL_PROFILE_MANAGE', 'HOSPITAL', 'Manage assigned hospital profile and settings'),
('20000000-0000-0000-0000-000000000005', 'HOSPITAL_DEPARTMENTS_MANAGE', 'HOSPITAL', 'Manage hospital departments'),
('20000000-0000-0000-0000-000000000006', 'HOSPITAL_STAFF_MANAGE', 'HOSPITAL', 'Manage doctors, nurses, and staff accounts'),
('20000000-0000-0000-0000-000000000007', 'HOSPITAL_FACILITIES_MANAGE', 'HOSPITAL', 'Manage hospital facilities and booking rules'),
('20000000-0000-0000-0000-000000000008', 'PATIENT_REGISTER', 'RECEPTION', 'Register and search patients at hospital'),
('20000000-0000-0000-0000-000000000009', 'APPOINTMENT_MANAGE', 'TOKEN', 'Book and manage appointments and tokens'),
('20000000-0000-0000-0000-000000000010', 'CONSULTATION_MANAGE', 'CLINICAL', 'Conduct consultations and write clinical notes'),
('20000000-0000-0000-0000-000000000011', 'PRESCRIPTION_CREATE', 'CLINICAL', 'Create and finalize prescriptions'),
('20000000-0000-0000-0000-000000000012', 'VITALS_RECORD', 'NURSING', 'Record patient vitals and nursing notes'),
('20000000-0000-0000-0000-000000000013', 'LAB_PROCESS', 'LAB', 'Process samples and submit lab results'),
('20000000-0000-0000-0000-000000000014', 'LAB_VERIFY', 'LAB', 'Verify and publish lab reports'),
('20000000-0000-0000-0000-000000000015', 'SCAN_PROCESS', 'SCAN', 'Process scan orders and upload scan images'),
('20000000-0000-0000-0000-000000000016', 'SCAN_VERIFY', 'SCAN', 'Verify and publish radiology scan reports'),
('20000000-0000-0000-0000-000000000017', 'PHARMACY_VIEW', 'PHARMACY', 'View authorized prescriptions for dispensing'),
('20000000-0000-0000-0000-000000000018', 'MEDICAL_RECORDS_READ', 'RECORDS', 'Read authorized patient medical records'),
('20000000-0000-0000-0000-000000000019', 'AI_ASSISTANT_USE', 'AI', 'Use role-scoped AI assistant');

-- Role permission mappings
INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000001', id FROM permissions
WHERE code IN ('PLATFORM_HOSPITALS_MANAGE','PLATFORM_USERS_MANAGE','PLATFORM_CONFIG_MANAGE','AI_ASSISTANT_USE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000002', id FROM permissions
WHERE code IN ('HOSPITAL_PROFILE_MANAGE','HOSPITAL_DEPARTMENTS_MANAGE','HOSPITAL_STAFF_MANAGE','HOSPITAL_FACILITIES_MANAGE',
               'PATIENT_REGISTER','APPOINTMENT_MANAGE','LAB_VERIFY','SCAN_VERIFY','MEDICAL_RECORDS_READ','AI_ASSISTANT_USE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000003', id FROM permissions
WHERE code IN ('CONSULTATION_MANAGE','PRESCRIPTION_CREATE','APPOINTMENT_MANAGE','MEDICAL_RECORDS_READ','AI_ASSISTANT_USE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000004', id FROM permissions
WHERE code IN ('VITALS_RECORD','APPOINTMENT_MANAGE','MEDICAL_RECORDS_READ');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000005', id FROM permissions
WHERE code IN ('PATIENT_REGISTER','APPOINTMENT_MANAGE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000006', id FROM permissions
WHERE code IN ('LAB_PROCESS','LAB_VERIFY','APPOINTMENT_MANAGE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000007', id FROM permissions
WHERE code IN ('LAB_PROCESS','APPOINTMENT_MANAGE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000008', id FROM permissions
WHERE code IN ('SCAN_PROCESS','SCAN_VERIFY','APPOINTMENT_MANAGE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000009', id FROM permissions
WHERE code IN ('SCAN_PROCESS','APPOINTMENT_MANAGE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000010', id FROM permissions
WHERE code IN ('PHARMACY_VIEW','APPOINTMENT_MANAGE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000011', id FROM permissions
WHERE code IN ('APPOINTMENT_MANAGE','MEDICAL_RECORDS_READ','AI_ASSISTANT_USE');

-- Default platform configuration
INSERT INTO platform_settings (setting_key, setting_value, category, description, updated_at) VALUES
('platform.name', 'MedNexus Healthcare Network', 'GLOBAL', 'Platform display name', CURRENT_TIMESTAMP),
('platform.support_email', 'support@mednexus.local', 'GLOBAL', 'Platform support email', CURRENT_TIMESTAMP),
('features.subscriptions_enabled', 'false', 'FEATURE', 'Patient subscription billing toggle (future release)', CURRENT_TIMESTAMP),
('features.cross_hospital_consent_required', 'true', 'SECURITY', 'Require explicit patient consent for cross-hospital record access', CURRENT_TIMESTAMP),
('ai.enabled', 'true', 'AI', 'Master toggle for platform AI assistants', CURRENT_TIMESTAMP),
('ai.provider', 'auto', 'AI', 'AI provider strategy (auto, openai-compatible, clinical-fallback)', CURRENT_TIMESTAMP),
('notifications.email_enabled', 'false', 'NOTIFICATION', 'Enable SMTP email notifications', CURRENT_TIMESTAMP),
('notifications.fcm_enabled', 'false', 'NOTIFICATION', 'Enable Firebase Cloud Messaging push notifications', CURRENT_TIMESTAMP),
('security.max_failed_logins', '5', 'SECURITY', 'Maximum failed login attempts before temporary lockout', CURRENT_TIMESTAMP),
('security.lockout_minutes', '15', 'SECURITY', 'Account lockout duration in minutes', CURRENT_TIMESTAMP);

-- Future-ready subscription plans (payments disabled in v1)
INSERT INTO subscription_plans (id, code, name, tier, monthly_ai_limit, features_json, active, created_at) VALUES
('30000000-0000-0000-0000-000000000001', 'FREE_PLAN', 'Free Patient Plan', 'FREE', 30, '{"appointments":true,"tokens":true,"records":true,"aiQueriesPerMonth":30}', TRUE, CURRENT_TIMESTAMP),
('30000000-0000-0000-0000-000000000002', 'PREMIUM_PLAN', 'Premium Health Plan (Upcoming)', 'PREMIUM', 500, '{"appointments":true,"tokens":true,"records":true,"aiQueriesPerMonth":500,"prioritySupport":true}', FALSE, CURRENT_TIMESTAMP);
