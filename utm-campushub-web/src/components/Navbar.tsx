import React from 'react';
import { ShieldCheck, LogOut, Award, Building2, UserCheck } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export const Navbar: React.FC = () => {
  const { user, logout } = useAuth();
  if (!user) return null;

  const isAdmin = user.role === 'CLUB_ADMIN' || user.role === 'SUPER_ADMIN';

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-3">
        <div className="flex items-center gap-3">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-rose-900 font-bold text-white shadow-sm">
            UTM
          </div>
          <div>
            <div className="flex items-center gap-2">
              <span className="font-bold tracking-tight text-slate-900">CampusHub</span>
              <span className="rounded-full bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-600">
                Spring Boot 3 + Redis Lua
              </span>
            </div>
            <p className="text-xs text-slate-500">Smart Campus Resource & High-Concurrency Scheduling</p>
          </div>
        </div>

        <div className="flex items-center gap-3">
          {!isAdmin && (
            <div
              className={`flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold ${
                user.creditScore >= 80
                  ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                  : user.creditScore >= 60
                  ? 'bg-amber-50 text-amber-700 border border-amber-200'
                  : 'bg-rose-50 text-rose-700 border border-rose-200'
              }`}
            >
              <Award className="h-3.5 w-3.5" />
              Credit: {user.creditScore}/100
            </div>
          )}

          <div className="hidden sm:flex items-center gap-2 rounded-lg bg-slate-100 px-3 py-1.5 text-xs">
            {isAdmin ? (
              <Building2 className="h-3.5 w-3.5 text-rose-800" />
            ) : (
              <UserCheck className="h-3.5 w-3.5 text-indigo-700" />
            )}
            <span className="font-semibold text-slate-800">{user.fullName}</span>
            <span className="text-slate-500">({user.matricNo})</span>
          </div>

          <button
            onClick={logout}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900 transition"
          >
            <LogOut className="h-3.5 w-3.5" />
            Logout
          </button>
        </div>
      </div>
    </header>
  );
};
