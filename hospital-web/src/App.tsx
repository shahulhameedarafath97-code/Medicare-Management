import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ToastProvider } from './components/UiKit';
import { Layout } from './components/Layout';
import { LoginPage } from './pages/LoginPage';
import { DashboardPage } from './pages/DashboardPage';
import { ConfigurationPage } from './pages/ConfigurationPage';
import { StaffDirectoryPage } from './pages/StaffDirectoryPage';
import { ReceptionTokensPage } from './pages/ReceptionTokensPage';
import { DoctorConsolePage } from './pages/DoctorConsolePage';
import { LabModulePage } from './pages/LabModulePage';
import { ScanModulePage } from './pages/ScanModulePage';
import { PharmacyPage } from './pages/PharmacyPage';
import { HospitalAiPage } from './pages/HospitalAiPage';

const queryClient = new QueryClient();

function RequireHospitalUser({ children }: { children: React.ReactNode }) {
  const token = localStorage.getItem('hosp_access_token');
  if (!token) return <Navigate to="/login" replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route
              path="/"
              element={
                <RequireHospitalUser>
                  <Layout />
                </RequireHospitalUser>
              }
            >
              <Route index element={<DashboardPage />} />
              <Route path="config" element={<ConfigurationPage />} />
              <Route path="staff" element={<StaffDirectoryPage />} />
              <Route path="reception" element={<ReceptionTokensPage />} />
              <Route path="doctor" element={<DoctorConsolePage />} />
              <Route path="lab" element={<LabModulePage />} />
              <Route path="scan" element={<ScanModulePage />} />
              <Route path="pharmacy" element={<PharmacyPage />} />
              <Route path="ai" element={<HospitalAiPage />} />
            </Route>
          </Routes>
        </BrowserRouter>
      </ToastProvider>
    </QueryClientProvider>
  );
}

export default App;
