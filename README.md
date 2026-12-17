# MedNexus — AI-Powered Multi-Hospital Healthcare Platform

A modern, multi-tenant healthcare management ecosystem connecting a **Super Admin Web Portal**, **Hospital Management & Clinical Web Portal**, **Patient Web Portal**, and **Flutter Patient Mobile Application** to a unified **Java 21 / Spring Boot 3.4** backend and **PostgreSQL** central database.

---

## Architecture Overview

```
+-------------------------------------------------------------------+
|                        Client Interfaces                          |
|  1. Super Admin Web (React/TS/Vite/Tailwind) -> :5173             |
|  2. Hospital & Staff Web (React/TS/Vite)     -> :5174             |
|  3. Patient Web Dashboard (React/TS/Vite)    -> :5175             |
|  4. Patient Mobile App (Flutter / Dart / FCM Android+iOS)         |
+---------------------------------+---------------------------------+
                                  | REST + JWT + SSE
                                  v
+-------------------------------------------------------------------+
|              Spring Boot 3.4 Shared Backend API (:8080)           |
|  - JWT + Refresh Token Rotation + RBAC (11 Roles, 19 Permissions) |
|  - Strict Hospital Tenant Isolation (hospital_id enforcement)     |
|  - Atomic Concurrent Token Booking (Pessimistic Lock + SSE)       |
|  - Clinical Consultations, Immutable Prescriptions & PDF Export   |
|  - Lab & Scan Centre Workflows + Object Storage + DICOM-ready UID |
|  - Cross-Hospital Patient Consent & Record Access Isolation       |
|  - Provider-Independent AI Orchestrator (Role & Safety Guarded)   |
|  - In-App, Email, and Firebase Cloud Messaging Notifications      |
+---------------------------------+---------------------------------+
                                  | Flyway Migrations (V1 + V2)
                                  v
+-------------------------------------------------------------------+
|            PostgreSQL 16 Database + Object File Storage           |
+-------------------------------------------------------------------+
```

---

## Repository Structure

| Directory | Description |
|---|---|
| `backend/` | Java 21 / Spring Boot 3.4.1 REST API, Flyway SQL migrations (`V1__init_schema.sql`, `V2__seed_core_roles_permissions.sql`), OpenAPI/Swagger, OpenPDF generator, and JUnit 5 integration tests. |
| `super-admin-web/` | React + TypeScript + Vite + Tailwind CSS portal for Platform Owners (`platform-admin.healthcare.local`). |
| `hospital-web/` | React + TypeScript + Vite + Tailwind CSS role-aware portal for Hospital Admins, Doctors, Nurses, Receptionists, Lab Staff, Radiology Staff, and Pharmacists. |
| `patient-web/` | React + TypeScript + Vite + Tailwind CSS Patient Dashboard for searching hospitals, booking live tokens, downloading PDFs, managing cross-hospital sharing consent, and using the AI Health Assistant. |
| `patient-mobile/` | Complete Flutter / Dart mobile application (`android/` + `lib/`) with secure JWT refresh, FCM push notifications, hospital search, token booking, PDF downloads, consent toggles, and AI Health Assistant. |
| `docker-compose.yml` | Full stack orchestration with PostgreSQL 16, Backend, and all 3 Web Portals. |
| `.github/workflows/ci.yml` | GitHub Actions CI pipeline for backend tests and frontend production builds. |

---

## Quick Start (Local Development)

### 1. Environment Variables
Copy `.env.example` to `.env` and fill in your local values (never commit `.env` or production credentials).

### 2. Run Backend (Spring Boot)
- **With PostgreSQL**: Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` and run:
  ```bash
  cd backend
  mvn spring-boot:run
  ```
- **Zero-dependency Local Dev Mode (H2 PostgreSQL compatibility mode + demo seed)**:
  ```bash
  cd backend
  mvn spring-boot:run -Dspring-boot.run.profiles=dev
  ```
  - Swagger / OpenAPI UI: `http://localhost:8080/swagger-ui.html`
  - Demo accounts (when `dev` profile runs with `DEMO_DEFAULT_PASSWORD` set):
    - Super Admin: `superadmin@mednexus.local`
    - Hospital A Admin (Sunrise Multispecialty): `admin@sunrise.local`
    - Hospital A Doctor: `doctor@sunrise.local`
    - Hospital A Nurse: `nurse@sunrise.local`
    - Hospital A Receptionist: `reception@sunrise.local`
    - Hospital A Lab Admin: `lab@sunrise.local`
    - Hospital A Radiology Admin: `scan@sunrise.local`
    - Hospital A Pharmacist: `pharmacy@sunrise.local`
    - Hospital B Admin (Metro Heart): `admin@metroheart.local`
    - Global Patient (`PAT-900001`): `patient@mednexus.local`

### 3. Run Web Portals
In separate terminals:
```bash
cd super-admin-web && npm install && npm run dev   # http://localhost:5173
cd hospital-web    && npm install && npm run dev   # http://localhost:5174
cd patient-web     && npm install && npm run dev   # http://localhost:5175
```
(Optional hosts entry for suggested local domain: `127.0.0.1 platform-admin.healthcare.local`)

### 4. Run Docker Compose (Full Stack + PostgreSQL 16)
```bash
cp .env.example .env
# Edit .env with DB_PASSWORD and JWT_SECRET
docker compose up --build
```

### 5. Run Flutter Mobile App
```bash
cd patient-mobile
flutter pub get
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/api/v1
```
(Place your Firebase `google-services.json` in `patient-mobile/android/app/` for live FCM push notifications.)

---

## Automated Verification & Tests

Run the backend integration & concurrency test suite:
```bash
cd backend
mvn test
```

Verified behaviors covered in `HealthcarePlatformIntegrationTests`:
1. **Authentication & Security**: JWT issuance, refresh token rotation, and reuse replay detection.
2. **Super Admin Lifecycle**: Hospital onboarding, activation/suspension, and Hospital Admin assignment.
3. **RBAC & Privilege Escalation Prevention**: Hospital Admin cannot assign `SUPER_ADMIN`; Receptionist cannot issue prescriptions.
4. **Strict Multi-Tenant Isolation**: Hospital B receives `403 Forbidden` when attempting to access or mutate Hospital A resources.
5. **Global Patient ID & Duplicate Prevention**: Generates permanent `PAT-900001+` IDs and blocks duplicate identity registration (`409 Conflict`).
6. **Atomic Concurrent Token Booking**: 5 simultaneous threads (Reception + Patient Mobile App) receive sequential unique tokens `1..5` with zero collisions, and the 6th booking is rejected at daily limit `5`.
7. **Clinical & Diagnostics**: Consultations, finalized immutable prescriptions (amendment workflow + PDF export), Lab sample-to-verified-PDF publication (unverified blocked for patients), and Scan orders-to-verified-PDF publication.
8. **Cross-Hospital Patient Consent**: Hospital B sees zero records from Hospital A until the patient explicitly grants consent, and loses access immediately upon consent revocation.
9. **Role-Scoped AI & Safety Guards**: Patient blocked from Super Admin AI; Doctor AI enforces `requiresDoctorApproval=true`; Patient AI triggers `emergencyAlert=true` on emergency symptoms.

---

## Future-Ready Architecture Notes
- **Subscriptions**: `subscription_plans` and `patient_subscriptions` tables plus Super Admin plan management views are scaffolded with payments intentionally disabled in v1.
- **DICOM / PACS**: `scan_orders.dicom_study_uid` and `scan_reports.dicom_pacs_reference` store study UIDs/references while large imaging files reside in `DocumentStorageService` outside PostgreSQL.
