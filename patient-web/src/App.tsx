import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthPage } from './pages/AuthPage';
import { PatientPortalPage } from './pages/PatientPortalPage';

const queryClient = new QueryClient();

function RequirePatient({ children }: { children: React.ReactNode }) {
  const token = localStorage.getItem('pat_access_token');
  if (!token) return <Navigate to="/login" replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<AuthPage />} />
          <Route path="/" element={<RequirePatient><PatientPortalPage /></RequirePatient>} />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  );
}

export default App;
