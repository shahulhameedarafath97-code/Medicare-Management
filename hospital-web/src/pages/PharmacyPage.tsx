import { useQuery } from '@tanstack/react-query';
import { FileDown } from 'lucide-react';
import { api, downloadPdfWithAuth } from '../lib/api';
import { LoadingState, StatusBadge } from '../components/UiKit';

export function PharmacyPage() {
  const { data: prescriptions = [], isLoading } = useQuery({
    queryKey: ['hosp-prescriptions'],
    queryFn: async () => (await api.get('/hospital/prescriptions')).data.data
  });

  if (isLoading) return <LoadingState />;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Pharmacy Queue & Authorized Prescriptions</h1>
        <p className="text-sm text-slate-500">View finalized, digitally signed prescriptions issued inside this hospital</p>
      </div>

      <div className="space-y-3">
        {prescriptions.map((rx: { id: string; prescriptionCode: string; diagnosis: string; prescribedDate: string; doctorSignature?: string; items: { id: string; medicineName: string; dosage: string; frequency: string; duration: string }[] }) => (
          <div key={rx.id} className="rounded-2xl border border-slate-200 bg-white p-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <p className="font-bold text-slate-900">{rx.prescriptionCode} — {rx.diagnosis}</p>
                <p className="text-xs text-slate-500">Date: {rx.prescribedDate} · Signed: {rx.doctorSignature}</p>
              </div>
              <div className="flex items-center gap-2">
                <StatusBadge status="FINALIZED" />
                <button
                  onClick={() => downloadPdfWithAuth(`/prescriptions/${rx.id}/pdf`, `${rx.prescriptionCode}.pdf`)}
                  className="inline-flex items-center gap-1 rounded-lg border border-sky-200 bg-sky-50 px-3 py-1.5 text-xs font-semibold text-sky-700"
                >
                  <FileDown className="h-3.5 w-3.5" /> Print / PDF
                </button>
              </div>
            </div>
            <div className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-3">
              {rx.items?.map((item) => (
                <div key={item.id} className="rounded-xl bg-slate-50 p-2.5 text-xs">
                  <p className="font-semibold text-slate-800">{item.medicineName}</p>
                  <p className="text-slate-500">{item.dosage} · {item.frequency} · {item.duration}</p>
                </div>
              ))}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
