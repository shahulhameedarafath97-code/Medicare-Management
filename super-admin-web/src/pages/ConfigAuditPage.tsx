import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api, extractErrorMessage } from '../lib/api';
import { LoadingState, StatusBadge, useToast } from '../components/UiKit';

export function ConfigAuditPage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [editingValues, setEditingValues] = useState<Record<string, string>>({});

  const { data: settings = [], isLoading } = useQuery({
    queryKey: ['sa-settings'],
    queryFn: async () => (await api.get('/super-admin/settings')).data.data
  });

  const { data: plans = [] } = useQuery({
    queryKey: ['sa-plans'],
    queryFn: async () => (await api.get('/super-admin/subscription-plans')).data.data
  });

  const { data: auditLogs = [] } = useQuery({
    queryKey: ['sa-audit'],
    queryFn: async () => (await api.get('/super-admin/audit-logs')).data.data
  });

  const updateSetting = useMutation({
    mutationFn: async ({ key, settingValue }: { key: string; settingValue: string }) =>
      api.put(`/super-admin/settings/${encodeURIComponent(key)}`, { settingValue }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['sa-settings'] });
      showToast('Platform setting saved');
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  if (isLoading) return <LoadingState />;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Platform Configuration, Audit & Subscription Readiness</h1>
        <p className="text-sm text-slate-500">Global toggles, security parameters, compliance logs, and future subscription architecture</p>
      </div>

      {/* Platform Settings */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-4 text-base font-semibold text-slate-900">Global Platform Configuration</h2>
        <div className="space-y-3">
          {settings.map((s: { settingKey: string; settingValue: string; category: string; description?: string }) => {
            const val = editingValues[s.settingKey] ?? s.settingValue;
            return (
              <div key={s.settingKey} className="flex flex-col gap-2 rounded-xl border border-slate-100 p-3 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-xs font-semibold text-slate-800">{s.settingKey}</span>
                    <span className="rounded bg-sky-50 px-2 py-0.5 text-[10px] font-semibold text-sky-700">{s.category}</span>
                  </div>
                  <p className="text-xs text-slate-500">{s.description}</p>
                </div>
                <div className="flex items-center gap-2">
                  <input
                    value={val}
                    onChange={(e) => setEditingValues((prev) => ({ ...prev, [s.settingKey]: e.target.value }))}
                    className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs"
                  />
                  <button
                    onClick={() => updateSetting.mutate({ key: s.settingKey, settingValue: val })}
                    className="rounded-lg bg-sky-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-sky-700"
                  >
                    Save
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Future Subscription Architecture (No Payments in v1) */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="mb-3 flex items-center justify-between">
          <div>
            <h2 className="text-base font-semibold text-slate-900">Subscription Plans Architecture (Future Release)</h2>
            <p className="text-xs text-slate-500">Schema and quota scaffolding ready; payment execution is intentionally disabled in v1.</p>
          </div>
          <span className="rounded-full bg-amber-50 px-3 py-1 text-xs font-semibold text-amber-700">Payments Disabled (v1)</span>
        </div>
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {plans.map((p: { id: string; code: string; name: string; tier: string; monthlyAiLimit: number; active: boolean }) => (
            <div key={p.id} className="rounded-xl border border-slate-200 p-4">
              <div className="flex items-center justify-between">
                <p className="font-semibold text-slate-900">{p.name}</p>
                <StatusBadge status={p.active ? 'ACTIVE' : 'PLANNED'} />
              </div>
              <p className="mt-1 text-xs text-slate-500">Tier: {p.tier} · Code: {p.code} · Monthly AI Limit: {p.monthlyAiLimit} queries</p>
            </div>
          ))}
        </div>
      </div>

      {/* Platform Audit Logs */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Central Security & Audit Logs</h2>
        <div className="max-h-96 overflow-y-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-slate-100 text-slate-500">
              <tr>
                <th className="py-2 pr-3">Action</th>
                <th className="py-2 pr-3">Actor</th>
                <th className="py-2 pr-3">Details</th>
                <th className="py-2">Outcome</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {auditLogs.map((log: { id: string; action: string; actorEmail?: string; details?: string; outcome: string }) => (
                <tr key={log.id}>
                  <td className="py-2 pr-3 font-semibold text-slate-800">{log.action}</td>
                  <td className="py-2 pr-3 text-slate-600">{log.actorEmail || 'System'}</td>
                  <td className="py-2 pr-3 text-slate-600">{log.details}</td>
                  <td className="py-2"><StatusBadge status={log.outcome} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
