import React from 'react';
import { LogOut, Shield, Award } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useI18n, LanguageSwitcher } from '../i18n/LanguageContext';

export const Navbar: React.FC = () => {
  const { user, logout } = useAuth();
  const { t } = useI18n();

  if (!user) return null;

  const isAdmin = user.role === 'CLUB_ADMIN' || user.role === 'SUPER_ADMIN';

  return (
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-rose-900 text-sm font-extrabold text-white shadow-sm">
              UTM
            </div>
            <div>
              <div className="flex items-center gap-2">
              <span className="text-base font-bold tracking-tight text-slate-900">
                {t.common.appName}
              </span>
                <span
                    className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                        isAdmin
                            ? 'bg-amber-100 text-amber-900'
                            : 'bg-rose-100 text-rose-900'
                    }`}
                >
                {isAdmin && <Shield className="h-3 w-3" />}
                  {isAdmin ? t.common.adminRole : t.common.studentRole}
              </span>
              </div>
              <p className="text-xs text-slate-500">
                {user.fullName} · <span className="font-mono">{user.matricNo}</span>
              </p>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <LanguageSwitcher variant="light" />

            {!isAdmin && (
                <div className="flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-800">
                  <Award className="h-4 w-4 text-emerald-600" />
                  <span>{t.common.creditLabel}:</span>
                  <span className="font-bold">
                {user.creditScore} {t.common.creditsUnit}
              </span>
                </div>
            )}

            <button
                type="button"
                onClick={logout}
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100 transition"
            >
              <LogOut className="h-3.5 w-3.5" />
              {t.common.logout}
            </button>
          </div>
        </div>
      </header>
  );
};