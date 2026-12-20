import React, { useRef, useState } from 'react';
import { AuthProvider, useAuth } from './context/AuthContext';
import { LanguageProvider, useI18n } from './i18n/LanguageContext';
import { Navbar } from './components/Navbar';
import { LoginPage } from './pages/LoginPage';
import { StudentPortalPage } from './pages/StudentPortalPage';
import { AdminDashboardPage } from './pages/AdminDashboardPage';

const MainShell: React.FC = () => {
  const { user, loading } = useAuth();
  const { t } = useI18n();
  const [toast, setToast] = useState<{ msg: string; type: 'success' | 'error' } | null>(null);
  const toastTimerRef = useRef<number | null>(null);

  const notify = (msg: string, type: 'success' | 'error' = 'success') => {
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    setToast({ msg, type });
    toastTimerRef.current = window.setTimeout(() => {
      setToast(null);
      toastTimerRef.current = null;
    }, 4000);
  };

  if (loading) {
    return (
        <div className="flex min-h-screen items-center justify-center text-sm text-slate-500">
          {t.common.loading}
        </div>
    );
  }

  if (!user) {
    return <LoginPage />;
  }

  const isAdmin = user.role === 'CLUB_ADMIN' || user.role === 'SUPER_ADMIN';

  return (
      <div className="min-h-screen bg-slate-50">
        <Navbar />
        {toast && (
            <div className="fixed bottom-5 right-5 z-50 max-w-sm">
              <div
                  className={`rounded-xl px-4 py-3 text-xs font-semibold text-white shadow-lg ${
                      toast.type === 'success' ? 'bg-slate-900' : 'bg-rose-700'
                  }`}
              >
                {toast.msg}
              </div>
            </div>
        )}
        {isAdmin ? <AdminDashboardPage notify={notify} /> : <StudentPortalPage notify={notify} />}
      </div>
  );
};

export default function App() {
  return (
      <LanguageProvider>
        <AuthProvider>
          <MainShell />
        </AuthProvider>
      </LanguageProvider>
  );
}