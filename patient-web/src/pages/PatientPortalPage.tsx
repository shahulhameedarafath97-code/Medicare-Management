import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  Building2,
  Ticket,
  FileText,
  ShieldCheck,
  Bell,
  Bot,
  FileDown,
  LogOut,
  AlertTriangle,
  Search
} from 'lucide-react';
import { api, downloadPdfWithAuth, extractErrorMessage } from '../lib/api';

type Tab = 'overview' | 'hospitals' | 'records' | 'consents' | 'ai';

export function PatientPortalPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const [tab, setTab] = useState<Tab>('overview');
  const [cityFilter, setCityFilter] = useState('');
  const [selectedHospitalId, setSelectedHospitalId] = useState('');
  const [selectedDoctorId, setSelectedDoctorId] = useState('');
  const [aiPrompt, setAiPrompt] = useState('');
  const [aiResult, setAiResult] = useState<{ response: string; emergencyAlert: boolean; disclaimer: string } | null>(null);
  const [toast, setToast] = useState('');
  const today = new Date().toISOString().slice(0, 10);

  const notify = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(''), 4000);
  };

  const { data: profile } = useQuery({ queryKey: ['pat-profile'], queryFn: async () => (await api.get('/patient/profile')).data.data });
  const { data: tokens = [] } = useQuery({ queryKey: ['pat-tokens'], queryFn: async () => (await api.get('/patient/tokens')).data.data });
  const { data: notifications = [] } = useQuery({ queryKey: ['pat-notifs'], queryFn: async () => (await api.get('/notifications')).data.data });
  const { data: hospitals = [] } = useQuery({
    queryKey: ['pub-hospitals', cityFilter],
    queryFn: async () => (await api.get(`/public/hospitals?query=${encodeURIComponent(cityFilter)}`)).data.data
  });
  const { data: hospitalDetails } = useQuery({
    queryKey: ['pub-hosp-detail', selectedHospitalId],
    enabled: !!selectedHospitalId,
    queryFn: async () => (await api.get(`/public/hospitals/${selectedHospitalId}`)).data.data
  });
  const { data: availability, refetch: refetchAvail } = useQuery({
    queryKey: ['pat-avail', selectedHospitalId, selectedDoctorId, today],
    enabled: !!selectedHospitalId && !!selectedDoctorId,
    queryFn: async () => (await api.get(`/public/tokens/availability?hospitalId=${selectedHospitalId}&targetType=DOCTOR_CONSULTATION&targetId=${selectedDoctorId}&date=${today}`)).data.data
  });
  const { data: records } = useQuery({ queryKey: ['pat-records'], queryFn: async () => (await api.get('/patient/records')).data.data });
  const { data: consents = [] } = useQuery({ queryKey: ['pat-consents'], queryFn: async () => (await api.get('/patient/consents')).data.data });

  const bookMutation = useMutation({
    mutationFn: async () =>
      api.post('/tokens/book', {
        hospitalId: selectedHospitalId,
        targetType: 'DOCTOR_CONSULTATION',
        targetId: selectedDoctorId,
        appointmentDate: today,
        bookingChannel: 'WEB_PORTAL'
      }),
    onSuccess: (res) => {
      qc.invalidateQueries({ queryKey: ['pat-tokens'] });
      qc.invalidateQueries({ queryKey: ['pat-notifs'] });
      refetchAvail();
      notify(`Booked Token #${res.data.data.token.tokenNumber}!`);
    },
    onError: (e) => notify(extractErrorMessage(e))
  });

  const grantConsent = useMutation({
    mutationFn: async (targetHospitalId: string) =>
      api.post('/patient/consents', {
        targetHospitalId,
        shareMedicalHistory: true,
        sharePrescriptions: true,
        shareLabReports: true,
        shareScanReports: true
      }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['pat-consents'] });
      notify('Cross-hospital record sharing enabled for selected hospital');
    }
  });

  const revokeConsent = useMutation({
    mutationFn: async (id: string) => api.post(`/patient/consents/${id}/revoke`),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['pat-consents'] });
      notify('Hospital record sharing access revoked');
    }
  });

  const askAi = useMutation({
    mutationFn: async () => (await api.post('/ai/patient', { prompt: aiPrompt })).data.data,
    onSuccess: (res) => {
      setAiResult(res);
      setAiPrompt('');
    },
    onError: (e) => notify(extractErrorMessage(e))
  });

  const logout = () => {
    localStorage.clear();
    navigate('/login');
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-4">
          <div>
            <p className="text-lg font-bold text-slate-900">MedNexus Patient Health App</p>
            {profile && (
              <p className="text-xs font-semibold text-teal-700">
                Global Patient ID: {profile.globalPatientId} · {profile.fullName}
              </p>
            )}
          </div>
          <button onClick={logout} className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700">
            <LogOut className="h-3.5 w-3.5" /> Sign Out
          </button>
        </div>
        <div className="mx-auto flex max-w-6xl gap-2 overflow-x-auto px-4 pb-3">
          {([
            ['overview', 'Dashboard & Tokens', Ticket],
            ['hospitals', 'Find Hospitals & Book', Building2],
            ['records', 'Prescriptions & Reports', FileText],
            ['consents', 'Record Sharing Consent', ShieldCheck],
            ['ai', 'AI Health Assistant', Bot]
          ] as const).map(([key, label, Icon]) => (
            <button
              key={key}
              onClick={() => setTab(key)}
              className={`inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold whitespace-nowrap ${
                tab === key ? 'bg-teal-600 text-white' : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
              }`}
            >
              <Icon className="h-3.5 w-3.5" /> {label}
            </button>
          ))}
        </div>
      </header>

      {toast && (
        <div className="mx-auto mt-4 max-w-6xl px-4">
          <div className="rounded-xl border border-teal-200 bg-teal-50 px-4 py-2.5 text-xs font-semibold text-teal-800">{toast}</div>
        </div>
      )}

      <main className="mx-auto max-w-6xl space-y-6 p-4 sm:p-6">
        {tab === 'overview' && (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <h2 className="mb-3 text-base font-semibold text-slate-900">Active Tokens & Appointments ({tokens.length})</h2>
              <div className="space-y-2.5">
                {tokens.map((t: { token: { id: string; tokenNumber: number; status: string; queuePosition: number; appointmentDate: string }; hospitalName: string; targetName: string }) => (
                  <div key={t.token.id} className="flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
                    <div>
                      <p className="font-bold text-sky-700">Token #{t.token.tokenNumber} · {t.hospitalName}</p>
                      <p className="text-slate-600">{t.targetName} · {t.token.appointmentDate} · Queue Pos: {t.token.queuePosition || '-'}</p>
                    </div>
                    <span className="rounded-full bg-teal-50 px-2.5 py-1 font-semibold text-teal-700">{t.token.status}</span>
                  </div>
                ))}
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <h2 className="mb-3 flex items-center gap-2 text-base font-semibold text-slate-900"><Bell className="h-4 w-4 text-sky-600" /> Notifications ({notifications.length})</h2>
              <div className="max-h-72 space-y-2 overflow-y-auto">
                {notifications.map((n: { id: string; title: string; message: string }) => (
                  <div key={n.id} className="rounded-xl bg-slate-50 p-3 text-xs">
                    <p className="font-semibold text-slate-900">{n.title}</p>
                    <p className="text-slate-600">{n.message}</p>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}

        {tab === 'hospitals' && (
          <div className="space-y-4">
            <div className="relative">
              <Search className="absolute left-3.5 top-3 h-4 w-4 text-slate-400" />
              <input value={cityFilter} onChange={(e) => setCityFilter(e.target.value)} placeholder="Search hospitals by name, city, or specialty..." className="w-full rounded-2xl border border-slate-200 bg-white py-2.5 pl-10 pr-4 text-sm" />
            </div>
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              {hospitals.map((h: { id: string; name: string; city: string; hospitalType: string; openingHours?: string }) => (
                <div key={h.id} className={`cursor-pointer rounded-2xl border p-4 transition ${selectedHospitalId === h.id ? 'border-teal-500 bg-teal-50/30' : 'border-slate-200 bg-white'}`} onClick={() => { setSelectedHospitalId(h.id); setSelectedDoctorId(''); }}>
                  <p className="font-bold text-slate-900">{h.name}</p>
                  <p className="text-xs text-slate-500">{h.city} · {h.hospitalType} · {h.openingHours}</p>
                </div>
              ))}
            </div>

            {hospitalDetails && (
              <div className="rounded-2xl border border-slate-200 bg-white p-5">
                <h3 className="mb-3 text-base font-semibold text-slate-900">Doctors at {hospitalDetails.hospital.name}</h3>
                <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
                  {hospitalDetails.doctors?.map((d: { id: string; fullName: string; specialization: string; consultationFee: number; dailyTokenLimit: number }) => (
                    <div key={d.id} className={`rounded-xl border p-3.5 text-xs ${selectedDoctorId === d.id ? 'border-sky-500 bg-sky-50/40' : 'border-slate-200'}`}>
                      <p className="font-bold text-slate-900">Dr. {d.fullName}</p>
                      <p className="text-slate-600">{d.specialization} · Fee ₹{d.consultationFee} · Limit {d.dailyTokenLimit}/day</p>
                      <button onClick={() => setSelectedDoctorId(d.id)} className="mt-2 rounded-lg bg-sky-600 px-3 py-1 font-semibold text-white">
                        Check Live Tokens
                      </button>
                    </div>
                  ))}
                </div>

                {availability && (
                  <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-xl bg-teal-50 p-4 text-xs">
                    <div className="font-semibold text-teal-900">
                      Booked: {availability.bookedCount} · Remaining: {availability.remainingCount} · Next Token: #{availability.nextTokenNumber}
                    </div>
                    <button onClick={() => bookMutation.mutate()} disabled={availability.remainingCount === 0} className="rounded-xl bg-teal-600 px-4 py-2 font-semibold text-white disabled:opacity-50">
                      Book Token #{availability.nextTokenNumber}
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>
        )}

        {tab === 'records' && records && (
          <div className="space-y-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <h2 className="mb-3 text-base font-semibold text-slate-900">My Prescriptions ({records.prescriptions?.length || 0})</h2>
              <div className="space-y-2">
                {records.prescriptions?.map((rx: { id: string; prescriptionCode: string; diagnosis: string; prescribedDate: string }) => (
                  <div key={rx.id} className="flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
                    <span><strong>{rx.prescriptionCode}</strong> — {rx.diagnosis} ({rx.prescribedDate})</span>
                    <button onClick={() => downloadPdfWithAuth(`/prescriptions/${rx.id}/pdf`, `${rx.prescriptionCode}.pdf`)} className="inline-flex items-center gap-1 rounded-lg bg-sky-50 px-3 py-1.5 font-semibold text-sky-700">
                      <FileDown className="h-3.5 w-3.5" /> PDF
                    </button>
                  </div>
                ))}
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div className="rounded-2xl border border-slate-200 bg-white p-5">
                <h2 className="mb-3 text-base font-semibold text-slate-900">Lab Reports ({records.labReports?.length || 0})</h2>
                {records.labReports?.map((r: { id: string; reportCode: string; testName: string }) => (
                  <div key={r.id} className="mb-2 flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
                    <span><strong>{r.reportCode}</strong> — {r.testName}</span>
                    <button onClick={() => downloadPdfWithAuth(`/lab/reports/${r.id}/pdf`, `${r.reportCode}.pdf`)} className="inline-flex items-center gap-1 rounded-lg bg-sky-50 px-3 py-1 font-semibold text-sky-700"><FileDown className="h-3.5 w-3.5" /> PDF</button>
                  </div>
                ))}
              </div>
              <div className="rounded-2xl border border-slate-200 bg-white p-5">
                <h2 className="mb-3 text-base font-semibold text-slate-900">Scan Reports ({records.scanReports?.length || 0})</h2>
                {records.scanReports?.map((r: { id: string; reportCode: string; impression: string }) => (
                  <div key={r.id} className="mb-2 flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
                    <span><strong>{r.reportCode}</strong> — {r.impression}</span>
                    <button onClick={() => downloadPdfWithAuth(`/scan/reports/${r.id}/pdf`, `${r.reportCode}.pdf`)} className="inline-flex items-center gap-1 rounded-lg bg-sky-50 px-3 py-1 font-semibold text-sky-700"><FileDown className="h-3.5 w-3.5" /> PDF</button>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}

        {tab === 'consents' && (
          <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5">
            <h2 className="text-base font-semibold text-slate-900">Cross-Hospital Medical Record Privacy & Consent</h2>
            <p className="text-xs text-slate-500">Hospitals never see records from another hospital unless you explicitly grant consent below. You may revoke access at any time.</p>
            <div className="flex flex-wrap gap-2">
              {hospitals.map((h: { id: string; name: string }) => (
                <button key={h.id} onClick={() => grantConsent.mutate(h.id)} className="rounded-xl border border-teal-200 bg-teal-50 px-3 py-2 text-xs font-semibold text-teal-800">
                  + Share Records with {h.name}
                </button>
              ))}
            </div>
            <div className="space-y-2">
              {consents.map((item: { consent: { id: string; status: string }; targetHospitalName: string }) => (
                <div key={item.consent.id} className="flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
                  <span>{item.targetHospitalName} — <strong>{item.consent.status}</strong></span>
                  {item.consent.status === 'GRANTED' && (
                    <button onClick={() => revokeConsent.mutate(item.consent.id)} className="rounded-lg bg-rose-50 px-3 py-1 font-semibold text-rose-700">Revoke Access</button>
                  )}
                </div>
              ))}
            </div>
          </div>
        )}

        {tab === 'ai' && (
          <div className="rounded-2xl border border-slate-200 bg-white p-5">
            <h2 className="mb-2 text-base font-semibold text-slate-900">AI Health & Report Explanation Assistant</h2>
            <p className="mb-4 text-xs text-slate-500">Informational only — does not diagnose or prescribe. For emergencies, call 112/911 immediately.</p>
            <form onSubmit={(e) => { e.preventDefault(); if (aiPrompt.trim()) askAi.mutate(); }} className="flex gap-2">
              <input value={aiPrompt} onChange={(e) => setAiPrompt(e.target.value)} placeholder="Ask to explain your lab report, prescription instructions, or which department to visit..." className="flex-1 rounded-xl border border-slate-200 px-4 py-2.5 text-sm" />
              <button type="submit" className="rounded-xl bg-teal-600 px-5 py-2.5 text-sm font-semibold text-white">Ask</button>
            </form>
            {aiResult && (
              <div className={`mt-4 rounded-xl border p-4 ${aiResult.emergencyAlert ? 'border-rose-300 bg-rose-50' : 'border-teal-200 bg-teal-50/40'}`}>
                {aiResult.emergencyAlert && (
                  <p className="mb-2 flex items-center gap-1.5 text-xs font-bold text-rose-700">
                    <AlertTriangle className="h-4 w-4" /> EMERGENCY SAFETY ALERT
                  </p>
                )}
                <pre className="whitespace-pre-wrap font-sans text-sm text-slate-800">{aiResult.response}</pre>
                <p className="mt-2 text-[11px] text-slate-500">{aiResult.disclaimer}</p>
              </div>
            )}
          </div>
        )}
      </main>
    </div>
  );
}
