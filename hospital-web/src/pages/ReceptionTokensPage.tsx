import { useEffect, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Search, Ticket, UserPlus, Radio } from 'lucide-react';
import { API_BASE_URL, api, extractErrorMessage } from '../lib/api';
import { LoadingState, Modal, StatusBadge, useToast } from '../components/UiKit';

export function ReceptionTokensPage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [patientQuery, setPatientQuery] = useState('');
  const [regOpen, setRegOpen] = useState(false);
  const [selectedDoctorId, setSelectedDoctorId] = useState('');
  const [selectedPatientId, setSelectedPatientId] = useState('');
  const today = new Date().toISOString().slice(0, 10);

  const { data: patients = [] } = useQuery({
    queryKey: ['hosp-patients', patientQuery],
    queryFn: async () => (await api.get(`/hospital/patients?query=${encodeURIComponent(patientQuery)}`)).data.data
  });

  const { data: doctors = [] } = useQuery({
    queryKey: ['hosp-doctors'],
    queryFn: async () => (await api.get('/hospital/doctors')).data.data
  });

  const { data: queue = [], isLoading } = useQuery({
    queryKey: ['hosp-tokens', today],
    queryFn: async () => (await api.get(`/hospital/tokens?date=${today}`)).data.data
  });

  const { data: availability, refetch: refetchAvail } = useQuery({
    queryKey: ['token-avail', selectedDoctorId, today],
    enabled: !!selectedDoctorId,
    queryFn: async () => {
      const doc = doctors.find((d: { id: string; hospitalId: string }) => d.id === selectedDoctorId);
      if (!doc) return null;
      return (await api.get(`/public/tokens/availability?hospitalId=${doc.hospitalId}&targetType=DOCTOR_CONSULTATION&targetId=${doc.id}&date=${today}`)).data.data;
    }
  });

  // Real-time SSE subscription for immediate Reception Dashboard updates
  useEffect(() => {
    const token = localStorage.getItem('hosp_access_token');
    if (!token) return;
    const es = new EventSource(`${API_BASE_URL}/tokens/stream?token=${encodeURIComponent(token)}`);
    es.addEventListener('token_update', () => {
      qc.invalidateQueries({ queryKey: ['hosp-tokens'] });
      refetchAvail();
    });
    return () => es.close();
  }, [qc, refetchAvail]);

  const regForm = useForm();

  const registerPatient = useMutation({
    mutationFn: async (v: Record<string, unknown>) => api.post('/hospital/patients/register', v),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['hosp-patients'] });
      showToast('Patient registered / linked with Global Patient ID');
      setRegOpen(false);
      regForm.reset();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const bookToken = useMutation({
    mutationFn: async () =>
      api.post('/tokens/book', {
        patientId: selectedPatientId,
        targetType: 'DOCTOR_CONSULTATION',
        targetId: selectedDoctorId,
        appointmentDate: today,
        bookingChannel: 'RECEPTION_WALK_IN'
      }),
    onSuccess: (res) => {
      qc.invalidateQueries({ queryKey: ['hosp-tokens'] });
      refetchAvail();
      showToast(`Token #${res.data.data.token.tokenNumber} issued via Shared Booking Engine`);
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const updateStatus = useMutation({
    mutationFn: async ({ tokenId, status }: { tokenId: string; status: string }) =>
      api.patch(`/tokens/${tokenId}/status?status=${status}`),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['hosp-tokens'] });
      refetchAvail();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  if (isLoading) return <LoadingState />;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Reception, Patient Registration & Live Token Queue</h1>
          <p className="flex items-center gap-1.5 text-sm text-teal-600">
            <Radio className="h-3.5 w-3.5 animate-pulse" /> Connected to Shared Atomic Token Engine & SSE Live Stream
          </p>
        </div>
        <button onClick={() => setRegOpen(true)} className="inline-flex items-center gap-2 rounded-xl bg-sky-600 px-4 py-2 text-sm font-semibold text-white">
          <UserPlus className="h-4 w-4" /> Register / Link Global Patient
        </button>
      </div>

      {/* Shared Token Booking Widget */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Issue Walk-In / Reception Token</h2>
        <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
          <select value={selectedPatientId} onChange={(e) => setSelectedPatientId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="">Select Registered Patient...</option>
            {patients.map((item: { patient: { id: string; fullName: string; globalPatientId: string } }) => (
              <option key={item.patient.id} value={item.patient.id}>
                {item.patient.fullName} ({item.patient.globalPatientId})
              </option>
            ))}
          </select>
          <select value={selectedDoctorId} onChange={(e) => setSelectedDoctorId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="">Select Doctor...</option>
            {doctors.map((d: { id: string; fullName: string; specialization: string }) => (
              <option key={d.id} value={d.id}>Dr. {d.fullName} ({d.specialization})</option>
            ))}
          </select>
          <button
            disabled={!selectedDoctorId || !selectedPatientId || bookToken.isPending}
            onClick={() => bookToken.mutate()}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-50"
          >
            <Ticket className="h-4 w-4" /> Generate Token
          </button>
        </div>

        {availability && (
          <div className="mt-3 flex flex-wrap gap-3 rounded-xl bg-sky-50 px-4 py-2.5 text-xs font-semibold text-sky-800">
            <span>Daily Limit: {availability.dailyLimit}</span>
            <span>Booked: {availability.bookedCount}</span>
            <span>Remaining: {availability.remainingCount}</span>
            <span>Next Token: #{availability.nextTokenNumber}</span>
          </div>
        )}
      </div>

      {/* Live Queue Board */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <h2 className="text-base font-semibold text-slate-900">Today's Live Queue ({queue.length})</h2>
          <div className="relative w-full sm:w-64">
            <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input value={patientQuery} onChange={(e) => setPatientQuery(e.target.value)} placeholder="Search patient / PAT-ID..." className="w-full rounded-xl border border-slate-200 py-1.5 pl-9 pr-3 text-xs" />
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-100 bg-slate-50 text-xs uppercase text-slate-500">
              <tr>
                <th className="px-3 py-2.5">Token #</th>
                <th className="px-3 py-2.5">Patient</th>
                <th className="px-3 py-2.5">Service / Doctor</th>
                <th className="px-3 py-2.5">Channel</th>
                <th className="px-3 py-2.5">Queue Pos</th>
                <th className="px-3 py-2.5">Status</th>
                <th className="px-3 py-2.5 text-right">Queue Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {queue.map((item: { token: { id: string; tokenNumber: number; bookingType: string; queuePosition: number; status: string }; patientName: string; globalPatientId: string; targetName: string }) => (
                <tr key={item.token.id}>
                  <td className="px-3 py-3 font-bold text-sky-700">#{item.token.tokenNumber}</td>
                  <td className="px-3 py-3">
                    <p className="font-semibold text-slate-900">{item.patientName}</p>
                    <p className="text-xs text-slate-500">{item.globalPatientId}</p>
                  </td>
                  <td className="px-3 py-3 text-xs">{item.targetName}</td>
                  <td className="px-3 py-3 text-xs text-slate-500">{item.token.bookingType}</td>
                  <td className="px-3 py-3 text-xs font-semibold">{item.token.queuePosition > 0 ? `#${item.token.queuePosition}` : '-'}</td>
                  <td className="px-3 py-3"><StatusBadge status={item.token.status} /></td>
                  <td className="px-3 py-3 text-right">
                    <div className="inline-flex gap-1">
                      <button onClick={() => updateStatus.mutate({ tokenId: item.token.id, status: 'CHECKED_IN' })} className="rounded bg-sky-50 px-2 py-1 text-[11px] font-semibold text-sky-700">Check In</button>
                      <button onClick={() => updateStatus.mutate({ tokenId: item.token.id, status: 'IN_PROGRESS' })} className="rounded bg-amber-50 px-2 py-1 text-[11px] font-semibold text-amber-700">Call In</button>
                      <button onClick={() => updateStatus.mutate({ tokenId: item.token.id, status: 'COMPLETED' })} className="rounded bg-teal-50 px-2 py-1 text-[11px] font-semibold text-teal-700">Complete</button>
                      <button onClick={() => updateStatus.mutate({ tokenId: item.token.id, status: 'CANCELLED' })} className="rounded bg-rose-50 px-2 py-1 text-[11px] font-semibold text-rose-700">Cancel</button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <Modal open={regOpen} onClose={() => setRegOpen(false)} title="Register New Patient or Link Existing Global Patient ID">
        <form onSubmit={regForm.handleSubmit((v) => registerPatient.mutate(v))} className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div className="sm:col-span-2 rounded-xl bg-sky-50 p-3 text-xs text-sky-800">
            Enter an existing <strong>Global Patient ID</strong> (e.g. PAT-900001) to link across hospitals without creating duplicates, OR fill details for a new global patient.
          </div>
          <input placeholder="Existing Global Patient ID (Optional)" {...regForm.register('existingGlobalPatientId')} className="sm:col-span-2 rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input placeholder="Full Name" {...regForm.register('fullName')} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input type="email" placeholder="Email" {...regForm.register('email')} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input placeholder="Mobile Number" {...regForm.register('mobileNumber')} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input type="date" {...regForm.register('dateOfBirth')} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <select {...regForm.register('gender')} className="rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="MALE">Male</option>
            <option value="FEMALE">Female</option>
            <option value="OTHER">Other</option>
          </select>
          <input placeholder="Blood Group" {...regForm.register('bloodGroup')} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <div className="sm:col-span-2 flex justify-end gap-2">
            <button type="button" onClick={() => setRegOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Register / Link</button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
