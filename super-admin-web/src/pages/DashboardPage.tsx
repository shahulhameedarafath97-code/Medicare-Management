import { useQuery } from '@tanstack/react-query';
import {
  Building2,
  CheckCircle2,
  XCircle,
  Users,
  Stethoscope,
  UserCog,
  CalendarCheck,
  Ticket,
  FlaskConical,
  ScanLine,
  Bot
} from 'lucide-react';
import { api } from '../lib/api';
import { LoadingState, StatCard, StatusBadge } from '../components/UiKit';

export function DashboardPage() {
  const { data, isLoading, isError } = useQuery({
    queryKey: ['super-admin-dashboard'],
    queryFn: async () => (await api.get('/super-admin/dashboard')).data.data
  });

  if (isLoading) return <LoadingState text="Loading live platform telemetry..." />;
  if (isError || !data) {
    return <div className="rounded-xl bg-rose-50 p-4 text-sm text-rose-700">Failed to load dashboard metrics.</div>;
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Platform Overview</h1>
        <p className="text-sm text-slate-500">Live cross-hospital metrics from central PostgreSQL database</p>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Registered Hospitals" value={data.totalHospitals} icon={Building2} accent="sky" />
        <StatCard label="Active Hospitals" value={data.activeHospitals} icon={CheckCircle2} accent="teal" />
        <StatCard label="Inactive / Suspended" value={data.inactiveHospitals + data.suspendedHospitals} icon={XCircle} accent="amber" />
        <StatCard label="Global Patients" value={data.totalPatients} icon={Users} accent="indigo" />
        <StatCard label="Total Doctors" value={data.totalDoctors} icon={Stethoscope} accent="sky" />
        <StatCard label="Hospital Staff" value={data.totalHospitalStaff} icon={UserCog} accent="teal" />
        <StatCard label="Total Appointments" value={data.totalAppointments} icon={CalendarCheck} accent="indigo" />
        <StatCard label="Total Token Bookings" value={data.totalTokenBookings} icon={Ticket} accent="sky" />
        <StatCard label="Total Lab Orders" value={data.totalLabOrders} icon={FlaskConical} accent="teal" />
        <StatCard label="Total Scan Orders" value={data.totalScanOrders} icon={ScanLine} accent="indigo" />
        <StatCard label="AI Usage Calls" value={data.aiUsageCount} icon={Bot} accent="amber" />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="mb-4 text-base font-semibold text-slate-900">Hospital Registration Analytics by City</h2>
          {data.hospitalRegistrationAnalytics?.length === 0 ? (
            <p className="text-sm text-slate-500">No hospitals registered yet.</p>
          ) : (
            <div className="space-y-3">
              {data.hospitalRegistrationAnalytics.map((item: { city: string; count: number }) => {
                const pct = Math.min(100, Math.round((item.count / Math.max(1, data.totalHospitals)) * 100));
                return (
                  <div key={item.city}>
                    <div className="mb-1 flex justify-between text-xs font-medium text-slate-700">
                      <span>{item.city}</span>
                      <span>{item.count} hospital(s)</span>
                    </div>
                    <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-100">
                      <div className="h-full rounded-full bg-gradient-to-r from-sky-500 to-teal-500" style={{ width: `${pct}%` }} />
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="mb-4 text-base font-semibold text-slate-900">Recent Platform Activity</h2>
          <div className="max-h-72 space-y-2.5 overflow-y-auto">
            {data.recentActivity?.length === 0 ? (
              <p className="text-sm text-slate-500">No audit events recorded yet.</p>
            ) : (
              data.recentActivity.map((log: { id: string; action: string; actorEmail?: string; outcome: string; details?: string; createdAt: string }) => (
                <div key={log.id} className="flex items-start justify-between rounded-xl border border-slate-100 p-3 text-xs">
                  <div>
                    <p className="font-semibold text-slate-800">{log.action}</p>
                    <p className="text-slate-500">{log.details || log.actorEmail}</p>
                  </div>
                  <StatusBadge status={log.outcome} />
                </div>
              ))
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
