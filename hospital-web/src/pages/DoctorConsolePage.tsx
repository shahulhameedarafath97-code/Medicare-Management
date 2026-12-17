import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { FileDown, Bot, Plus, Trash2, Activity } from 'lucide-react';
import { api, downloadPdfWithAuth, extractErrorMessage } from '../lib/api';
import { LoadingState, StatusBadge, useToast } from '../components/UiKit';

export function DoctorConsolePage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [selectedPatientId, setSelectedPatientId] = useState('');
  const [symptoms, setSymptoms] = useState('');
  const [diagnosis, setDiagnosis] = useState('');
  const [clinicalNotes, setClinicalNotes] = useState('');
  const [vitalsText, setVitalsText] = useState('BP: 120/80 mmHg, Pulse: 74 bpm, Temp: 98.4 F');
  const [activeConsultationId, setActiveConsultationId] = useState('');
  const [medicines, setMedicines] = useState([{ medicineName: '', dosage: '', frequency: '', duration: '', instructions: '' }]);
  const [aiPrompt, setAiPrompt] = useState('');
  const [aiDraft, setAiDraft] = useState('');

  const { data: patients = [], isLoading } = useQuery({
    queryKey: ['hosp-patients-all'],
    queryFn: async () => (await api.get('/hospital/patients')).data.data
  });

  const { data: patientRecords } = useQuery({
    queryKey: ['hosp-patient-records', selectedPatientId],
    enabled: !!selectedPatientId,
    queryFn: async () => (await api.get(`/hospital/patients/${selectedPatientId}/records`)).data.data
  });

  const { data: prescriptions = [] } = useQuery({
    queryKey: ['hosp-prescriptions'],
    queryFn: async () => (await api.get('/hospital/prescriptions')).data.data
  });

  const saveConsultation = useMutation({
    mutationFn: async () =>
      api.post('/hospital/consultations', {
        patientId: selectedPatientId,
        symptoms,
        diagnosis,
        clinicalNotes,
        vitalsJson: vitalsText,
        completeConsultation: true
      }),
    onSuccess: (res) => {
      setActiveConsultationId(res.data.data.id);
      qc.invalidateQueries({ queryKey: ['hosp-patient-records', selectedPatientId] });
      showToast('Consultation saved! You can now issue a prescription.');
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const saveVitals = useMutation({
    mutationFn: async () => api.post('/hospital/vitals', { patientId: selectedPatientId, vitalsJson: vitalsText }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['hosp-patient-records', selectedPatientId] });
      showToast('Vitals recorded to patient chart');
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const createRx = useMutation({
    mutationFn: async () =>
      api.post('/hospital/prescriptions', {
        consultationId: activeConsultationId,
        diagnosis: diagnosis || 'Clinical Consultation',
        symptoms,
        instructions: 'Follow dosage schedule carefully.',
        items: medicines.filter((m) => m.medicineName.trim())
      }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['hosp-prescriptions'] });
      qc.invalidateQueries({ queryKey: ['hosp-patient-records', selectedPatientId] });
      showToast('Finalized digital prescription issued & patient notified');
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const askDoctorAi = useMutation({
    mutationFn: async () =>
      (await api.post('/ai/doctor', { prompt: aiPrompt, patientId: selectedPatientId || null })).data.data,
    onSuccess: (res) => {
      setAiDraft(res.response);
      showToast('AI draft generated — physician review required');
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  if (isLoading) return <LoadingState />;

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold text-slate-900">Doctor Consultation, Vitals & Digital Prescriptions</h1>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <label className="mb-1.5 block text-xs font-semibold text-slate-700">Select Patient</label>
        <select value={selectedPatientId} onChange={(e) => setSelectedPatientId(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 text-sm">
          <option value="">Choose patient from hospital registry...</option>
          {patients.map((item: { patient: { id: string; fullName: string; globalPatientId: string; allergies?: string } }) => (
            <option key={item.patient.id} value={item.patient.id}>
              {item.patient.fullName} ({item.patient.globalPatientId}) {item.patient.allergies ? `— Allergies: ${item.patient.allergies}` : ''}
            </option>
          ))}
        </select>
      </div>

      {selectedPatientId && (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          {/* Consultation & Vitals */}
          <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5">
            <h2 className="text-base font-semibold text-slate-900">Clinical Notes & Vitals</h2>
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-600">Vitals (Doctor / Nurse)</label>
              <div className="flex gap-2">
                <input value={vitalsText} onChange={(e) => setVitalsText(e.target.value)} className="flex-1 rounded-xl border border-slate-200 px-3 py-2 text-xs" />
                <button onClick={() => saveVitals.mutate()} className="inline-flex items-center gap-1 rounded-xl border border-teal-200 bg-teal-50 px-3 py-2 text-xs font-semibold text-teal-700">
                  <Activity className="h-3.5 w-3.5" /> Record Vitals
                </button>
              </div>
            </div>
            <input value={symptoms} onChange={(e) => setSymptoms(e.target.value)} placeholder="Presenting symptoms..." className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input value={diagnosis} onChange={(e) => setDiagnosis(e.target.value)} placeholder="Clinical diagnosis..." className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <textarea rows={3} value={clinicalNotes} onChange={(e) => setClinicalNotes(e.target.value)} placeholder="Clinical examination & notes..." className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <button onClick={() => saveConsultation.mutate()} className="rounded-xl bg-sky-600 px-4 py-2 text-sm font-semibold text-white hover:bg-sky-700">
              Complete & Save Consultation
            </button>

            {/* Doctor AI Assistant */}
            <div className="rounded-xl border border-sky-100 bg-sky-50/50 p-3.5">
              <p className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-sky-800">
                <Bot className="h-4 w-4" /> Doctor AI Documentation Assistant (Review Required)
              </p>
              <div className="flex gap-2">
                <input value={aiPrompt} onChange={(e) => setAiPrompt(e.target.value)} placeholder="e.g. Draft SOAP note or summarize authorized patient history" className="flex-1 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs" />
                <button onClick={() => askDoctorAi.mutate()} className="rounded-lg bg-sky-600 px-3 py-1.5 text-xs font-semibold text-white">Draft</button>
              </div>
              {aiDraft && <pre className="mt-2 whitespace-pre-wrap rounded-lg bg-white p-2.5 font-sans text-xs text-slate-700">{aiDraft}</pre>}
            </div>
          </div>

          {/* Digital Prescription Builder + Authorized History */}
          <div className="space-y-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <div className="mb-3 flex items-center justify-between">
                <h2 className="text-base font-semibold text-slate-900">Digital Prescription</h2>
                <button
                  onClick={() => setMedicines([...medicines, { medicineName: '', dosage: '', frequency: '', duration: '', instructions: '' }])}
                  className="inline-flex items-center gap-1 text-xs font-semibold text-sky-600"
                >
                  <Plus className="h-3.5 w-3.5" /> Add Medicine
                </button>
              </div>
              <div className="space-y-2.5">
                {medicines.map((m, i) => (
                  <div key={i} className="grid grid-cols-2 gap-2 rounded-xl border border-slate-100 p-2.5 sm:grid-cols-5">
                    <input placeholder="Medicine" value={m.medicineName} onChange={(e) => { const c = [...medicines]; c[i].medicineName = e.target.value; setMedicines(c); }} className="rounded-lg border border-slate-200 px-2 py-1 text-xs sm:col-span-2" />
                    <input placeholder="Dosage" value={m.dosage} onChange={(e) => { const c = [...medicines]; c[i].dosage = e.target.value; setMedicines(c); }} className="rounded-lg border border-slate-200 px-2 py-1 text-xs" />
                    <input placeholder="Freq (BID)" value={m.frequency} onChange={(e) => { const c = [...medicines]; c[i].frequency = e.target.value; setMedicines(c); }} className="rounded-lg border border-slate-200 px-2 py-1 text-xs" />
                    <div className="flex gap-1">
                      <input placeholder="Duration" value={m.duration} onChange={(e) => { const c = [...medicines]; c[i].duration = e.target.value; setMedicines(c); }} className="w-full rounded-lg border border-slate-200 px-2 py-1 text-xs" />
                      {medicines.length > 1 && (
                        <button onClick={() => setMedicines(medicines.filter((_, idx) => idx !== i))} className="text-rose-500"><Trash2 className="h-3.5 w-3.5" /></button>
                      )}
                    </div>
                  </div>
                ))}
              </div>
              <button
                disabled={!activeConsultationId}
                onClick={() => createRx.mutate()}
                className="mt-3 rounded-xl bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-50"
              >
                Finalize & Sign Prescription
              </button>
              {!activeConsultationId && <p className="mt-1 text-[11px] text-slate-400">Save consultation first to bind prescription.</p>}
            </div>

            {patientRecords && (
              <div className="rounded-2xl border border-slate-200 bg-white p-5">
                <div className="mb-2 flex items-center justify-between">
                  <h3 className="text-sm font-semibold text-slate-900">Authorized Medical History</h3>
                  <StatusBadge status={patientRecords.crossHospitalConsentActive ? 'CROSS-HOSPITAL SHARED' : 'OWN HOSPITAL ONLY'} />
                </div>
                <div className="max-h-48 space-y-1.5 overflow-y-auto text-xs">
                  {patientRecords.timeline?.map((t: { id: string; recordType: string; title: string; summary?: string }) => (
                    <div key={t.id} className="rounded-lg bg-slate-50 px-3 py-2">
                      <span className="font-semibold text-sky-700">[{t.recordType}]</span> {t.title} — <span className="text-slate-500">{t.summary}</span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Hospital Prescriptions List */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Issued Hospital Prescriptions ({prescriptions.length})</h2>
        <div className="space-y-2">
          {prescriptions.map((rx: { id: string; prescriptionCode: string; diagnosis: string; prescribedDate: string; doctorSignature?: string }) => (
            <div key={rx.id} className="flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
              <div>
                <p className="font-semibold text-slate-900">{rx.prescriptionCode} — {rx.diagnosis}</p>
                <p className="text-slate-500">Date: {rx.prescribedDate} · {rx.doctorSignature}</p>
              </div>
              <button
                onClick={() => downloadPdfWithAuth(`/prescriptions/${rx.id}/pdf`, `${rx.prescriptionCode}.pdf`)}
                className="inline-flex items-center gap-1 rounded-lg border border-sky-200 bg-sky-50 px-3 py-1.5 font-semibold text-sky-700"
              >
                <FileDown className="h-3.5 w-3.5" /> PDF
              </button>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
