import { useQuery } from '@tanstack/react-query';
import {
  Stethoscope,
  Building2,
  UserCheck,
  Users,
  Calendar,
  Ticket,
  FlaskConical,
  ScanLine
} from 'lucide-react';
import { api } from '../lib/api';
import { LoadingState, StatCard, StatusBadge } from '../components/UiKit';

export function DashboardPage() {
  const { data, isLoading } = useQuery({
    queryKey: ['hosp-dashboard'],
    queryFn: async () => (await api.get('/hospital/dashboard')).data.data
  });

  if (isLoading) return <LoadingState />;
  if (!data) return null;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">{data.hospital.name}</h1>
          <p className="text-sm text-slate-500">
            {data.hospital.hospitalCode} · {data.hospital.address}, {data.hospital.city} · Hours: {data.hospital.openingHours || '24x7'}
          </p>
        </div>
        <StatusBadge status={data.hospital.status} />
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Total Doctors" value={data.totalDoctors} icon={Stethoscope} />
        <StatCard label="Departments" value={data.totalDepartments} icon={Building2} />
        <StatCard label="Total Nurses" value={data.totalNurses} icon={UserCheck} />
        <StatCard label="Hospital Patients" value={data.totalPatients} icon={Users} />
        <StatCard label="Today's Appointments" value={data.todaysAppointments} icon={Calendar} />
        <StatCard label="Today's Tokens" value={data.todaysTokenBookings} icon={Ticket} />
        <StatCard label="Pending Lab Reports" value={data.pendingLabReports} icon={FlaskConical} />
        <StatCard label="Pending Scan Reports" value={data.pendingScanReports} icon={ScanLine} />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="mb-3 text-base font-semibold text-slate-900">Available Doctors ({data.availableDoctors?.length || 0})</h2>
          <div className="space-y-2">
            {data.availableDoctors?.map((doc: { id: string; fullName: string; specialization: string; dailyTokenLimit: number; workingHours: string }) => (
              <div key={doc.id} className="flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
                <div>
                  <p className="font-semibold text-slate-900">Dr. {doc.fullName}</p>
                  <p className="text-slate-500">{doc.specialization} · {doc.workingHours}</p>
                </div>
                <span className="rounded-lg bg-sky-50 px-2.5 py-1 font-semibold text-sky-700">Limit {doc.dailyTokenLimit}/day</span>
              </div>
            ))}
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="mb-3 text-base font-semibold text-slate-900">Hospital Facilities & Daily Activity</h2>
          <div className="mb-4 flex flex-wrap gap-2">
            {data.hospitalFacilities?.map((f: { id: string; name: string; facilityType: string; dailyTokenLimit: number }) => (
              <span key={f.id} className="rounded-xl border border-teal-200 bg-teal-50 px-3 py-1.5 text-xs font-medium text-teal-800">
                {f.name} ({f.facilityType}) · {f.dailyTokenLimit} tokens/day
              </span>
            ))}
          </div>
          <div className="max-h-48 space-y-2 overflow-y-auto">
            {data.dailyActivity?.map((a: { id: string; action: string; details?: string; outcome: string }) => (
              <div key={a.id} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2 text-xs">
                <div>
                  <span className="font-semibold">{a.action}</span> — <span className="text-slate-600">{a.details}</span>
                </div>
                <StatusBadge status={a.outcome} />
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
