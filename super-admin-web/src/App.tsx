import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ToastProvider } from './components/UiKit';
import { Layout } from './components/Layout';
import { LoginPage } from './pages/LoginPage';
import { DashboardPage } from './pages/DashboardPage';
import { HospitalsPage } from './pages/HospitalsPage';
import { UsersRolesPage } from './pages/UsersRolesPage';
import { ConfigAuditPage } from './pages/ConfigAuditPage';
import { AiAssistantPage } from './pages/AiAssistantPage';

const queryClient = new QueryClient();

function RequireSuperAdmin({ children }: { children: React.ReactNode }) {
  const token = localStorage.getItem('sa_access_token');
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
                <RequireSuperAdmin>
                  <Layout />
                </RequireSuperAdmin>
              }
            >
              <Route index element={<DashboardPage />} />
              <Route path="hospitals" element={<HospitalsPage />} />
              <Route path="users" element={<UsersRolesPage />} />
              <Route path="config" element={<ConfigAuditPage />} />
              <Route path="ai" element={<AiAssistantPage />} />
            </Route>
          </Routes>
        </BrowserRouter>
      </ToastProvider>
    </QueryClientProvider>
  );
}

export default App;
