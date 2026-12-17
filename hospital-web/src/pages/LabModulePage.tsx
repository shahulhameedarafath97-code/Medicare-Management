import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { FileDown, Plus } from 'lucide-react';
import { api, downloadPdfWithAuth, extractErrorMessage } from '../lib/api';
import { LoadingState, Modal, StatusBadge, useToast } from '../components/UiKit';

export function LabModulePage() {
  const qc = useQueryClient();
  const { showToast } = useToast();
  const [orderOpen, setOrderOpen] = useState(false);
  const [selectedPatientId, setSelectedPatientId] = useState('');
  const [selectedTestId, setSelectedTestId] = useState('');
  const [reportOrderId, setReportOrderId] = useState<string | null>(null);
  const [paramName, setParamName] = useState('Hemoglobin');
  const [paramVal, setParamVal] = useState('13.5');
  const [paramUnit, setParamUnit] = useState('g/dL');
  const [paramRange, setParamRange] = useState('12.0 - 16.0');

  const { data: tests = [] } = useQuery({ queryKey: ['lab-tests'], queryFn: async () => (await api.get('/hospital/lab/tests')).data.data });
  const { data: patients = [] } = useQuery({ queryKey: ['hosp-patients-all'], queryFn: async () => (await api.get('/hospital/patients')).data.data });
  const { data: orders = [], isLoading } = useQuery({ queryKey: ['lab-orders'], queryFn: async () => (await api.get('/hospital/lab/orders')).data.data });
  const { data: reports = [] } = useQuery({ queryKey: ['lab-reports'], queryFn: async () => (await api.get('/hospital/lab/reports')).data.data });

  const createOrder = useMutation({
    mutationFn: async () => api.post('/hospital/lab/orders', { patientId: selectedPatientId, labTestIds: [selectedTestId] }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['lab-orders'] }); showToast('Lab order created'); setOrderOpen(false); },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const collectSample = useMutation({
    mutationFn: async (orderId: string) => api.post(`/hospital/lab/orders/${orderId}/collect-sample`, { sampleType: 'Whole Blood' }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['lab-orders'] }); showToast('Sample collected & barcoded'); },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const submitResult = useMutation({
    mutationFn: async () =>
      api.post(`/hospital/lab/orders/${reportOrderId}/report`, {
        testName: 'Diagnostic Lab Panel',
        remarks: 'Processed in automated analyzer',
        results: [{ parameterName: paramName, resultValue: paramVal, unit: paramUnit, referenceRange: paramRange, flag: 'NORMAL' }]
      }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['lab-orders'] });
      qc.invalidateQueries({ queryKey: ['lab-reports'] });
      showToast('Lab results submitted for verification');
      setReportOrderId(null);
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const publishReport = useMutation({
    mutationFn: async (reportId: string) => api.post(`/hospital/lab/reports/${reportId}/publish`),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['lab-reports'] }); qc.invalidateQueries({ queryKey: ['lab-orders'] }); showToast('Lab report verified & published to patient'); },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  if (isLoading) return <LoadingState />;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Laboratory Management</h1>
          <p className="text-sm text-slate-500">Order tests, collect barcoded samples, enter results, verify & publish immutable PDF reports</p>
        </div>
        <button onClick={() => setOrderOpen(true)} className="inline-flex items-center gap-1.5 rounded-xl bg-sky-600 px-4 py-2 text-sm font-semibold text-white">
          <Plus className="h-4 w-4" /> New Lab Order
        </button>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Lab Orders ({orders.length})</h2>
        <div className="space-y-2">
          {orders.map((o: { id: string; orderCode: string; status: string; items: { testName: string }[] }) => (
            <div key={o.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-100 p-3 text-xs">
              <div>
                <p className="font-semibold text-slate-900">{o.orderCode} — {o.items?.map((i) => i.testName).join(', ')}</p>
              </div>
              <div className="flex items-center gap-2">
                <StatusBadge status={o.status} />
                {o.status === 'ORDERED' && (
                  <button onClick={() => collectSample.mutate(o.id)} className="rounded-lg bg-sky-50 px-2.5 py-1 font-semibold text-sky-700">Collect Sample</button>
                )}
                {(o.status === 'SAMPLE_COLLECTED' || o.status === 'ORDERED') && (
                  <button onClick={() => setReportOrderId(o.id)} className="rounded-lg bg-teal-600 px-2.5 py-1 font-semibold text-white">Enter Results</button>
                )}
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Lab Reports ({reports.length})</h2>
        <div className="space-y-2">
          {reports.map((r: { id: string; reportCode: string; testName: string; status: string }) => (
            <div key={r.id} className="flex items-center justify-between rounded-xl border border-slate-100 p-3 text-xs">
              <div>
                <p className="font-semibold text-slate-900">{r.reportCode} — {r.testName}</p>
              </div>
              <div className="flex items-center gap-2">
                <StatusBadge status={r.status} />
                {r.status !== 'PUBLISHED' && (
                  <button onClick={() => publishReport.mutate(r.id)} className="rounded-lg bg-teal-600 px-3 py-1 font-semibold text-white">Verify & Publish</button>
                )}
                <button onClick={() => downloadPdfWithAuth(`/lab/reports/${r.id}/pdf`, `${r.reportCode}.pdf`)} className="inline-flex items-center gap-1 rounded-lg border border-sky-200 bg-sky-50 px-2.5 py-1 font-semibold text-sky-700">
                  <FileDown className="h-3.5 w-3.5" /> PDF
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>

      <Modal open={orderOpen} onClose={() => setOrderOpen(false)} title="Create Lab Test Order">
        <div className="space-y-3">
          <select value={selectedPatientId} onChange={(e) => setSelectedPatientId(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="">Select Patient...</option>
            {patients.map((item: { patient: { id: string; fullName: string; globalPatientId: string } }) => (
              <option key={item.patient.id} value={item.patient.id}>{item.patient.fullName} ({item.patient.globalPatientId})</option>
            ))}
          </select>
          <select value={selectedTestId} onChange={(e) => setSelectedTestId(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm">
            <option value="">Select Lab Test...</option>
            {tests.map((t: { id: string; name: string; price: number }) => (
              <option key={t.id} value={t.id}>{t.name} (₹{t.price})</option>
            ))}
          </select>
          <div className="flex justify-end gap-2">
            <button onClick={() => setOrderOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
            <button disabled={!selectedPatientId || !selectedTestId} onClick={() => createOrder.mutate()} className="rounded-xl bg-sky-600 px-5 py-2 text-sm font-semibold text-white">Order Test</button>
          </div>
        </div>
      </Modal>

      <Modal open={!!reportOrderId} onClose={() => setReportOrderId(null)} title="Enter Laboratory Test Results">
        <div className="grid grid-cols-2 gap-3">
          <input value={paramName} onChange={(e) => setParamName(e.target.value)} placeholder="Parameter" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input value={paramVal} onChange={(e) => setParamVal(e.target.value)} placeholder="Result Value" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input value={paramUnit} onChange={(e) => setParamUnit(e.target.value)} placeholder="Unit" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          <input value={paramRange} onChange={(e) => setParamRange(e.target.value)} placeholder="Reference Range" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
        </div>
        <div className="mt-4 flex justify-end gap-2">
          <button onClick={() => setReportOrderId(null)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm">Cancel</button>
          <button onClick={() => submitResult.mutate()} className="rounded-xl bg-teal-600 px-5 py-2 text-sm font-semibold text-white">Submit for Verification</button>
        </div>
      </Modal>
    </div>
  );
}
