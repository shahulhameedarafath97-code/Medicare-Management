import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Search, UserPlus, Eye, Edit2 } from 'lucide-react';
import { api, extractErrorMessage, Hospital } from '../lib/api';
import {
  ConfirmDialog,
  EmptyState,
  LoadingState,
  Modal,
  StatusBadge,
  useToast
} from '../components/UiKit';

const hospitalSchema = z.object({
  name: z.string().min(2, 'Hospital name is required'),
  hospitalType: z.string().min(2, 'Type is required'),
  address: z.string().min(3, 'Address is required'),
  city: z.string().min(2, 'City is required'),
  state: z.string().min(2, 'State is required'),
  country: z.string().min(2, 'Country is required'),
  phone: z.string().min(6, 'Phone is required'),
  email: z.string().email('Valid email required'),
  registrationNumber: z.string().min(2, 'Registration number required'),
  openingHours: z.string().optional(),
  emergencyContact: z.string().optional(),
  description: z.string().optional()
});

const adminSchema = z.object({
  fullName: z.string().min(2, 'Full name required'),
  email: z.string().email('Valid email required'),
  phone: z.string().optional(),
  password: z.string().min(8, 'Minimum 8 characters')
});

type HospitalForm = z.infer<typeof hospitalSchema>;
type AdminForm = z.infer<typeof adminSchema>;

