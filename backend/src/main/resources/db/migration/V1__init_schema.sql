-- MedNexus AI-Powered Multi-Hospital Healthcare Platform
-- Flyway V1: Complete Multi-Tenant Normalized Schema

CREATE TABLE hospitals (
    id UUID PRIMARY KEY,
    hospital_code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    hospital_type VARCHAR(64) NOT NULL,
    address VARCHAR(500) NOT NULL,
    city VARCHAR(100) NOT NULL,
    state VARCHAR(100) NOT NULL,
    country VARCHAR(100) NOT NULL,
    phone VARCHAR(32) NOT NULL,
    email VARCHAR(160) NOT NULL,
    logo_url VARCHAR(500),
    registration_number VARCHAR(100) NOT NULL,
    opening_hours VARCHAR(200),
    emergency_contact VARCHAR(32),
    description TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_hospitals_status ON hospitals(status);
CREATE INDEX idx_hospitals_city ON hospitals(city);

CREATE TABLE roles (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    scope VARCHAR(32) NOT NULL,
    description VARCHAR(255)
);

CREATE TABLE permissions (
    id UUID PRIMARY KEY,
    code VARCHAR(100) NOT NULL UNIQUE,
    module VARCHAR(64) NOT NULL,
    description VARCHAR(255)
);

CREATE TABLE role_permissions (
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE users (
    id UUID PRIMARY KEY,
    hospital_id UUID REFERENCES hospitals(id) ON DELETE SET NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(160) NOT NULL,
    phone VARCHAR(32),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    email_verified BOOLEAN NOT NULL DEFAULT TRUE,
    failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMP WITH TIME ZONE,
    last_login_at TIMESTAMP WITH TIME ZONE,
    password_reset_token VARCHAR(128),
    password_reset_expires_at TIMESTAMP WITH TIME ZONE,
    fcm_token VARCHAR(512),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_users_hospital ON users(hospital_id);
CREATE INDEX idx_users_status ON users(status);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    replaced_by_hash VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);

CREATE TABLE login_attempts (
    id UUID PRIMARY KEY,
    email VARCHAR(160) NOT NULL,
    ip_address VARCHAR(64),
    success BOOLEAN NOT NULL,
    failure_reason VARCHAR(255),
    attempted_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_login_attempts_email ON login_attempts(email, attempted_at);

CREATE TABLE departments (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    schedule_summary VARCHAR(255),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_department_hospital_code UNIQUE (hospital_id, code)
);

CREATE INDEX idx_departments_hospital ON departments(hospital_id);

CREATE TABLE doctors (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    department_id UUID REFERENCES departments(id) ON DELETE SET NULL,
    doctor_code VARCHAR(32) NOT NULL,
    full_name VARCHAR(160) NOT NULL,
    profile_photo_url VARCHAR(500),
    qualification VARCHAR(200) NOT NULL,
    specialization VARCHAR(160) NOT NULL,
    experience_years INTEGER NOT NULL DEFAULT 0,
    consultation_type VARCHAR(32) NOT NULL DEFAULT 'IN_PERSON',
    available_days VARCHAR(120) NOT NULL DEFAULT 'MON,TUE,WED,THU,FRI,SAT',
    working_hours VARCHAR(64) NOT NULL DEFAULT '09:00-17:00',
    appointment_duration_minutes INTEGER NOT NULL DEFAULT 15,
    daily_token_limit INTEGER NOT NULL DEFAULT 30,
    consultation_fee NUMERIC(10,2) NOT NULL DEFAULT 0.00,
    engagement_type VARCHAR(32) NOT NULL DEFAULT 'IN_HOSPITAL',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_doctor_hospital_code UNIQUE (hospital_id, doctor_code)
);

CREATE INDEX idx_doctors_hospital ON doctors(hospital_id);
CREATE INDEX idx_doctors_dept ON doctors(department_id);
CREATE INDEX idx_doctors_user ON doctors(user_id);

CREATE TABLE doctor_schedules (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    doctor_id UUID NOT NULL REFERENCES doctors(id) ON DELETE CASCADE,
    day_of_week VARCHAR(16) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    slot_duration_minutes INTEGER NOT NULL DEFAULT 15,
    max_tokens INTEGER NOT NULL DEFAULT 30,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_doctor_schedules_doc ON doctor_schedules(doctor_id);

CREATE TABLE nurses (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    department_id UUID REFERENCES departments(id) ON DELETE SET NULL,
    nurse_code VARCHAR(32) NOT NULL,
    full_name VARCHAR(160) NOT NULL,
    duty_schedule VARCHAR(120),
    permissions_json TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_nurse_hospital_code UNIQUE (hospital_id, nurse_code)
);

CREATE INDEX idx_nurses_hospital ON nurses(hospital_id);

CREATE TABLE hospital_staff (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    department_id UUID REFERENCES departments(id) ON DELETE SET NULL,
    staff_code VARCHAR(32) NOT NULL,
    staff_type VARCHAR(64) NOT NULL,
    enabled_modules TEXT,
    custom_permissions TEXT,
    restrict_patient_records BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_staff_hospital_code UNIQUE (hospital_id, staff_code)
);

CREATE INDEX idx_hospital_staff_hospital ON hospital_staff(hospital_id);
CREATE INDEX idx_hospital_staff_user ON hospital_staff(user_id);

CREATE TABLE staff_profiles (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    staff_id UUID NOT NULL REFERENCES hospital_staff(id) ON DELETE CASCADE,
    designation VARCHAR(120),
    shift_schedule VARCHAR(120),
    notes TEXT
);

CREATE TABLE hospital_facilities (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    facility_code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    facility_type VARCHAR(64) NOT NULL,
    description TEXT,
    schedule_summary VARCHAR(255),
    booking_start_time TIME NOT NULL DEFAULT '08:00:00',
    booking_end_time TIME NOT NULL DEFAULT '20:00:00',
    daily_token_limit INTEGER NOT NULL DEFAULT 50,
    walk_in_allowed BOOLEAN NOT NULL DEFAULT TRUE,
    online_booking_allowed BOOLEAN NOT NULL DEFAULT TRUE,
    fee NUMERIC(10,2) NOT NULL DEFAULT 0.00,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_facility_hospital_code UNIQUE (hospital_id, facility_code)
);

CREATE INDEX idx_facilities_hospital ON hospital_facilities(hospital_id);

CREATE TABLE facility_services (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    facility_id UUID NOT NULL REFERENCES hospital_facilities(id) ON DELETE CASCADE,
    service_name VARCHAR(160) NOT NULL,
    price NUMERIC(10,2) NOT NULL DEFAULT 0.00,
    duration_minutes INTEGER NOT NULL DEFAULT 20,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE patients (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    global_patient_id VARCHAR(32) NOT NULL UNIQUE,
    full_name VARCHAR(160) NOT NULL,
    email VARCHAR(160) NOT NULL,
    mobile_number VARCHAR(32) NOT NULL,
    date_of_birth DATE NOT NULL,
    gender VARCHAR(24) NOT NULL,
    address VARCHAR(500),
    emergency_contact VARCHAR(160),
    blood_group VARCHAR(16),
    allergies TEXT,
    chronic_conditions TEXT,
    identity_hash VARCHAR(128) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_patients_global_id ON patients(global_patient_id);
CREATE INDEX idx_patients_mobile ON patients(mobile_number);
CREATE INDEX idx_patients_identity_hash ON patients(identity_hash);

CREATE TABLE hospital_patients (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    hospital_mrn VARCHAR(64) NOT NULL,
    registered_via VARCHAR(32) NOT NULL,
    first_visit_at TIMESTAMP WITH TIME ZONE NOT NULL,
    last_visit_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_hospital_patient UNIQUE (hospital_id, patient_id),
    CONSTRAINT uq_hospital_mrn UNIQUE (hospital_id, hospital_mrn)
);

CREATE INDEX idx_hospital_patients_hosp ON hospital_patients(hospital_id);
CREATE INDEX idx_hospital_patients_pat ON hospital_patients(patient_id);

CREATE TABLE patient_consents (
    id UUID PRIMARY KEY,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    source_hospital_id UUID REFERENCES hospitals(id) ON DELETE CASCADE,
    target_hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    share_medical_history BOOLEAN NOT NULL DEFAULT FALSE,
    share_prescriptions BOOLEAN NOT NULL DEFAULT FALSE,
    share_lab_reports BOOLEAN NOT NULL DEFAULT FALSE,
    share_scan_reports BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'GRANTED',
    granted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked_at TIMESTAMP WITH TIME ZONE,
    expires_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_patient_consents_pat_target ON patient_consents(patient_id, target_hospital_id, status);

CREATE TABLE record_access (
    id UUID PRIMARY KEY,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    granted_to_user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    access_scope VARCHAR(64) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE appointment_slots (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    doctor_id UUID REFERENCES doctors(id) ON DELETE CASCADE,
    facility_id UUID REFERENCES hospital_facilities(id) ON DELETE CASCADE,
    slot_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    max_capacity INTEGER NOT NULL DEFAULT 1,
    booked_count INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_slots_hospital_date ON appointment_slots(hospital_id, slot_date);

CREATE TABLE appointments (
    id UUID PRIMARY KEY,
    appointment_code VARCHAR(32) NOT NULL UNIQUE,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    department_id UUID REFERENCES departments(id) ON DELETE SET NULL,
    doctor_id UUID REFERENCES doctors(id) ON DELETE SET NULL,
    facility_id UUID REFERENCES hospital_facilities(id) ON DELETE SET NULL,
    slot_id UUID REFERENCES appointment_slots(id) ON DELETE SET NULL,
    appointment_date DATE NOT NULL,
    appointment_time TIME,
    booking_channel VARCHAR(32) NOT NULL,
    appointment_type VARCHAR(32) NOT NULL,
    reason TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'BOOKED',
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_appointments_hospital_date ON appointments(hospital_id, appointment_date);
CREATE INDEX idx_appointments_patient ON appointments(patient_id);
CREATE INDEX idx_appointments_doctor_date ON appointments(doctor_id, appointment_date);

CREATE TABLE token_counters (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    target_type VARCHAR(32) NOT NULL,
    target_id UUID NOT NULL,
    token_date DATE NOT NULL,
    last_token_number INTEGER NOT NULL DEFAULT 0,
    daily_limit INTEGER NOT NULL,
    CONSTRAINT uq_token_counter UNIQUE (hospital_id, target_type, target_id, token_date)
);

CREATE TABLE tokens (
    id UUID PRIMARY KEY,
    token_code VARCHAR(32) NOT NULL UNIQUE,
    token_number INTEGER NOT NULL,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    department_id UUID REFERENCES departments(id) ON DELETE SET NULL,
    doctor_id UUID REFERENCES doctors(id) ON DELETE SET NULL,
    facility_id UUID REFERENCES hospital_facilities(id) ON DELETE SET NULL,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    appointment_id UUID REFERENCES appointments(id) ON DELETE SET NULL,
    target_type VARCHAR(32) NOT NULL,
    target_id UUID NOT NULL,
    appointment_date DATE NOT NULL,
    booking_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'BOOKED',
    queue_position INTEGER NOT NULL,
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_token_number_per_target_date UNIQUE (hospital_id, target_type, target_id, appointment_date, token_number)
);

CREATE INDEX idx_tokens_hospital_date ON tokens(hospital_id, appointment_date);
CREATE INDEX idx_tokens_target_date ON tokens(target_type, target_id, appointment_date);
CREATE INDEX idx_tokens_patient ON tokens(patient_id);

CREATE TABLE consultations (
    id UUID PRIMARY KEY,
    consultation_code VARCHAR(32) NOT NULL UNIQUE,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    doctor_id UUID NOT NULL REFERENCES doctors(id) ON DELETE CASCADE,
    appointment_id UUID REFERENCES appointments(id) ON DELETE SET NULL,
    token_id UUID REFERENCES tokens(id) ON DELETE SET NULL,
    symptoms TEXT,
    diagnosis TEXT,
    clinical_notes TEXT,
    vitals_json TEXT,
    follow_up_date DATE,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_consultations_hospital ON consultations(hospital_id);
CREATE INDEX idx_consultations_patient ON consultations(patient_id);
CREATE INDEX idx_consultations_doctor ON consultations(doctor_id);

CREATE TABLE prescriptions (
    id UUID PRIMARY KEY,
    prescription_code VARCHAR(32) NOT NULL UNIQUE,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    doctor_id UUID NOT NULL REFERENCES doctors(id) ON DELETE CASCADE,
    consultation_id UUID NOT NULL REFERENCES consultations(id) ON DELETE CASCADE,
    diagnosis TEXT NOT NULL,
    symptoms TEXT,
    instructions TEXT,
    follow_up_date DATE,
    doctor_signature VARCHAR(160),
    finalized BOOLEAN NOT NULL DEFAULT TRUE,
    amendment_of_id UUID REFERENCES prescriptions(id) ON DELETE SET NULL,
    amendment_reason TEXT,
    prescribed_date DATE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_prescriptions_hospital ON prescriptions(hospital_id);
CREATE INDEX idx_prescriptions_patient ON prescriptions(patient_id);

CREATE TABLE prescription_items (
    id UUID PRIMARY KEY,
    prescription_id UUID NOT NULL REFERENCES prescriptions(id) ON DELETE CASCADE,
    medicine_name VARCHAR(200) NOT NULL,
    dosage VARCHAR(100) NOT NULL,
    frequency VARCHAR(100) NOT NULL,
    duration VARCHAR(100) NOT NULL,
    instructions VARCHAR(255)
);

CREATE TABLE lab_categories (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(255),
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE lab_tests (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    category_id UUID REFERENCES lab_categories(id) ON DELETE SET NULL,
    test_code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    sample_type VARCHAR(80) NOT NULL,
    parameters_json TEXT,
    price NUMERIC(10,2) NOT NULL DEFAULT 0.00,
    turnaround_hours INTEGER NOT NULL DEFAULT 24,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_lab_test_hospital_code UNIQUE (hospital_id, test_code)
);

CREATE TABLE lab_orders (
    id UUID PRIMARY KEY,
    order_code VARCHAR(32) NOT NULL UNIQUE,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    doctor_id UUID REFERENCES doctors(id) ON DELETE SET NULL,
    consultation_id UUID REFERENCES consultations(id) ON DELETE SET NULL,
    token_id UUID REFERENCES tokens(id) ON DELETE SET NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ORDERED',
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_lab_orders_hospital ON lab_orders(hospital_id);
CREATE INDEX idx_lab_orders_patient ON lab_orders(patient_id);

CREATE TABLE lab_order_items (
    id UUID PRIMARY KEY,
    lab_order_id UUID NOT NULL REFERENCES lab_orders(id) ON DELETE CASCADE,
    lab_test_id UUID NOT NULL REFERENCES lab_tests(id) ON DELETE RESTRICT,
    test_name VARCHAR(160) NOT NULL,
    price NUMERIC(10,2) NOT NULL DEFAULT 0.00
);

CREATE TABLE lab_samples (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    lab_order_id UUID NOT NULL REFERENCES lab_orders(id) ON DELETE CASCADE,
    sample_barcode VARCHAR(64) NOT NULL UNIQUE,
    sample_type VARCHAR(80) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'COLLECTED',
    collected_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    collected_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE lab_reports (
    id UUID PRIMARY KEY,
    report_code VARCHAR(32) NOT NULL UNIQUE,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    lab_order_id UUID NOT NULL REFERENCES lab_orders(id) ON DELETE CASCADE,
    doctor_id UUID REFERENCES doctors(id) ON DELETE SET NULL,
    test_name VARCHAR(160) NOT NULL,
    sample_type VARCHAR(80),
    sample_collection_date TIMESTAMP WITH TIME ZONE,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    technician_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    verified_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    verified_at TIMESTAMP WITH TIME ZONE,
    published_at TIMESTAMP WITH TIME ZONE,
    amendment_of_id UUID REFERENCES lab_reports(id) ON DELETE SET NULL,
    amendment_reason TEXT,
    remarks TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_lab_reports_hospital ON lab_reports(hospital_id);
CREATE INDEX idx_lab_reports_patient ON lab_reports(patient_id);

CREATE TABLE lab_report_results (
    id UUID PRIMARY KEY,
    lab_report_id UUID NOT NULL REFERENCES lab_reports(id) ON DELETE CASCADE,
    parameter_name VARCHAR(160) NOT NULL,
    result_value VARCHAR(160) NOT NULL,
    unit VARCHAR(64),
    reference_range VARCHAR(120),
    flag VARCHAR(32)
);

CREATE TABLE scan_services (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    service_code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    modality VARCHAR(64) NOT NULL,
    price NUMERIC(10,2) NOT NULL DEFAULT 0.00,
    working_hours VARCHAR(120),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_scan_service_hospital_code UNIQUE (hospital_id, service_code)
);

CREATE TABLE scan_orders (
    id UUID PRIMARY KEY,
    order_code VARCHAR(32) NOT NULL UNIQUE,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    doctor_id UUID REFERENCES doctors(id) ON DELETE SET NULL,
    consultation_id UUID REFERENCES consultations(id) ON DELETE SET NULL,
    scan_service_id UUID NOT NULL REFERENCES scan_services(id) ON DELETE RESTRICT,
    token_id UUID REFERENCES tokens(id) ON DELETE SET NULL,
    clinical_indication TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'ORDERED',
    dicom_study_uid VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_scan_orders_hospital ON scan_orders(hospital_id);
CREATE INDEX idx_scan_orders_patient ON scan_orders(patient_id);

CREATE TABLE scan_reports (
    id UUID PRIMARY KEY,
    report_code VARCHAR(32) NOT NULL UNIQUE,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    scan_order_id UUID NOT NULL REFERENCES scan_orders(id) ON DELETE CASCADE,
    findings TEXT NOT NULL,
    impression TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    technician_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    verified_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    image_storage_key VARCHAR(512),
    dicom_pacs_reference VARCHAR(255),
    verified_at TIMESTAMP WITH TIME ZONE,
    published_at TIMESTAMP WITH TIME ZONE,
    amendment_of_id UUID REFERENCES scan_reports(id) ON DELETE SET NULL,
    amendment_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_scan_reports_hospital ON scan_reports(hospital_id);
CREATE INDEX idx_scan_reports_patient ON scan_reports(patient_id);

CREATE TABLE medical_records (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    record_type VARCHAR(64) NOT NULL,
    reference_id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    summary TEXT,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_medical_records_patient ON medical_records(patient_id);
CREATE INDEX idx_medical_records_hospital ON medical_records(hospital_id);

CREATE TABLE medical_documents (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    medical_record_id UUID REFERENCES medical_records(id) ON DELETE SET NULL,
    file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(120) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    document_type VARCHAR(64) NOT NULL,
    uploaded_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    hospital_id UUID REFERENCES hospitals(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    channel VARCHAR(32) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    delivery_status VARCHAR(32) NOT NULL DEFAULT 'SENT',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_notifications_user ON notifications(user_id, is_read);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY,
    hospital_id UUID REFERENCES hospitals(id) ON DELETE SET NULL,
    actor_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    actor_email VARCHAR(160),
    actor_role VARCHAR(64),
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(80) NOT NULL,
    resource_id VARCHAR(120),
    outcome VARCHAR(32) NOT NULL,
    details TEXT,
    ip_address VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_audit_logs_hospital ON audit_logs(hospital_id, created_at);
CREATE INDEX idx_audit_logs_actor ON audit_logs(actor_user_id, created_at);

CREATE TABLE ai_conversations (
    id UUID PRIMARY KEY,
    hospital_id UUID REFERENCES hospitals(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    assistant_role VARCHAR(64) NOT NULL,
    prompt TEXT NOT NULL,
    response TEXT NOT NULL,
    provider_name VARCHAR(64) NOT NULL,
    requires_review BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_ai_conversations_user ON ai_conversations(user_id, created_at);

CREATE TABLE ai_usage_logs (
    id UUID PRIMARY KEY,
    hospital_id UUID REFERENCES hospitals(id) ON DELETE SET NULL,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    assistant_role VARCHAR(64) NOT NULL,
    provider_name VARCHAR(64) NOT NULL,
    model_name VARCHAR(100),
    prompt_tokens INTEGER NOT NULL DEFAULT 0,
    completion_tokens INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE platform_settings (
    setting_key VARCHAR(120) PRIMARY KEY,
    setting_value TEXT NOT NULL,
    category VARCHAR(64) NOT NULL,
    description VARCHAR(255),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE hospital_settings (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    setting_key VARCHAR(120) NOT NULL,
    setting_value TEXT NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_hospital_setting UNIQUE (hospital_id, setting_key)
);

-- Future-ready subscription architecture (no payment execution in v1)
CREATE TABLE subscription_plans (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    tier VARCHAR(32) NOT NULL,
    monthly_ai_limit INTEGER NOT NULL,
    features_json TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE patient_subscriptions (
    id UUID PRIMARY KEY,
    patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    plan_id UUID NOT NULL REFERENCES subscription_plans(id) ON DELETE RESTRICT,
    status VARCHAR(32) NOT NULL DEFAULT 'FREE',
    payment_gateway_ref VARCHAR(128),
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
