import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Plus } from 'lucide-react';
import { api, extractErrorMessage } from '../lib/api';
import { LoadingState, Modal, StatusBadge, useToast } from '../components/UiKit';

export function ConfigurationPage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [deptOpen, setDeptOpen] = useState(false);
  const [facOpen, setFacOpen] = useState(false);

  const { data: profile, isLoading } = useQuery({
    queryKey: ['hosp-profile'],
    queryFn: async () => (await api.get('/hospital/profile')).data.data
  });

  const { data: departments = [] } = useQuery({
    queryKey: ['hosp-depts'],
    queryFn: async () => (await api.get('/hospital/departments')).data.data
  });

  const { data: facilities = [] } = useQuery({
    queryKey: ['hosp-facilities'],
    queryFn: async () => (await api.get('/hospital/facilities')).data.data
  });

  const profileForm = useForm();
  const deptForm = useForm();
  const facForm = useForm({
    defaultValues: {
      code: '',
      name: '',
      facilityType: 'LABORATORY',
      dailyTokenLimit: 40,
      walkInAllowed: true,
      onlineBookingAllowed: true,
      fee: 0
    }
  });

  const updateProfile = useMutation({
    mutationFn: async (v: Record<string, unknown>) => api.put('/hospital/profile', v),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['hosp-profile'] });
      qc.invalidateQueries({ queryKey: ['hosp-dashboard'] });
      showToast('Hospital profile saved');
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const createDept = useMutation({
    mutationFn: async (v: Record<string, unknown>) => api.post('/hospital/departments', v),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['hosp-depts'] });
      showToast('Department created');
      setDeptOpen(false);
      deptForm.reset();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const toggleDept = useMutation({
    mutationFn: async ({ id, active }: { id: string; active: boolean }) =>
      api.patch(`/hospital/departments/${id}/active?active=${active}`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['hosp-depts'] })
  });

  const createFac = useMutation({
    mutationFn: async (v: Record<string, unknown>) => api.post('/hospital/facilities', v),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['hosp-facilities'] });
      showToast('Facility created');
      setFacOpen(false);
      facForm.reset();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const toggleFac = useMutation({
    mutationFn: async ({ id, active }: { id: string; active: boolean }) =>
      api.patch(`/hospital/facilities/${id}/active?active=${active}`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['hosp-facilities'] })
  });

  if (isLoading || !profile) return <LoadingState />;

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold text-slate-900">Hospital Profile, Departments & Facilities</h1>

      {/* Hospital Profile */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-4 text-base font-semibold text-slate-900">Hospital Profile Settings</h2>
        <form
          onSubmit={profileForm.handleSubmit((v) =>
            updateProfile.mutate({
              name: v.name || profile.name,
              address: v.address || profile.address,
              phone: v.phone || profile.phone,
              email: v.email || profile.email,
              openingHours: v.openingHours ?? profile.openingHours,
              emergencyContact: v.emergencyContact ?? profile.emergencyContact,
              description: v.description ?? profile.description
            })
          )}
          className="grid grid-cols-1 gap-3.5 sm:grid-cols-2"
        >
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Hospital Name</label>
            <input defaultValue={profile.name} {...profileForm.register('name')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Email</label>
            <input defaultValue={profile.email} {...profileForm.register('email')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Phone</label>
            <input defaultValue={profile.phone} {...profileForm.register('phone')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Emergency Contact</label>
            <input defaultValue={profile.emergencyContact || ''} {...profileForm.register('emergencyContact')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Opening Hours</label>
            <input defaultValue={profile.openingHours || ''} {...profileForm.register('openingHours')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Address</label>
            <input defaultValue={profile.address} {...profileForm.register('address')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="sm:col-span-2 flex justify-end">
            <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white hover:bg-sky-700">Save Profile</button>
          </div>
        </form>
      </div>

      {/* Departments */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-base font-semibold text-slate-900">Configurable Departments ({departments.length})</h2>
          <button onClick={() => setDeptOpen(true)} className="inline-flex items-center gap-1.5 rounded-xl bg-sky-600 px-3.5 py-2 text-xs font-semibold text-white">
            <Plus className="h-3.5 w-3.5" /> Add Department
          </button>
        </div>
        <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
          {departments.map((d: { id: string; code: string; name: string; scheduleSummary?: string; active: boolean }) => (
            <div key={d.id} className="rounded-xl border border-slate-200 p-4">
              <div className="flex items-center justify-between">
                <p className="font-semibold text-slate-900">{d.name}</p>
                <StatusBadge status={d.active ? 'ACTIVE' : 'INACTIVE'} />
              </div>
              <p className="mt-1 text-xs text-slate-500">{d.code} · {d.scheduleSummary || 'Standard Hours'}</p>
              <button
                onClick={() => toggleDept.mutate({ id: d.id, active: !d.active })}
                className="mt-3 text-xs font-semibold text-sky-600 hover:underline"
              >
                {d.active ? 'Deactivate' : 'Activate'}
              </button>
            </div>
          ))}
        </div>
      </div>

      {/* Facilities */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-base font-semibold text-slate-900">Dynamic Hospital Facilities & Booking Rules ({facilities.length})</h2>
          <button onClick={() => setFacOpen(true)} className="inline-flex items-center gap-1.5 rounded-xl bg-teal-600 px-3.5 py-2 text-xs font-semibold text-white">
            <Plus className="h-3.5 w-3.5" /> Add Facility
          </button>
        </div>
        <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
          {facilities.map((f: { id: string; name: string; facilityType: string; dailyTokenLimit: number; fee: number; walkInAllowed: boolean; onlineBookingAllowed: boolean; active: boolean }) => (
            <div key={f.id} className="rounded-xl border border-slate-200 p-4">
              <div className="flex items-center justify-between">
                <p className="font-semibold text-slate-900">{f.name}</p>
                <StatusBadge status={f.active ? 'ACTIVE' : 'INACTIVE'} />
              </div>
              <p className="mt-1 text-xs text-slate-500">{f.facilityType} · Token Limit: {f.dailyTokenLimit}/day · Fee: ₹{f.fee}</p>
              <p className="mt-1 text-[11px] text-slate-400">Walk-in: {f.walkInAllowed ? 'Yes' : 'No'} | Online: {f.onlineBookingAllowed ? 'Yes' : 'No'}</p>
              <button
                onClick={() => toggleFac.mutate({ id: f.id, active: !f.active })}
                className="mt-3 text-xs font-semibold text-sky-600 hover:underline"
              >
                {f.active ? 'Deactivate' : 'Activate'}
              </button>
            </div>
          ))}
        </div>
      </div>

      <Modal open={deptOpen} onClose={() => setDeptOpen(false)} title="Create Department">
        <form onSubmit={deptForm.handleSubmit((v) => createDept.mutate(v))} className="space-y-3">
          <input placeholder="Code (e.g. ORTH)" {...deptForm.register('code', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input placeholder="Department Name (e.g. Orthopedics)" {...deptForm.register('name', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input placeholder="Description" {...deptForm.register('description')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input placeholder="Schedule (e.g. Mon-Sat 09:00-17:00)" {...deptForm.register('scheduleSummary')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setDeptOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Create</button>
          </div>
        </form>
      </Modal>

      <Modal open={facOpen} onClose={() => setFacOpen(false)} title="Create Hospital Facility">
        <form onSubmit={facForm.handleSubmit((v) => createFac.mutate(v))} className="space-y-3">
          <input placeholder="Facility Code (e.g. FAC-MRI)" {...facForm.register('code', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input placeholder="Facility Name (e.g. MRI Scan Centre)" {...facForm.register('name', { required: true })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <select {...facForm.register('facilityType')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="OP_CONSULTATION">OP Consultation</option>
            <option value="LABORATORY">Laboratory</option>
            <option value="SCAN_CENTRE">Scan Centre</option>
            <option value="PHARMACY">Pharmacy</option>
            <option value="PHYSIOTHERAPY">Physiotherapy</option>
          </select>
          <div className="grid grid-cols-2 gap-3">
            <input type="number" placeholder="Daily Token Limit" {...facForm.register('dailyTokenLimit', { valueAsNumber: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="number" placeholder="Fee" {...facForm.register('fee', { valueAsNumber: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="flex gap-4 text-xs">
            <label className="flex items-center gap-1.5"><input type="checkbox" {...facForm.register('walkInAllowed')} /> Allow Walk-In</label>
            <label className="flex items-center gap-1.5"><input type="checkbox" {...facForm.register('onlineBookingAllowed')} /> Allow Online Booking</label>
          </div>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setFacOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button type="submit" className="rounded-xl bg-teal-600 px-5 py-2 text-sm font-semibold text-white">Create Facility</button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
