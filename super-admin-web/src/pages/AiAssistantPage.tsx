import { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Bot, Send, Loader2 } from 'lucide-react';
import { api, extractErrorMessage } from '../lib/api';
import { useToast } from '../components/UiKit';

export function AiAssistantPage() {
  const { showToast } = useToast();
  const [prompt, setPrompt] = useState('');
  const [latestResponse, setLatestResponse] = useState<{ response: string; providerName: string; disclaimer: string } | null>(null);

  const { data: history = [], refetch } = useQuery({
    queryKey: ['sa-ai-history'],
    queryFn: async () => (await api.get('/ai/history/SUPER_ADMIN_AI')).data.data
  });

  const askMutation = useMutation({
    mutationFn: async (q: string) => (await api.post('/ai/super-admin', { prompt: q })).data.data,
    onSuccess: (res) => {
      setLatestResponse(res);
      setPrompt('');
      refetch();
    },
    onError: (e) => showToast(extractErrorMessage(e), 'error')
  });

  const quickPrompts = [
    'Summarize active hospitals, doctors, and platform token volume.',
    'Give operational insights across diagnostics and AI usage.',
    'How should I configure cross-hospital consent and security settings?'
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Super Admin AI Assistant</h1>
        <p className="text-sm text-slate-500">Natural language platform analytics, hospital activity summaries, and configuration guidance</p>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="mb-3 flex flex-wrap gap-2">
          {quickPrompts.map((qp) => (
            <button
              key={qp}
              onClick={() => askMutation.mutate(qp)}
              className="rounded-full border border-sky-200 bg-sky-50 px-3 py-1.5 text-xs font-medium text-sky-700 hover:bg-sky-100"
            >
              {qp}
            </button>
          ))}
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (prompt.trim()) askMutation.mutate(prompt.trim());
          }}
          className="flex gap-2"
        >
          <input
            value={prompt}
            onChange={(e) => setPrompt(e.target.value)}
            placeholder="Ask about platform metrics, hospital onboarding, or audit insights..."
            className="flex-1 rounded-xl border border-slate-200 px-4 py-2.5 text-sm outline-none focus:border-sky-500"
          />
          <button
            type="submit"
            disabled={askMutation.isPending}
            className="inline-flex items-center gap-2 rounded-xl bg-sky-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-sky-700 disabled:opacity-60"
          >
            {askMutation.isPending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
            Ask AI
          </button>
        </form>

        {latestResponse && (
          <div className="mt-5 rounded-xl border border-teal-200 bg-teal-50/40 p-4">
            <div className="mb-2 flex items-center justify-between">
              <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-teal-700">
                <Bot className="h-4 w-4" /> Provider: {latestResponse.providerName}
              </span>
              <span className="text-[11px] text-slate-500">{latestResponse.disclaimer}</span>
            </div>
            <pre className="whitespace-pre-wrap font-sans text-sm text-slate-800">{latestResponse.response}</pre>
          </div>
        )}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Recent AI Conversations</h2>
        <div className="space-y-3">
          {history.map((h: { id: string; prompt: string; response: string; providerName: string }) => (
            <div key={h.id} className="rounded-xl border border-slate-100 p-3.5 text-xs">
              <p className="font-semibold text-slate-900">Q: {h.prompt}</p>
              <pre className="mt-1.5 whitespace-pre-wrap font-sans text-slate-600">{h.response}</pre>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
