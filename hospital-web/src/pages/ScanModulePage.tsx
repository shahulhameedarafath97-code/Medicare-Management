import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { FileDown, Plus } from 'lucide-react';
import { api, downloadPdfWithAuth, extractErrorMessage } from '../lib/api';
import { LoadingState, Modal, StatusBadge, useToast } from '../components/UiKit';

export function ScanModulePage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [orderOpen, setOrderOpen] = useState(false);
  const [selectedPatientId, setSelectedPatientId] = useState('');
  const [selectedServiceId, setSelectedServiceId] = useState('');
  const [reportOrderId, setReportOrderId] = useState<string | null>(null);
  const [findings, setFindings] = useState('');
  const [impression, setImpression] = useState('');
  const [scanFile, setScanFile] = useState<File | null>(null);

  const { data: services = [] } = useQuery({ queryKey: ['scan-services'], queryFn: async () => (await api.get('/hospital/scan/services')).data.data });
  const { data: patients = [] } = useQuery({ queryKey: ['hosp-patients-all'], queryFn: async () => (await api.get('/hospital/patients')).data.data });
  const { data: orders = [], isLoading } = useQuery({ queryKey: ['scan-orders'], queryFn: async () => (await api.get('/hospital/scan/orders')).data.data });
  const { data: reports = [] } = useQuery({ queryKey: ['scan-reports'], queryFn: async () => (await api.get('/hospital/scan/reports')).data.data });

  const createOrder = useMutation({
    mutationFn: async () => api.post('/hospital/scan/orders', { patientId: selectedPatientId, scanServiceId: selectedServiceId, clinicalIndication: 'Diagnostic imaging' }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['scan-orders'] }); showToast('Scan order created'); setOrderOpen(false); },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const submitReport = useMutation({
    mutationFn: async () => {
      const form = new FormData();
      form.append('findings', findings);
      form.append('impression', impression);
      if (scanFile) form.append('imageFile', scanFile);
      return api.post(`/hospital/scan/orders/${reportOrderId}/report`, form, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['scan-orders'] });
      qc.invalidateQueries({ queryKey: ['scan-reports'] });
      showToast('Radiology report submitted');
      setReportOrderId(null);
      setFindings('');
      setImpression('');
      setScanFile(null);
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const publishReport = useMutation({
    mutationFn: async (id: string) => api.post(`/hospital/scan/reports/${id}/publish`),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['scan-reports'] }); qc.invalidateQueries({ queryKey: ['scan-orders'] }); showToast('Scan report published to patient'); },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  if (isLoading) return <LoadingState />;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Radiology & Scan Centre</h1>
          <p className="text-sm text-slate-500">X-Ray, CT, MRI, Ultrasound, ECG workflows with object-stored imaging & DICOM-ready UIDs</p>
        </div>
        <button onClick={() => setOrderOpen(true)} className="inline-flex items-center gap-1.5 rounded-xl bg-sky-600 px-4 py-2 text-sm font-semibold text-white">
          <Plus className="h-4 w-4" /> New Scan Order
        </button>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Scan Orders ({orders.length})</h2>
        <div className="space-y-2">
          {orders.map((o: { id: string; orderCode: string; status: string; dicomStudyUid?: string }) => (
            <div key={o.id} className="flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
              <div>
                <p className="font-semibold text-slate-900">{o.orderCode}</p>
                <p className="text-slate-500">DICOM Study UID: {o.dicomStudyUid}</p>
              </div>
              <div className="flex items-center gap-2">
                <StatusBadge status={o.status} />
                {o.status === 'ORDERED' && (
                  <button onClick={() => setReportOrderId(o.id)} className="rounded-lg bg-teal-600 px-2.5 py-1 font-semibold text-white">Upload Image & Report</button>
                )}
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Radiology Reports ({reports.length})</h2>
        <div className="space-y-2">
          {reports.map((r: { id: string; reportCode: string; impression: string; status: string }) => (
            <div key={r.id} className="flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
              <div>
                <p className="font-semibold text-slate-900">{r.reportCode}</p>
                <p className="text-slate-500">{r.impression}</p>
              </div>
              <div className="flex items-center gap-2">
                <StatusBadge status={r.status} />
                {r.status !== 'PUBLISHED' && (
                  <button onClick={() => publishReport.mutate(r.id)} className="rounded-lg bg-teal-600 px-3 py-1 font-semibold text-white">Verify & Publish</button>
                )}
                <button onClick={() => downloadPdfWithAuth(`/scan/reports/${r.id}/pdf`, `${r.reportCode}.pdf`)} className="inline-flex items-center gap-1 rounded-lg border border-sky-200 bg-sky-50 px-2.5 py-1 font-semibold text-sky-700">
                  <FileDown className="h-3.5 w-3.5" /> PDF
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>

      <Modal open={orderOpen} onClose={() => setOrderOpen(false)} title="Create Scan Order">
        <div className="space-y-3">
          <select value={selectedPatientId} onChange={(e) => setSelectedPatientId(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="">Select Patient...</option>
            {patients.map((item: { patient: { id: string; fullName: string; globalPatientId: string } }) => (
              <option key={item.patient.id} value={item.patient.id}>{item.patient.fullName} ({item.patient.globalPatientId})</option>
            ))}
          </select>
          <select value={selectedServiceId} onChange={(e) => setSelectedServiceId(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="">Select Scan Service...</option>
            {services.map((s: { id: string; name: string; modality: string; price: number }) => (
              <option key={s.id} value={s.id}>{s.name} ({s.modality}) — ₹{s.price}</option>
            ))}
          </select>
          <div className="flex justify-end gap-2">
            <button onClick={() => setOrderOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button disabled={!selectedPatientId || !selectedServiceId} onClick={() => createOrder.mutate()} className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Order Scan</button>
          </div>
        </div>
      </Modal>

      <Modal open={!!reportOrderId} onClose={() => setReportOrderId(null)} title="Submit Radiology Report & Scan Image">
        <div className="space-y-3">
          <textarea rows={3} value={findings} onChange={(e) => setFindings(e.target.value)} placeholder="Detailed radiology findings..." className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input value={impression} onChange={(e) => setImpression(e.target.value)} placeholder="Radiology impression..." className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Scan Image / Attachment (Stored in Object Storage)</label>
            <input type="file" onChange={(e) => setScanFile(e.target.files?.[0] || null)} className="text-xs" />
          </div>
          <div className="flex justify-end gap-2">
            <button onClick={() => setReportOrderId(null)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button onClick={() => submitReport.mutate()} className="rounded-xl bg-teal-600 px-5 py-2 text-sm font-semibold text-white">Submit Report</button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
