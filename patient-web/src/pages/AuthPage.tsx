import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { HeartHandshake, Loader2 } from 'lucide-react';
import { api, extractErrorMessage } from '../lib/api';

export function AuthPage() {
  const navigate = useNavigate();
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const form = useForm({ defaultValues: { gender: 'MALE' } as Record<string, string> });

  const onSubmit = async (values: Record<string, string>) => {
    setError('');
    setLoading(true);
    try {
      const endpoint = mode === 'login' ? '/auth/login' : '/auth/patient/register';
      const { data } = await api.post(endpoint, values);
      const user = data.data.user;
      if (!user.roles.includes('PATIENT')) {
        setError('Please sign in with a Patient account.');
        setLoading(false);
        return;
      }
      localStorage.setItem('pat_access_token', data.data.accessToken);
      localStorage.setItem('pat_refresh_token', data.data.refreshToken);
      localStorage.setItem('pat_user', JSON.stringify(user));
      navigate('/');
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-teal-50 via-white to-sky-50 p-4">
      <div className="w-full max-w-md rounded-3xl border border-slate-200 bg-white p-8 shadow-lg">
        <div className="mb-6 flex items-center gap-3">
          <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-br from-teal-600 to-sky-600 text-white">
            <HeartHandshake className="h-6 w-6" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-slate-900">MedNexus Patient Portal</h1>
            <p className="text-xs text-slate-500">One Global Patient ID across all network hospitals</p>
          </div>
        </div>

        <div className="mb-5 grid grid-cols-2 rounded-xl bg-slate-100 p-1 text-xs font-semibold">
          <button type="button" onClick={() => setMode('login')} className={`rounded-lg py-2 ${mode === 'login' ? 'bg-white text-sky-700 shadow-xs' : 'text-slate-600'}`}>
            Sign In
          </button>
          <button type="button" onClick={() => setMode('register')} className={`rounded-lg py-2 ${mode === 'register' ? 'bg-white text-sky-700 shadow-xs' : 'text-slate-600'}`}>
            New Patient Registration
          </button>
        </div>

        {error && <div className="mb-4 rounded-xl bg-rose-50 p-3 text-xs text-rose-700">{error}</div>}

        <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-3">
          {mode === 'register' && (
            <>
              <input placeholder="Full Name" {...form.register('fullName', { required: true })} className="w-full rounded-xl border border-slate-200 px-3.5 py-2 text-sm" />
              <input placeholder="Mobile Number (+91...)" {...form.register('mobileNumber', { required: true })} className="w-full rounded-xl border border-slate-200 px-3.5 py-2 text-sm" />
              <div className="grid grid-cols-2 gap-2">
                <input type="date" {...form.register('dateOfBirth', { required: true })} className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
                <select {...form.register('gender')} className="rounded-xl border border-slate-200 px-3 py-2 text-sm">
                  <option value="MALE">Male</option>
                  <option value="FEMALE">Female</option>
                  <option value="OTHER">Other</option>
                </select>
              </div>
              <input placeholder="Emergency Contact" {...form.register('emergencyContact')} className="w-full rounded-xl border border-slate-200 px-3.5 py-2 text-sm" />
            </>
          )}
          <input type="email" placeholder="Email Address" {...form.register('email', { required: true })} className="w-full rounded-xl border border-slate-200 px-3.5 py-2 text-sm" />
          <input type="password" placeholder="Password" {...form.register('password', { required: true })} className="w-full rounded-xl border border-slate-200 px-3.5 py-2 text-sm" />
          <button type="submit" disabled={loading} className="flex w-full items-center justify-center gap-2 rounded-xl bg-teal-600 py-2.5 text-sm font-semibold text-white hover:bg-teal-700">
            {loading && <Loader2 className="h-4 w-4 animate-spin" />}
            {mode === 'login' ? 'Sign In' : 'Create Global Patient ID'}
          </button>
        </form>
      </div>
    </div>
  );
}
