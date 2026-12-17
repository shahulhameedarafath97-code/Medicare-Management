import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard,
  Building,
  Users,
  Ticket,
  Stethoscope,
  FlaskConical,
  ScanLine,
  Pill,
  Bot,
  LogOut,
  HeartPulse,
  Menu,
  X
} from 'lucide-react';
import { api } from '../lib/api';

const allNav = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true, roles: ['HOSPITAL_ADMIN', 'DOCTOR', 'NURSE', 'RECEPTIONIST', 'LAB_ADMIN', 'LAB_TECHNICIAN', 'RADIOLOGY_ADMIN', 'RADIOLOGY_TECHNICIAN', 'PHARMACIST'] },
  { to: '/config', label: 'Hospital & Facilities', icon: Building, roles: ['HOSPITAL_ADMIN'] },
  { to: '/staff', label: 'Doctors, Nurses & Staff', icon: Users, roles: ['HOSPITAL_ADMIN'] },
  { to: '/reception', label: 'Patients & Token Queue', icon: Ticket, roles: ['HOSPITAL_ADMIN', 'RECEPTIONIST', 'NURSE', 'DOCTOR'] },
  { to: '/doctor', label: 'Clinical & Prescriptions', icon: Stethoscope, roles: ['HOSPITAL_ADMIN', 'DOCTOR', 'NURSE'] },
  { to: '/lab', label: 'Laboratory Module', icon: FlaskConical, roles: ['HOSPITAL_ADMIN', 'LAB_ADMIN', 'LAB_TECHNICIAN', 'DOCTOR'] },
  { to: '/scan', label: 'Scan Centre', icon: ScanLine, roles: ['HOSPITAL_ADMIN', 'RADIOLOGY_ADMIN', 'RADIOLOGY_TECHNICIAN', 'DOCTOR'] },
  { to: '/pharmacy', label: 'Pharmacy Queue', icon: Pill, roles: ['HOSPITAL_ADMIN', 'PHARMACIST'] },
  { to: '/ai', label: 'Hospital AI Assistant', icon: Bot, roles: ['HOSPITAL_ADMIN'] }
];

export function Layout() {
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);
  const rawUser = localStorage.getItem('hosp_user');
  const user = rawUser ? JSON.parse(rawUser) : null;
  const roles: string[] = user?.roles || [];

  const visibleNav = allNav.filter((item) => item.roles.some((r) => roles.includes(r)));

  const logout = async () => {
    try {
      await api.post('/auth/logout', { refreshToken: localStorage.getItem('hosp_refresh_token') });
    } catch {
      // ignore
    }
    localStorage.removeItem('hosp_access_token');
    localStorage.removeItem('hosp_refresh_token');
    localStorage.removeItem('hosp_user');
    navigate('/login');
  };

  return (
    <div className="flex min-h-screen bg-slate-50">
      <aside
        className={`fixed inset-y-0 left-0 z-30 w-64 transform border-r border-slate-200 bg-white transition-transform lg:static lg:translate-x-0 ${
          mobileOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex h-16 items-center justify-between border-b border-slate-100 px-5">
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-sky-600 to-teal-600 text-white">
              <HeartPulse className="h-5 w-5" />
            </div>
            <div>
              <p className="text-sm font-bold text-slate-900">MedNexus</p>
              <p className="text-[11px] font-medium text-sky-600">Hospital Portal</p>
            </div>
          </div>
          <button className="lg:hidden" onClick={() => setMobileOpen(false)}>
            <X className="h-5 w-5 text-slate-500" />
          </button>
        </div>

        <nav className="space-y-1 p-3">
          {visibleNav.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              onClick={() => setMobileOpen(false)}
              className={({ isActive }) =>
                `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition-colors ${
                  isActive ? 'bg-sky-50 text-sky-700' : 'text-slate-600 hover:bg-slate-50 hover:text-slate-900'
                }`
              }
            >
              <item.icon className="h-4 w-4" />
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className="absolute bottom-0 left-0 right-0 border-t border-slate-100 p-4">
          <div className="mb-3 rounded-xl bg-slate-50 p-3">
            <p className="truncate text-xs font-semibold text-slate-800">{user?.fullName}</p>
            <p className="truncate text-[11px] text-sky-600 font-medium">{roles.join(', ')}</p>
          </div>
          <button
            onClick={logout}
            className="flex w-full items-center justify-center gap-2 rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
          >
            <LogOut className="h-3.5 w-3.5" />
            Sign Out
          </button>
        </div>
      </aside>

      <div className="flex flex-1 flex-col">
        <header className="flex h-16 items-center justify-between border-b border-slate-200 bg-white px-6">
          <div className="flex items-center gap-3">
            <button onClick={() => setMobileOpen(true)} className="rounded-lg p-1.5 text-slate-600 hover:bg-slate-100 lg:hidden">
              <Menu className="h-5 w-5" />
            </button>
            <span className="text-xs font-medium text-slate-500">Tenant-Isolated Clinical & Operations Workspace</span>
          </div>
          <span className="rounded-full bg-sky-50 px-3 py-1 text-xs font-semibold text-sky-700">
            Hospital Tenant Active
          </span>
        </header>

        <main className="flex-1 p-6">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
