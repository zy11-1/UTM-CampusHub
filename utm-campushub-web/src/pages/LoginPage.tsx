import React, { useState } from 'react';
import { Lock, User, Zap, ShieldCheck } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export const LoginPage: React.FC = () => {
  const { login } = useAuth();
  const [matricNo, setMatricNo] = useState('A21EC0001');
  const [password, setPassword] = useState('password123');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await login(matricNo, password);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Login failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-slate-900 via-rose-950 to-slate-900 px-4">
      <div className="w-full max-w-md rounded-2xl border border-white/10 bg-white p-8 shadow-2xl">
        <div className="mb-6 text-center">
          <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-rose-900 text-lg font-extrabold text-white shadow">
            UTM
          </div>
          <h1 className="text-2xl font-bold text-slate-900">UTM CampusHub</h1>
          <p className="mt-1 text-sm text-slate-500">
            Modular Monolith · Redis Lua Atomic Booking · Dual-JWT Auth
          </p>
        </div>

        <div className="mb-5 grid grid-cols-2 gap-2 rounded-xl bg-slate-100 p-1.5 text-xs">
          <button
            type="button"
            onClick={() => {
              setMatricNo('A21EC0001');
              setPassword('password123');
            }}
            className={`rounded-lg py-2 font-semibold transition ${
              matricNo === 'A21EC0001' ? 'bg-white text-rose-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Student Demo (A21EC0001)
          </button>
          <button
            type="button"
            onClick={() => {
              setMatricNo('ADM001');
              setPassword('password123');
            }}
            className={`rounded-lg py-2 font-semibold transition ${
              matricNo === 'ADM001' ? 'bg-white text-rose-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Club Admin (ADM001)
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="mb-1 block text-xs font-semibold uppercase tracking-wider text-slate-600">
              Matric / Staff ID
            </label>
            <div className="relative">
              <User className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={matricNo}
                onChange={(e) => setMatricNo(e.target.value)}
                className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-rose-800 focus:outline-none"
                required
              />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold uppercase tracking-wider text-slate-600">
              Password
            </label>
            <div className="relative">
              <Lock className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-rose-800 focus:outline-none"
                required
              />
            </div>
          </div>

          {error && (
            <div className="rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {error}
            </div>
          )}

          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-xl bg-rose-900 py-2.5 text-sm font-semibold text-white shadow hover:bg-rose-800 disabled:opacity-50 transition"
          >
            {submitting ? 'Authenticating...' : 'Sign In to CampusHub'}
          </button>
        </form>

        <div className="mt-6 flex items-center justify-between border-t border-slate-100 pt-4 text-[11px] text-slate-400">
          <span className="inline-flex items-center gap-1">
            <Zap className="h-3.5 w-3.5 text-amber-500" /> Idempotent API Ready
          </span>
          <span className="inline-flex items-center gap-1">
            <ShieldCheck className="h-3.5 w-3.5 text-emerald-500" /> RBAC + JWT Rotation
          </span>
        </div>
      </div>
    </div>
  );
};