export function HospitalsPage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [formOpen, setFormOpen] = useState(false);
  const [editingHospital, setEditingHospital] = useState<Hospital | null>(null);
  const [adminModalHospital, setAdminModalHospital] = useState<Hospital | null>(null);
  const [profileHospitalId, setProfileHospitalId] = useState<string | null>(null);
  const [confirmStatus, setConfirmStatus] = useState<{ hospital: Hospital; status: string } | null>(null);

  const { data: hospitals = [], isLoading } = useQuery<Hospital[]>({
    queryKey: ['sa-hospitals'],
    queryFn: async () => (await api.get('/super-admin/hospitals')).data.data
  });

  const { data: profileData, isLoading: profileLoading } = useQuery({
    queryKey: ['sa-hospital-profile', profileHospitalId],
    enabled: !!profileHospitalId,
    queryFn: async () => (await api.get(`/super-admin/hospitals/${profileHospitalId}`)).data.data
  });

  const hospForm = useForm<HospitalForm>({ resolver: zodResolver(hospitalSchema) });
  const adminForm = useForm<AdminForm>({ resolver: zodResolver(adminSchema) });

  const saveHospital = useMutation({
    mutationFn: async (values: HospitalForm) => {
      if (editingHospital) {
        return api.put(`/super-admin/hospitals/${editingHospital.id}`, values);
      }
      return api.post('/super-admin/hospitals', values);
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['sa-hospitals'] });
      qc.invalidateQueries({ queryKey: ['super-admin-dashboard'] });
      showToast(editingHospital ? 'Hospital updated' : 'Hospital created');
      setFormOpen(false);
      setEditingHospital(null);
      hospForm.reset();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const assignAdmin = useMutation({
    mutationFn: async (values: AdminForm) =>
      api.post(`/super-admin/hospitals/${adminModalHospital?.id}/admins`, values),
    onSuccess: () => {
      showToast('Hospital Admin assigned');
      setAdminModalHospital(null);
      adminForm.reset();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const changeStatus = useMutation({
    mutationFn: async ({ id, status }: { id: string; status: string }) =>
      api.patch(`/super-admin/hospitals/${id}/status?status=${status}`),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['sa-hospitals'] });
      qc.invalidateQueries({ queryKey: ['super-admin-dashboard'] });
      showToast('Hospital status updated');
      setConfirmStatus(null);
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const openCreate = () => {
    setEditingHospital(null);
    hospForm.reset({ country: 'India', hospitalType: 'Multispecialty' });
    setFormOpen(true);
  };

  const openEdit = (h: Hospital) => {
    setEditingHospital(h);
    hospForm.reset(h);
    setFormOpen(true);
  };

  const filtered = hospitals.filter((h) => {
    const matchesSearch =
      h.name.toLowerCase().includes(search.toLowerCase()) ||
      h.city.toLowerCase().includes(search.toLowerCase()) ||
      h.hospitalCode.toLowerCase().includes(search.toLowerCase());
    const matchesStatus = statusFilter === 'ALL' || h.status === statusFilter;
    return matchesSearch && matchesStatus;
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Hospital Management</h1>
          <p className="text-sm text-slate-500">Onboard hospitals, assign Hospital Admins, and manage tenant lifecycle</p>
        </div>
        <button
          onClick={openCreate}
          className="inline-flex items-center gap-2 rounded-xl bg-sky-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-sky-700"
        >
          <Plus className="h-4 w-4" />
          Register Hospital
        </button>
      </div>

      <div className="flex flex-col gap-3 rounded-2xl border border-slate-200 bg-white p-4 sm:flex-row">
        <div className="relative flex-1">
          <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by hospital name, code, or city..."
            className="w-full rounded-xl border border-slate-200 py-2 pl-9 pr-3 text-sm outline-none focus:border-sky-500"
          />
        </div>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="rounded-xl border border-slate-200 px-3 py-2 text-sm outline-none"
        >
          <option value="ALL">All Statuses</option>
          <option value="ACTIVE">Active</option>
          <option value="INACTIVE">Inactive</option>
          <option value="SUSPENDED">Suspended</option>
        </select>
      </div>

      {isLoading ? (
        <LoadingState />
      ) : filtered.length === 0 ? (
        <EmptyState title="No hospitals found" description="Try adjusting your search or register a new hospital." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-100 bg-slate-50/70 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Hospital</th>
                <th className="px-4 py-3">Location</th>
                <th className="px-4 py-3">Reg. No</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {filtered.map((h) => (
                <tr key={h.id} className="hover:bg-slate-50/60">
                  <td className="px-4 py-3.5">
                    <p className="font-semibold text-slate-900">{h.name}</p>
                    <p className="text-xs text-slate-500">{h.hospitalCode} · {h.hospitalType}</p>
                  </td>
                  <td className="px-4 py-3.5 text-slate-600">{h.city}, {h.state}</td>
                  <td className="px-4 py-3.5 text-xs font-mono text-slate-600">{h.registrationNumber}</td>
                  <td className="px-4 py-3.5"><StatusBadge status={h.status} /></td>
                  <td className="px-4 py-3.5 text-right">
                    <div className="inline-flex flex-wrap justify-end gap-1.5">
                      <button onClick={() => setProfileHospitalId(h.id)} className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100" title="View Profile">
                        <Eye className="h-3.5 w-3.5" />
                      </button>
                      <button onClick={() => openEdit(h)} className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100" title="Edit">
                        <Edit2 className="h-3.5 w-3.5" />
                      </button>
                      <button onClick={() => setAdminModalHospital(h)} className="rounded-lg border border-sky-200 bg-sky-50 px-2.5 py-1 text-xs font-semibold text-sky-700 hover:bg-sky-100">
                        <UserPlus className="mr-1 inline h-3.5 w-3.5" />
                        Assign Admin
                      </button>
                      {h.status !== 'ACTIVE' && (
                        <button onClick={() => setConfirmStatus({ hospital: h, status: 'ACTIVE' })} className="rounded-lg bg-teal-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-teal-700">
                          Activate
                        </button>
                      )}
                      {h.status === 'ACTIVE' && (
                        <button onClick={() => setConfirmStatus({ hospital: h, status: 'SUSPENDED' })} className="rounded-lg bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100">
                          Suspend
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {/* Create/Edit Hospital Modal */}
      <Modal open={formOpen} onClose={() => setFormOpen(false)} title={editingHospital ? 'Edit Hospital' : 'Register New Hospital'}>
        <form onSubmit={hospForm.handleSubmit((v) => saveHospital.mutate(v))} className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
          <div className="sm:col-span-2">
            <label className="mb-1 block text-xs font-semibold text-slate-700">Hospital Name</label>
            <input {...hospForm.register('name')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            {hospForm.formState.errors.name && <p className="text-xs text-rose-600">{hospForm.formState.errors.name.message}</p>}
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Hospital Type</label>
            <input {...hospForm.register('hospitalType')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Registration Number</label>
            <input {...hospForm.register('registrationNumber')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="sm:col-span-2">
            <label className="mb-1 block text-xs font-semibold text-slate-700">Address</label>
            <input {...hospForm.register('address')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">City</label>
            <input {...hospForm.register('city')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">State</label>
            <input {...hospForm.register('state')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Country</label>
            <input {...hospForm.register('country')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Phone</label>
            <input {...hospForm.register('phone')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Email</label>
            <input {...hospForm.register('email')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Opening Hours</label>
            <input {...hospForm.register('openingHours')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="sm:col-span-2 flex justify-end gap-2 pt-3">
            <button type="button" onClick={() => setFormOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white hover:bg-sky-700">Save Hospital</button>
          </div>
        </form>
      </Modal>

      {/* Assign Hospital Admin Modal */}
      <Modal open={!!adminModalHospital} onClose={() => setAdminModalHospital(null)} title={`Assign Admin — ${adminModalHospital?.name}`}>
        <form onSubmit={adminForm.handleSubmit((v) => assignAdmin.mutate(v))} className="space-y-3.5">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Full Name</label>
            <input {...adminForm.register('fullName')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Email</label>
            <input type="email" {...adminForm.register('email')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Phone</label>
            <input {...adminForm.register('phone')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Initial Password</label>
            <input type="password" {...adminForm.register('password')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setAdminModalHospital(null)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Assign Hospital Admin</button>
          </div>
        </form>
      </Modal>

      {/* Hospital Profile & Activity Modal */}
      <Modal open={!!profileHospitalId} onClose={() => setProfileHospitalId(null)} title="Hospital Profile & Activity">
        {profileLoading ? (
          <LoadingState />
        ) : profileData ? (
          <div className="space-y-4 text-sm">
            <div className="rounded-xl bg-slate-50 p-4">
              <p className="text-lg font-bold text-slate-900">{profileData.hospital.name}</p>
              <p className="text-xs text-slate-500">{profileData.hospital.hospitalCode} · {profileData.hospital.address}, {profileData.hospital.city}</p>
              <p className="mt-2 text-xs text-slate-600">Doctors: {profileData.doctorCount} | Total Staff Users: {profileData.staffCount}</p>
            </div>
            <div>
              <h4 className="mb-2 text-xs font-semibold uppercase text-slate-500">Assigned Hospital Admins</h4>
              {profileData.admins?.map((a: { id: string; fullName: string; email: string; status: string }) => (
                <div key={a.id} className="flex items-center justify-between rounded-lg border border-slate-100 p-2.5 text-xs">
                  <span>{a.fullName} ({a.email})</span>
                  <StatusBadge status={a.status} />
                </div>
              ))}
            </div>
            <div>
              <h4 className="mb-2 text-xs font-semibold uppercase text-slate-500">Recent Activity</h4>
              <div className="max-h-48 space-y-1.5 overflow-y-auto">
                {profileData.activity?.map((act: { id: string; action: string; details?: string }) => (
                  <div key={act.id} className="rounded-lg bg-slate-50 px-3 py-2 text-xs">
                    <span className="font-semibold">{act.action}</span> — {act.details}
                  </div>
                ))}
              </div>
            </div>
          </div>
        ) : null}
      </Modal>

      <ConfirmDialog
        open={!!confirmStatus}
        title="Confirm Hospital Status Change"
        message={`Set ${confirmStatus?.hospital.name} status to ${confirmStatus?.status}?`}
        onCancel={() => setConfirmStatus(null)}
        onConfirm={() => confirmStatus && changeStatus.mutate({ id: confirmStatus.hospital.id, status: confirmStatus.status })}
      />
    </div>
  );
}
