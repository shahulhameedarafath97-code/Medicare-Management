import axios from 'axios';

const renderHost = import.meta.env.VITE_API_HOST;
const resolvedRenderUrl = renderHost
  ? `https://${renderHost.includes('.') ? renderHost : `${renderHost}.onrender.com`}/api/v1`
  : undefined;

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || resolvedRenderUrl || 'http://localhost:8080/api/v1';

export const api = axios.create({
  baseURL: API_BASE_URL,
  headers: { 'Content-Type': 'application/json' }
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('sa_access_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (res) => res,
  async (error) => {
    const original = error.config;
    if (error.response?.status === 401 && !original._retry) {
      original._retry = true;
      const refreshToken = localStorage.getItem('sa_refresh_token');
      if (refreshToken) {
        try {
          const { data } = await axios.post(`${API_BASE_URL}/auth/refresh`, { refreshToken });
          localStorage.setItem('sa_access_token', data.data.accessToken);
          localStorage.setItem('sa_refresh_token', data.data.refreshToken);
          original.headers.Authorization = `Bearer ${data.data.accessToken}`;
          return api(original);
        } catch {
          localStorage.removeItem('sa_access_token');
          localStorage.removeItem('sa_refresh_token');
          localStorage.removeItem('sa_user');
          window.location.href = '/login';
        }
      }
    }
    return Promise.reject(error);
  }
);

export interface UserProfile {
  userId: string;
  email: string;
  fullName: string;
  phone?: string;
  roles: string[];
  permissions: string[];
}

export interface Hospital {
  id: string;
  hospitalCode: string;
  name: string;
  hospitalType: string;
  address: string;
  city: string;
  state: string;
  country: string;
  phone: string;
  email: string;
  logoUrl?: string;
  registrationNumber: string;
  openingHours?: string;
  emergencyContact?: string;
  description?: string;
  status: 'ACTIVE' | 'INACTIVE' | 'SUSPENDED';
  createdAt: string;
}

export function extractErrorMessage(err: unknown): string {
  if (axios.isAxiosError(err)) {
    return err.response?.data?.message || err.message;
  }
  return 'An unexpected error occurred';
}
