import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Plus } from 'lucide-react';
import { api, extractErrorMessage } from '../lib/api';
import { LoadingState, Modal, StatusBadge, useToast } from '../components/UiKit';

export function StaffDirectoryPage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [tab, setTab] = useState<'doctors' | 'nurses' | 'staff'>('doctors');
  const [modalOpen, setModalOpen] = useState(false);

  const { data: departments = [] } = useQuery({
    queryKey: ['hosp-depts'],
    queryFn: async () => (await api.get('/hospital/departments')).data.data
  });
  const { data: doctors = [], isLoading: docLoading } = useQuery({
    queryKey: ['hosp-doctors'],
    queryFn: async () => (await api.get('/hospital/doctors')).data.data
  });
  const { data: nurses = [] } = useQuery({
    queryKey: ['hosp-nurses'],
    queryFn: async () => (await api.get('/hospital/nurses')).data.data
  });
  const { data: staff = [] } = useQuery({
    queryKey: ['hosp-staff'],
    queryFn: async () => (await api.get('/hospital/staff')).data.data
  });

  const docForm = useForm({ defaultValues: { experienceYears: 5, dailyTokenLimit: 25, consultationFee: 500, appointmentDurationMinutes: 15, consultationType: 'IN_PERSON', engagementType: 'IN_HOSPITAL' } as Record<string, unknown> });
  const nurseForm = useForm();
  const staffForm = useForm({ defaultValues: { roleCode: 'RECEPTIONIST', restrictPatientRecords: false } as Record<string, unknown> });

  const createDoctor = useMutation({
    mutationFn: async (v: Record<string, unknown>) => api.post('/hospital/doctors', v),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['hosp-doctors'] }); showToast('Doctor added'); setModalOpen(false); docForm.reset(); },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const createNurse = useMutation({
    mutationFn: async (v: Record<string, unknown>) => api.post('/hospital/nurses', v),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['hosp-nurses'] }); showToast('Nurse added'); setModalOpen(false); nurseForm.reset(); },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const createStaff = useMutation({
    mutationFn: async (v: Record<string, unknown>) => api.post('/hospital/staff', v),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['hosp-staff'] }); showToast('Staff account created'); setModalOpen(false); staffForm.reset(); },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const toggleActive = useMutation({
    mutationFn: async ({ kind, id, active }: { kind: string; id: string; active: boolean }) =>
      api.patch(`/hospital/${kind}/${id}/active?active=${active}`),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['hosp-doctors'] });
      qc.invalidateQueries({ queryKey: ['hosp-nurses'] });
      qc.invalidateQueries({ queryKey: ['hosp-staff'] });
    }
  });

  if (docLoading) return <LoadingState />;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Doctors, Nurses & Hospital Staff</h1>
          <p className="text-sm text-slate-500">Manage clinical schedules, daily token limits, credentials, and module permissions</p>
        </div>
        <button onClick={() => setModalOpen(true)} className="inline-flex items-center gap-2 rounded-xl bg-sky-600 px-4 py-2 text-sm font-semibold text-white">
          <Plus className="h-4 w-4" />
          Add {tab === 'doctors' ? 'Doctor' : tab === 'nurses' ? 'Nurse' : 'Staff Member'}
        </button>
      </div>

      <div className="flex gap-2 border-b border-slate-200 pb-2">
        {(['doctors', 'nurses', 'staff'] as const).map((t) => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={`rounded-xl px-4 py-2 text-sm font-semibold capitalize ${
              tab === t ? 'bg-sky-600 text-white' : 'bg-white text-slate-600 hover:bg-slate-100'
            }`}
          >
            {t}
          </button>
        ))}
      </div>

      {tab === 'doctors' && (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {doctors.map((d: { id: string; doctorCode: string; fullName: string; qualification: string; specialization: string; dailyTokenLimit: number; consultationFee: number; workingHours: string; active: boolean }) => (
            <div key={d.id} className="rounded-2xl border border-slate-200 bg-white p-4">
              <div className="flex items-start justify-between">
                <div>
                  <p className="font-bold text-slate-900">Dr. {d.fullName}</p>
                  <p className="text-xs text-slate-500">{d.doctorCode} · {d.qualification} · {d.specialization}</p>
                  <p className="mt-1 text-xs text-slate-600">Hours: {d.workingHours} · Limit: {d.dailyTokenLimit}/day · Fee: ₹{d.consultationFee}</p>
                </div>
                <StatusBadge status={d.active ? 'ACTIVE' : 'INACTIVE'} />
              </div>
              <button onClick={() => toggleActive.mutate({ kind: 'doctors', id: d.id, active: !d.active })} className="mt-3 text-xs font-semibold text-sky-600 hover:underline">
                {d.active ? 'Deactivate Doctor' : 'Activate Doctor'}
              </button>
            </div>
          ))}
        </div>
      )}

      {tab === 'nurses' && (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {nurses.map((n: { id: string; nurseCode: string; fullName: string; dutySchedule?: string; active: boolean }) => (
            <div key={n.id} className="rounded-2xl border border-slate-200 bg-white p-4">
              <div className="flex items-start justify-between">
                <div>
                  <p className="font-bold text-slate-900">{n.fullName}</p>
                  <p className="text-xs text-slate-500">{n.nurseCode} · {n.dutySchedule || 'Standard Shift'}</p>
                </div>
                <StatusBadge status={n.active ? 'ACTIVE' : 'INACTIVE'} />
              </div>
              <button onClick={() => toggleActive.mutate({ kind: 'nurses', id: n.id, active: !n.active })} className="mt-3 text-xs font-semibold text-sky-600 hover:underline">
                {n.active ? 'Deactivate' : 'Activate'}
              </button>
            </div>
          ))}
        </div>
      )}

      {tab === 'staff' && (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-100 bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Staff Member</th>
                <th className="px-4 py-3">Role / Type</th>
                <th className="px-4 py-3">Record Restriction</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {staff.map((s: { id: string; staffCode: string; fullName: string; email: string; roles: string[]; restrictPatientRecords: boolean; active: boolean }) => (
                <tr key={s.id}>
                  <td className="px-4 py-3">
                    <p className="font-semibold text-slate-900">{s.fullName}</p>
                    <p className="text-xs text-slate-500">{s.staffCode} · {s.email}</p>
                  </td>
                  <td className="px-4 py-3 text-xs font-semibold text-sky-700">{s.roles?.join(', ')}</td>
                  <td className="px-4 py-3 text-xs">{s.restrictPatientRecords ? 'Restricted' : 'Standard'}</td>
                  <td className="px-4 py-3"><StatusBadge status={s.active ? 'ACTIVE' : 'INACTIVE'} /></td>
                  <td className="px-4 py-3 text-right">
                    <button onClick={() => toggleActive.mutate({ kind: 'staff', id: s.id, active: !s.active })} className="text-xs font-semibold text-sky-600 hover:underline">
                      {s.active ? 'Deactivate' : 'Activate'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={`Add ${tab === 'doctors' ? 'Doctor' : tab === 'nurses' ? 'Nurse' : 'Staff Account'}`}>
        {tab === 'doctors' && (
          <form onSubmit={docForm.handleSubmit((v) => createDoctor.mutate(v))} className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <input placeholder="Full Name" {...docForm.register('fullName', { required: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="email" placeholder="Email" {...docForm.register('email', { required: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="password" placeholder="Password (min 8)" {...docForm.register('password', { required: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <select {...docForm.register('departmentId')} className="rounded-xl border border-slate-200 px-3 py-2 text-sm">
              <option value="">Select Department</option>
              {departments.map((d: { id: string; name: string }) => <option key={d.id} value={d.id}>{d.name}</option>)}
            </select>
            <input placeholder="Qualification (e.g. MD)" {...docForm.register('qualification', { required: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input placeholder="Specialization" {...docForm.register('specialization', { required: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="number" placeholder="Daily Token Limit" {...docForm.register('dailyTokenLimit', { valueAsNumber: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="number" placeholder="Consultation Fee" {...docForm.register('consultationFee', { valueAsNumber: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <div className="sm:col-span-2 flex justify-end gap-2">
              <button type="button" onClick={() => setModalOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
              <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Save Doctor</button>
            </div>
          </form>
        )}
        {tab === 'nurses' && (
          <form onSubmit={nurseForm.handleSubmit((v) => createNurse.mutate(v))} className="space-y-3">
            <input placeholder="Full Name" {...nurseForm.register('fullName', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="email" placeholder="Email" {...nurseForm.register('email', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="password" placeholder="Password (min 8)" {...nurseForm.register('password', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input placeholder="Duty Schedule (e.g. Morning 08:00-16:00)" {...nurseForm.register('dutySchedule')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setModalOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
              <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Save Nurse</button>
            </div>
          </form>
        )}
        {tab === 'staff' && (
          <form onSubmit={staffForm.handleSubmit((v) => createStaff.mutate(v))} className="space-y-3">
            <input placeholder="Full Name" {...staffForm.register('fullName', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="email" placeholder="Email" {...staffForm.register('email', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="password" placeholder="Password (min 8)" {...staffForm.register('password', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <select {...staffForm.register('roleCode')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm">
              <option value="RECEPTIONIST">Receptionist</option>
              <option value="LAB_ADMIN">Lab Admin</option>
              <option value="LAB_TECHNICIAN">Lab Technician</option>
              <option value="RADIOLOGY_ADMIN">Radiology Admin</option>
              <option value="RADIOLOGY_TECHNICIAN">Radiology Technician</option>
              <option value="PHARMACIST">Pharmacist</option>
              <option value="HOSPITAL_ADMIN">Hospital Manager (Admin)</option>
            </select>
            <label className="flex items-center gap-2 text-xs">
              <input type="checkbox" {...staffForm.register('restrictPatientRecords')} />
              Restrict sensitive medical record access
            </label>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setModalOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
              <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Create Staff</button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
}
