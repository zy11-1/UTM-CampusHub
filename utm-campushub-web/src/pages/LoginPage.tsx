import React, { useState } from 'react';
import { Lock, User, Zap, ShieldCheck, Mail, IdCard, UserPlus, LogIn } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useI18n, LanguageSwitcher } from '../i18n/LanguageContext';

export const LoginPage: React.FC = () => {
  const { login, register } = useAuth();
  const { t } = useI18n();
  const [mode, setMode] = useState<'login' | 'register'>('login');

  const [matricNo, setMatricNo] = useState('A21EC0001');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('password123');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const switchMode = (nextMode: 'login' | 'register') => {
    setMode(nextMode);
    setError('');
    if (nextMode === 'login') {
      setMatricNo('A21EC0001');
      setPassword('password123');
    } else {
      setMatricNo('');
      setFullName('');
      setEmail('');
      setPassword('');
      setConfirmPassword('');
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    if (mode === 'register') {
      const normalizedMatric = matricNo.trim().toUpperCase();
      const normalizedEmail = email.trim().toLowerCase();

      if (!/^[ABMP]\d{2}[A-Z]{2}\d{4}$/.test(normalizedMatric)) {
        setError(t.auth.errInvalidMatric);
        return;
      }
      if (!/^[a-z0-9._%+-]+@(graduate\.)?utm\.my$/.test(normalizedEmail)) {
        setError(t.auth.errInvalidEmail);
        return;
      }
      if (password.length < 8 || !/(?=.*[A-Za-z])(?=.*\d)/.test(password)) {
        setError(t.auth.errWeakPassword);
        return;
      }
      if (password !== confirmPassword) {
        setError(t.auth.errPasswordMismatch);
        return;
      }

      setSubmitting(true);
      try {
        await register({
          matricNo: normalizedMatric,
          fullName: fullName.trim(),
          email: normalizedEmail,
          password,
        });
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : t.auth.errRegisterFailed);
      } finally {
        setSubmitting(false);
      }
      return;
    }

    setSubmitting(true);
    try {
      await login(matricNo, password);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t.auth.errLoginFailed);
    } finally {
      setSubmitting(false);
    }
  };

  return (
      <div className="flex min-h-screen flex-col items-center justify-center bg-gradient-to-br from-slate-900 via-rose-950 to-slate-900 px-4 py-8">
        <div className="mb-4 flex w-full max-w-md justify-end">
          <LanguageSwitcher variant="dark" />
        </div>

        <div className="w-full max-w-md rounded-2xl border border-white/10 bg-white p-8 shadow-2xl">
          <div className="mb-5 text-center">
            <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-rose-900 text-lg font-extrabold text-white shadow">
              UTM
            </div>
            <h1 className="text-2xl font-bold text-slate-900">{t.common.appName}</h1>
            <p className="mt-1 text-xs text-slate-500">{t.auth.subtitle}</p>
          </div>

          <div className="mb-5 grid grid-cols-2 gap-1.5 rounded-xl bg-slate-100 p-1 text-xs font-semibold">
            <button
                type="button"
                onClick={() => switchMode('login')}
                className={`flex items-center justify-center gap-1.5 rounded-lg py-2 transition ${
                    mode === 'login' ? 'bg-rose-900 text-white shadow-sm' : 'text-slate-600 hover:text-slate-900'
                }`}
            >
              <LogIn className="h-3.5 w-3.5" />
              {t.auth.tabSignIn}
            </button>
            <button
                type="button"
                onClick={() => switchMode('register')}
                className={`flex items-center justify-center gap-1.5 rounded-lg py-2 transition ${
                    mode === 'register' ? 'bg-rose-900 text-white shadow-sm' : 'text-slate-600 hover:text-slate-900'
                }`}
            >
              <UserPlus className="h-3.5 w-3.5" />
              {t.auth.tabRegister}
            </button>
          </div>

          {mode === 'login' && (
              <div className="mb-4 grid grid-cols-2 gap-2 rounded-xl border border-slate-200 bg-slate-50 p-1 text-[11px]">
                <button
                    type="button"
                    onClick={() => {
                      setMatricNo('A21EC0001');
                      setPassword('password123');
                      setError('');
                    }}
                    className={`rounded-lg py-1.5 font-medium transition ${
                        matricNo === 'A21EC0001' ? 'bg-white text-rose-900 shadow-sm' : 'text-slate-500 hover:text-slate-800'
                    }`}
                >
                  {t.auth.demoStudent}
                </button>
                <button
                    type="button"
                    onClick={() => {
                      setMatricNo('ADM001');
                      setPassword('password123');
                      setError('');
                    }}
                    className={`rounded-lg py-1.5 font-medium transition ${
                        matricNo === 'ADM001' ? 'bg-white text-rose-900 shadow-sm' : 'text-slate-500 hover:text-slate-800'
                    }`}
                >
                  {t.auth.demoAdmin}
                </button>
              </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-3.5">
            <div>
              <label className="mb-1 block text-xs font-semibold uppercase tracking-wider text-slate-600">
                {mode === 'login' ? t.auth.matricOrStaffLabel : t.auth.matricLabel}
              </label>
              <div className="relative">
                <User className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                <input
                    type="text"
                    value={matricNo}
                    onChange={(e) => setMatricNo(e.target.value)}
                    placeholder={mode === 'register' ? t.auth.matricPlaceholderReg : t.auth.matricPlaceholderLogin}
                    className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm uppercase placeholder:normal-case focus:border-rose-800 focus:outline-none"
                    required
                />
              </div>
            </div>

            {mode === 'register' && (
                <>
                  <div>
                    <label className="mb-1 block text-xs font-semibold uppercase tracking-wider text-slate-600">
                      {t.auth.fullNameLabel}
                    </label>
                    <div className="relative">
                      <IdCard className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                      <input
                          type="text"
                          value={fullName}
                          onChange={(e) => setFullName(e.target.value)}
                          placeholder={t.auth.fullNamePlaceholder}
                          className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-rose-800 focus:outline-none"
                          required
                      />
                    </div>
                  </div>

                  <div>
                    <label className="mb-1 block text-xs font-semibold uppercase tracking-wider text-slate-600">
                      {t.auth.emailLabel}
                    </label>
                    <div className="relative">
                      <Mail className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                      <input
                          type="email"
                          value={email}
                          onChange={(e) => setEmail(e.target.value)}
                          placeholder={t.auth.emailPlaceholder}
                          className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-rose-800 focus:outline-none"
                          required
                      />
                    </div>
                  </div>
                </>
            )}

            <div>
              <label className="mb-1 block text-xs font-semibold uppercase tracking-wider text-slate-600">
                {t.auth.passwordLabel}
              </label>
              <div className="relative">
                <Lock className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                <input
                    type="password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder={mode === 'register' ? t.auth.passwordPlaceholderReg : t.auth.passwordPlaceholderLogin}
                    className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-rose-800 focus:outline-none"
                    required
                />
              </div>
            </div>

            {mode === 'register' && (
                <div>
                  <label className="mb-1 block text-xs font-semibold uppercase tracking-wider text-slate-600">
                    {t.auth.confirmPasswordLabel}
                  </label>
                  <div className="relative">
                    <Lock className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                    <input
                        type="password"
                        value={confirmPassword}
                        onChange={(e) => setConfirmPassword(e.target.value)}
                        placeholder={t.auth.confirmPasswordPlaceholder}
                        className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-rose-800 focus:outline-none"
                        required
                    />
                  </div>
                </div>
            )}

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
              {submitting
                  ? mode === 'login'
                      ? t.auth.submittingSignIn
                      : t.auth.submittingRegister
                  : mode === 'login'
                      ? t.auth.submitSignIn
                      : t.auth.submitRegister}
            </button>
          </form>

          <div className="mt-6 flex items-center justify-between border-t border-slate-100 pt-4 text-[11px] text-slate-400">
          <span className="inline-flex items-center gap-1">
            <Zap className="h-3.5 w-3.5 text-amber-500" /> {t.auth.badgeIdempotent}
          </span>
            <span className="inline-flex items-center gap-1">
            <ShieldCheck className="h-3.5 w-3.5 text-emerald-500" /> {t.auth.badgeSecurity}
          </span>
          </div>
        </div>
      </div>
  );
};