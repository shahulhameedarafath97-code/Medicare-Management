import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, KeyRound } from 'lucide-react';
import { api, extractErrorMessage } from '../lib/api';
import { LoadingState, Modal, StatusBadge, useToast } from '../components/UiKit';

const platformAdminSchema = z.object({
  fullName: z.string().min(2),
  email: z.string().email(),
  phone: z.string().optional(),
  password: z.string().min(8)
});

const resetSchema = z.object({
  newPassword: z.string().min(8, 'Minimum 8 characters')
});

export function UsersRolesPage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [createOpen, setCreateOpen] = useState(false);
  const [resetUserId, setResetUserId] = useState<string | null>(null);

  const { data: users = [], isLoading } = useQuery({
    queryKey: ['sa-users'],
    queryFn: async () => (await api.get('/super-admin/users')).data.data
  });

  const { data: roles = [] } = useQuery({
    queryKey: ['sa-roles'],
    queryFn: async () => (await api.get('/super-admin/roles')).data.data
  });

  const { data: attempts = [] } = useQuery({
    queryKey: ['sa-login-attempts'],
    queryFn: async () => (await api.get('/super-admin/login-attempts')).data.data
  });

  const adminForm = useForm<z.infer<typeof platformAdminSchema>>({
    resolver: zodResolver(platformAdminSchema)
  });

  const resetForm = useForm<z.infer<typeof resetSchema>>({
    resolver: zodResolver(resetSchema)
  });

  const createAdmin = useMutation({
    mutationFn: async (v: z.infer<typeof platformAdminSchema>) =>
      api.post('/super-admin/users/platform-admins', v),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['sa-users'] });
      showToast('Platform Admin created');
      setCreateOpen(false);
      adminForm.reset();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const updateStatus = useMutation({
    mutationFn: async ({ id, status }: { id: string; status: string }) =>
      api.patch(`/super-admin/users/${id}/status?status=${status}`),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['sa-users'] });
      showToast('Account status updated');
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const resetPassword = useMutation({
    mutationFn: async (v: z.infer<typeof resetSchema>) =>
      api.post(`/super-admin/users/${resetUserId}/reset-password`, v),
    onSuccess: () => {
      showToast('Password reset successfully');
      setResetUserId(null);
      resetForm.reset();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  if (isLoading) return <LoadingState />;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Platform & Hospital Admin Users</h1>
          <p className="text-sm text-slate-500">Manage Super Admins, Hospital Admins, security lockouts, and RBAC roles</p>
        </div>
        <button
          onClick={() => setCreateOpen(true)}
          className="inline-flex items-center gap-2 rounded-xl bg-sky-600 px-4 py-2 text-sm font-semibold text-white hover:bg-sky-700"
        >
          <Plus className="h-4 w-4" />
          Add Platform Admin
        </button>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-slate-100 bg-slate-50/70 text-xs font-semibold uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">User</th>
              <th className="px-4 py-3">Roles</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {users.map((u: { id: string; fullName: string; email: string; roles: string[]; status: string }) => (
              <tr key={u.id}>
                <td className="px-4 py-3">
                  <p className="font-semibold text-slate-900">{u.fullName}</p>
                  <p className="text-xs text-slate-500">{u.email}</p>
                </td>
                <td className="px-4 py-3">
                  <div className="flex flex-wrap gap-1">
                    {u.roles.map((r) => (
                      <span key={r} className="rounded-md bg-sky-50 px-2 py-0.5 text-xs font-medium text-sky-700">{r}</span>
                    ))}
                  </div>
                </td>
                <td className="px-4 py-3"><StatusBadge status={u.status} /></td>
                <td className="px-4 py-3 text-right">
                  <div className="inline-flex gap-1.5">
                    <button
                      onClick={() => setResetUserId(u.id)}
                      className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <KeyRound className="mr-1 inline h-3.5 w-3.5" />
                      Reset Password
                    </button>
                    <button
                      onClick={() => updateStatus.mutate({ id: u.id, status: u.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE' })}
                      className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      {u.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="mb-3 text-base font-semibold text-slate-900">Platform RBAC Roles ({roles.length})</h2>
          <div className="space-y-2">
            {roles.map((r: { id: string; code: string; name: string; scope: string; description?: string }) => (
              <div key={r.id} className="flex items-center justify-between rounded-xl border border-slate-100 px-3 py-2 text-xs">
                <div>
                  <span className="font-semibold text-slate-800">{r.code}</span>
                  <p className="text-slate-500">{r.description}</p>
                </div>
                <span className="rounded-md bg-slate-100 px-2 py-0.5 font-medium text-slate-600">{r.scope}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="mb-3 text-base font-semibold text-slate-900">Recent Login Security Telemetry</h2>
          <div className="max-h-72 space-y-2 overflow-y-auto">
            {attempts.map((a: { id: string; email: string; success: boolean; failureReason?: string; ipAddress?: string }) => (
              <div key={a.id} className="flex items-center justify-between rounded-xl border border-slate-100 px-3 py-2 text-xs">
                <div>
                  <p className="font-semibold text-slate-800">{a.email}</p>
                  <p className="text-slate-500">{a.ipAddress} {a.failureReason ? `· ${a.failureReason}` : ''}</p>
                </div>
                <StatusBadge status={a.success ? 'SUCCESS' : 'DENIED'} />
              </div>
            ))}
          </div>
        </div>
      </div>

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Create Platform Admin">
        <form onSubmit={adminForm.handleSubmit((v) => createAdmin.mutate(v))} className="space-y-3.5">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Full Name</label>
            <input {...adminForm.register('fullName')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Email</label>
            <input type="email" {...adminForm.register('email')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Password</label>
            <input type="password" {...adminForm.register('password')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Create Admin</button>
          </div>
        </form>
      </Modal>

      <Modal open={!!resetUserId} onClose={() => setResetUserId(null)} title="Reset Account Password">
        <form onSubmit={resetForm.handleSubmit((v) => resetPassword.mutate(v))} className="space-y-3.5">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">New Password</label>
            <input type="password" {...resetForm.register('newPassword')} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setResetUserId(null)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button type="submit" className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Update Password</button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
