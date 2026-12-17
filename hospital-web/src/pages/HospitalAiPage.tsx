import { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Bot, Send, Loader2 } from 'lucide-react';
import { api, extractErrorMessage } from '../lib/api';
import { useToast } from '../components/UiKit';

export function HospitalAiPage() {
  const { showToast } = useToast();
  const [prompt, setPrompt] = useState('');
  const [latest, setLatest] = useState<{ response: string; providerName: string; disclaimer: string } | null>(null);

  const { data: history = [], refetch } = useQuery({
    queryKey: ['hosp-ai-history'],
    queryFn: async () => (await api.get('/ai/history/HOSPITAL_ADMIN_AI')).data.data
  });

  const askAi = useMutation({
    mutationFn: async (q: string) => (await api.post('/ai/hospital-admin', { prompt: q })).data.data,
    onSuccess: (res) => {
      setLatest(res);
      setPrompt('');
      refetch();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const suggestions = [
    "Summarize today's appointments, active token queue, and pending lab/scan reports.",
    'Which departments and facilities are currently configured in our hospital?',
    'Give me staffing and queue throughput recommendations for today.'
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Hospital Operations AI Assistant</h1>
        <p className="text-sm text-slate-500">Strictly tenant-isolated to your assigned hospital metrics and schedules</p>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="mb-3 flex flex-wrap gap-2">
          {suggestions.map((s) => (
            <button key={s} onClick={() => askAi.mutate(s)} className="rounded-full border border-sky-200 bg-sky-50 px-3 py-1.5 text-xs font-medium text-sky-700">
              {s}
            </button>
          ))}
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (prompt.trim()) askAi.mutate(prompt.trim());
          }}
          className="flex gap-2"
        >
          <input
            value={prompt}
            onChange={(e) => setPrompt(e.target.value)}
            placeholder="Ask about hospital queues, appointments, departments, or pending diagnostics..."
            className="flex-1 rounded-xl border border-slate-200 px-4 py-2.5 text-sm outline-none focus:border-sky-500"
          />
          <button type="submit" disabled={askAi.isPending} className="inline-flex items-center gap-2 rounded-xl bg-sky-600 px-5 py-2.5 text-sm font-semibold text-white">
            {askAi.isPending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
            Ask AI
          </button>
        </form>

        {latest && (
          <div className="mt-4 rounded-xl border border-teal-200 bg-teal-50/40 p-4">
            <div className="mb-2 flex items-center justify-between text-xs">
              <span className="inline-flex items-center gap-1.5 font-semibold text-teal-700"><Bot className="h-4 w-4" /> {latest.providerName}</span>
              <span className="text-slate-500">{latest.disclaimer}</span>
            </div>
            <pre className="whitespace-pre-wrap font-sans text-sm text-slate-800">{latest.response}</pre>
          </div>
        )}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Hospital AI Conversation Log</h2>
        <div className="space-y-2.5">
          {history.map((h: { id: string; prompt: string; response: string }) => (
            <div key={h.id} className="rounded-xl border border-slate-100 p-3 text-xs">
              <p className="font-semibold text-slate-900">Q: {h.prompt}</p>
              <pre className="mt-1 whitespace-pre-wrap font-sans text-slate-600">{h.response}</pre>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
