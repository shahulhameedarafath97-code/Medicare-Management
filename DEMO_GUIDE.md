# MedNexus Client Demo Guide (GitHub + Render + WhatsApp APK)

Follow these exact steps to deploy the full platform on Render and build the Android APK to share with your client on WhatsApp.

---

## Step 1: Push Project to GitHub
Initialize Git inside `d:\healthcare-platform` and push to a GitHub repository:

```powershell
cd d:\healthcare-platform
git init
git add .
git commit -m "Initial MedNexus Multi-Hospital Healthcare Platform"
git branch -M main
git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git
git push -u origin main
```

---

## Step 2: Deploy One-Click Stack on Render (`render.yaml`)
1. Sign in to **https://dashboard.render.com**.
2. Click **New +** -> **Blueprint**.
3. Connect your GitHub repository (`render.yaml` is automatically detected).
4. When Render prompts for environment variables:
   - `DEMO_DEFAULT_PASSWORD`: Enter a demo password you want to share with your client (for example `MedNexusDemo@2026!`).
   - `AI_API_KEY` *(optional)*: Leave blank to use the built-in clinical/operations AI rules engine, or paste an OpenAI-compatible key.
5. Click **Apply** and wait ~4–6 minutes for Render to provision:
   - `mednexus-db` (PostgreSQL 16)
   - `mednexus-backend` (Spring Boot API + Swagger UI at `/swagger-ui.html`)
   - `mednexus-super-admin` (Super Admin Portal link)
   - `mednexus-hospital` (Hospital Admin, Doctor, Nurse, Reception, Lab, Scan & Pharmacy Portal link)
   - `mednexus-patient` (Patient Web Dashboard link)

> **Render Free Tier Tip**: Free Web Services sleep after 15 minutes of inactivity. Open `https://<your-backend>.onrender.com/actuator/health` 1 minute before your client call so it wakes up instantly.

---

## Step 3: Build the Flutter Android APK & Send on WhatsApp
Because GitHub Actions builds the APK in the cloud (no Android Studio needed on your PC):

1. Open your GitHub repository -> **Actions** tab -> **Build Patient Android APK**.
2. Click **Run workflow**.
3. Paste your Render backend URL + `/api/v1` into `api_base_url`, for example:
   `https://mednexus-backend.onrender.com/api/v1`
   *(Note: If your Render backend has a suffix like `mednexus-backend-abcd.onrender.com`, use that exact URL—and the app also has a Gear icon on the login screen to edit the URL anytime.)*
4. When the workflow finishes (~3 minutes), download the **`mednexus-patient-demo-apk`** zip from the workflow run Artifacts, extract `mednexus-patient-demo.apk`, and send it directly to your client via **WhatsApp**!
   *(On Android, the client taps the APK in WhatsApp -> "Allow from this source" -> Install.)*

---

## Step 4: Demo Accounts to Show Your Client
All accounts below are automatically seeded on first startup (`SEED_DEMO_DATA=true`) using the `DEMO_DEFAULT_PASSWORD` you entered on Render:

| Portal | Role | Login Email |
|---|---|---|
| **Super Admin Web** | Platform Owner | `superadmin@mednexus.local` |
| **Hospital Web (Sunrise)** | Hospital Admin | `admin@sunrise.local` |
| **Hospital Web (Sunrise)** | Cardiologist Doctor | `doctor@sunrise.local` |
| **Hospital Web (Sunrise)** | Nurse | `nurse@sunrise.local` |
| **Hospital Web (Sunrise)** | Receptionist | `reception@sunrise.local` |
| **Hospital Web (Sunrise)** | Lab Admin | `lab@sunrise.local` |
| **Hospital Web (Sunrise)** | Radiology Admin | `scan@sunrise.local` |
| **Hospital Web (Sunrise)** | Pharmacist | `pharmacy@sunrise.local` |
| **Hospital Web (Metro Heart)** | Second Hospital Admin (Isolation Demo) | `admin@metroheart.local` |
| **Patient App / Web** | Global Patient (`PAT-900001`) | `patient@mednexus.local` |

---

## Suggested 5-Minute Client Demo Script
1. **Super Admin Portal**: Log in as `superadmin@mednexus.local` -> show live cross-hospital KPIs, create/activate a hospital, assign a Hospital Admin, and ask the **Super Admin AI** to summarize platform stats.
2. **Hospital Admin Portal**: Log in as `admin@sunrise.local` -> show dynamic Hospital Dashboard, Departments, Doctors (with daily token limit), Staff RBAC, and Facilities.
3. **Real-Time Shared Token Demo (Reception + Patient App Side-by-Side)**:
   - Open `hospital-web` as `reception@sunrise.local` -> **Patients & Token Queue** -> book a walk-in token for `PAT-900001` with Dr. Kavitha Rao (limit 10).
   - Open `patient-mobile` APK (or `patient-web`) as `patient@mednexus.local` -> show live **Booked / Remaining / Next Token**, book the next token from Mobile, and watch Reception's queue update immediately!
4. **Doctor -> Lab -> Scan -> Patient PDF**:
   - Doctor (`doctor@sunrise.local`) completes consultation, creates a finalized Prescription, orders a Lab Test & Scan.
   - Lab (`lab@sunrise.local`) collects sample, enters results, verifies & publishes -> Patient downloads **Prescription PDF** & **Lab Report PDF** directly in the mobile app!
5. **Cross-Hospital Privacy & AI Safety**:
   - Log in as `admin@metroheart.local` (Hospital B) -> show Hospital A's records are hidden until the patient grants **Cross-Hospital Consent** in the Patient App!
   - Test **Patient AI** with `"chest pain"` to show the immediate Emergency Care Alert.
