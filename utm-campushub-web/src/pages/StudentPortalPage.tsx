import React, { useEffect, useMemo, useState } from 'react';
import {
  Calendar,
  Clock,
  MapPin,
  QrCode,
  RefreshCw,
  CheckCircle2,
  XCircle,
  Users,
  History,
  Sparkles,
  Search,
} from 'lucide-react';
import { bookingApi, creditApi, resourceApi } from '../api/services';
import { BookingItem, CreditLogItem, ResourceItem, WaitlistItem } from '../types/api';
import { useAuth } from '../context/AuthContext';
import { useI18n } from '../i18n/LanguageContext';

interface Props {
  notify: (msg: string, type?: 'success' | 'error') => void;
}

export const StudentPortalPage: React.FC<Props> = ({ notify }) => {
  const { user, refreshProfile } = useAuth();
  const { t } = useI18n();

  const [activeTab, setActiveTab] = useState<'browse' | 'bookings' | 'credits'>('browse');
  const [selectedType, setSelectedType] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState<string>('');

  const [resources, setResources] = useState<ResourceItem[]>([]);
  const [bookings, setBookings] = useState<BookingItem[]>([]);
  const [waitlist, setWaitlist] = useState<WaitlistItem[]>([]);
  const [creditLogs, setCreditLogs] = useState<CreditLogItem[]>([]);
  const [busySlotId, setBusySlotId] = useState<number | null>(null);
  const [busyBookingId, setBusyBookingId] = useState<number | null>(null);

  const loadResources = async (type = selectedType) => {
    try {
      const resList = await resourceApi.list(type);
      setResources(resList);
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Failed to load resources', 'error');
    }
  };

  const loadUserActivity = async () => {
    try {
      const [myB, myW, myC] = await Promise.all([
        bookingApi.myBookings(),
        bookingApi.myWaitlist(),
        creditApi.myLogs(),
      ]);
      setBookings(myB);
      setWaitlist(myW);
      setCreditLogs(myC);
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Failed to load data', 'error');
    }
  };

  const loadAll = async () => {
    await Promise.all([loadResources(selectedType), loadUserActivity()]);
  };

  useEffect(() => {
    loadUserActivity();
  }, []);

  useEffect(() => {
    loadResources(selectedType);
  }, [selectedType]);

  const filteredResources = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return resources;
    return resources.filter(
      (r) => r.title.toLowerCase().includes(q) || r.location.toLowerCase().includes(q)
    );
  }, [resources, searchQuery]);

  const handleBook = async (slotId: number) => {
    setBusySlotId(slotId);
    try {
      await bookingApi.create(slotId);
      notify(t.student.toastBooked, 'success');
      await Promise.all([loadAll(), refreshProfile()]);
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Booking failed', 'error');
    } finally {
      setBusySlotId(null);
    }
  };

  const handleWaitlist = async (slotId: number) => {
    setBusySlotId(slotId);
    try {
      await bookingApi.joinWaitlist(slotId);
      notify(t.student.toastWaitlisted, 'success');
      await loadAll();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Waitlist failed', 'error');
    } finally {
      setBusySlotId(null);
    }
  };

  const handleCancel = async (bookingId: number) => {
    setBusyBookingId(bookingId);
    try {
      await bookingApi.cancel(bookingId);
      notify(t.student.toastCancelled, 'success');
      await Promise.all([loadAll(), refreshProfile()]);
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Cancel failed', 'error');
    } finally {
      setBusyBookingId(null);
    }
  };

  const categories = ['ALL', 'VENUE', 'EQUIPMENT', 'EVENT', 'CARPOOL'] as const;

  return (
      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
        {/* Top Navigation Tabs */}
        <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap gap-2 rounded-2xl border border-slate-200 bg-white p-1.5 shadow-sm">
            <button
                type="button"
                onClick={() => setActiveTab('browse')}
                className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold transition ${
                    activeTab === 'browse' ? 'bg-rose-900 text-white shadow-sm' : 'text-slate-600 hover:bg-slate-100'
                }`}
            >
              <Sparkles className="h-3.5 w-3.5" />
              {t.student.tabBrowse}
            </button>
            <button
                type="button"
                onClick={() => setActiveTab('bookings')}
                className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold transition ${
                    activeTab === 'bookings' ? 'bg-rose-900 text-white shadow-sm' : 'text-slate-600 hover:bg-slate-100'
                }`}
            >
              <QrCode className="h-3.5 w-3.5" />
              {t.student.tabBookings} ({bookings.length + waitlist.length})
            </button>
            <button
                type="button"
                onClick={() => setActiveTab('credits')}
                className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold transition ${
                    activeTab === 'credits' ? 'bg-rose-900 text-white shadow-sm' : 'text-slate-600 hover:bg-slate-100'
                }`}
            >
              <History className="h-3.5 w-3.5" />
              {t.student.tabCredits}
            </button>
          </div>

          <button
              type="button"
              onClick={loadAll}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm hover:bg-slate-50"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            {t.common.refresh}
          </button>
        </div>

        {/* TAB 1: Browse Campus Resources */}
        {activeTab === 'browse' && (
            <div>
              <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
                <div className="flex flex-wrap gap-2">
                  {categories.map((cat) => (
                      <button
                          key={cat}
                          type="button"
                          onClick={() => setSelectedType(cat)}
                          className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${
                              selectedType === cat
                                  ? 'bg-slate-900 text-white'
                                  : 'border border-slate-200 bg-white text-slate-600 hover:bg-slate-100'
                          }`}
                      >
                        {cat === 'ALL' ? t.common.all : t.common.resourceType[cat]}
                      </button>
                  ))}
                </div>
                <div className="relative w-full sm:w-64">
                  <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-slate-400" />
                  <input
                      type="text"
                      value={searchQuery}
                      onChange={(e) => setSearchQuery(e.target.value)}
                      placeholder="Search title or location..."
                      className="w-full rounded-xl border border-slate-200 bg-white py-1.5 pl-8 pr-3 text-xs text-slate-700 placeholder:text-slate-400 focus:border-rose-800 focus:outline-none"
                  />
                </div>
              </div>

              {filteredResources.length === 0 ? (
                  <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center text-sm text-slate-500">
                    {t.student.noResources}
                  </div>
              ) : (
                  <div className="grid gap-5 md:grid-cols-2">
                    {filteredResources.map((res) => {
                      const lowCredit = (user?.creditScore ?? 100) < res.minCredit;
                      return (
                          <div
                              key={res.id}
                              className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:shadow-md"
                          >
                            <div>
                              <div className="mb-2 flex items-center justify-between gap-2">
                        <span className="rounded-lg bg-rose-50 px-2.5 py-1 text-[11px] font-bold text-rose-900">
                          {t.common.resourceType[res.resourceType]}
                        </span>
                                <span className="text-[11px] font-medium text-slate-500">
                          {t.student.minCreditReq}: <strong>{res.minCredit}</strong> · {t.student.maxPerUser}:{' '}
                                  <strong>{res.maxPerUser}</strong>
                        </span>
                              </div>

                              <h3 className="text-base font-bold text-slate-900">{res.title}</h3>
                              <p className="mt-1 flex items-center gap-1.5 text-xs text-slate-500">
                                <MapPin className="h-3.5 w-3.5 text-slate-400" />
                                {res.location}
                              </p>

                              {Object.keys(res.attributes || {}).length > 0 && (
                                  <div className="mt-3 flex flex-wrap gap-1.5">
                                    {Object.entries(res.attributes).map(([k, v]) => (
                                        <span
                                            key={k}
                                            className="rounded-md bg-slate-100 px-2 py-0.5 text-[11px] text-slate-600"
                                        >
                              {k}: {String(v)}
                            </span>
                                    ))}
                                  </div>
                              )}
                            </div>

                            <div className="mt-4 space-y-2.5 border-t border-slate-100 pt-4">
                              {res.slots.map((slot) => {
                                const isFull = slot.availableQuota <= 0;
                                const isBusy = busySlotId === slot.id;
                                return (
                                    <div
                                        key={slot.id}
                                        className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-slate-50 px-3.5 py-2.5"
                                    >
                                      <div className="space-y-0.5 text-xs">
                                        <div className="flex items-center gap-2 font-semibold text-slate-800">
                                          <Calendar className="h-3.5 w-3.5 text-rose-800" />
                                          {slot.slotDate}
                                          <Clock className="ml-1 h-3.5 w-3.5 text-slate-400" />
                                          {slot.startTime.slice(0, 5)} - {slot.endTime.slice(0, 5)}
                                        </div>
                                        <div className="text-[11px]">
                                          {isFull ? (
                                              <span className="font-semibold text-amber-700">{t.student.fullQuota}</span>
                                          ) : (
                                              <span className="font-semibold text-emerald-700">
                                    {slot.availableQuota} / {slot.totalQuota} {t.student.quotaLeft}
                                  </span>
                                          )}
                                        </div>
                                      </div>

                                      {lowCredit ? (
                                          <span className="rounded-lg bg-rose-100 px-3 py-1.5 text-xs font-semibold text-rose-800">
                                {t.student.creditTooLow}
                              </span>
                                      ) : isFull ? (
                                          <button
                                              type="button"
                                              disabled={isBusy}
                                              onClick={() => handleWaitlist(slot.id)}
                                              className="rounded-xl bg-amber-600 px-3.5 py-1.5 text-xs font-semibold text-white shadow-sm hover:bg-amber-500 disabled:opacity-50"
                                          >
                                            {isBusy ? t.student.joining : t.student.joinWaitlist}
                                          </button>
                                      ) : (
                                          <button
                                              type="button"
                                              disabled={isBusy}
                                              onClick={() => handleBook(slot.id)}
                                              className="rounded-xl bg-rose-900 px-3.5 py-1.5 text-xs font-semibold text-white shadow-sm hover:bg-rose-800 disabled:opacity-50"
                                          >
                                            {isBusy ? t.student.booking : t.student.bookNow}
                                          </button>
                                      )}
                                    </div>
                                );
                              })}
                            </div>
                          </div>
                      );
                    })}
                  </div>
              )}
            </div>
        )}

        {/* TAB 2: My Bookings & Waitlist */}
        {activeTab === 'bookings' && (
            <div className="grid gap-6 lg:grid-cols-3">
              <div className="space-y-3 lg:col-span-2">
                <h2 className="text-sm font-bold uppercase tracking-wider text-slate-700">
                  {t.student.myBookingsTitle}
                </h2>
                {bookings.length === 0 ? (
                    <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-xs text-slate-500">
                      {t.student.noBookings}
                    </div>
                ) : (
                    bookings.map((b) => (
                        <div
                            key={b.id}
                            className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"
                        >
                          <div className="space-y-1">
                            <div className="flex items-center gap-2">
                              <span className="font-mono text-xs font-bold text-slate-500">{b.bookingNo}</span>
                              <span
                                  className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                                      b.status === 'CONFIRMED'
                                          ? 'bg-emerald-100 text-emerald-800'
                                          : b.status === 'CHECKED_IN'
                                              ? 'bg-blue-100 text-blue-800'
                                              : 'bg-slate-100 text-slate-600'
                                  }`}
                              >
                        {t.common.status[b.status]}
                      </span>
                            </div>
                            <h3 className="text-sm font-bold text-slate-900">{b.resourceTitle}</h3>
                            <p className="text-xs text-slate-500">
                              {b.slotDate} · {b.startTime.slice(0, 5)} - {b.endTime.slice(0, 5)} · {b.resourceLocation}
                            </p>
                            <div className="pt-1 font-mono text-[11px] text-rose-900">
                              {t.student.qrTokenLabel}: <strong>{b.qrToken}</strong>
                            </div>
                          </div>

                          {b.status === 'CONFIRMED' && (
                              <button
                                  type="button"
                                  disabled={busyBookingId === b.id}
                                  onClick={() => handleCancel(b.id)}
                                  className="inline-flex items-center gap-1 rounded-xl border border-rose-200 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-50"
                              >
                                <XCircle className="h-3.5 w-3.5" />
                                {b.id === busyBookingId ? t.common.loading : t.student.cancelBooking}
                              </button>
                          )}
                        </div>
                    ))
                )}
              </div>

              <div className="space-y-3">
                <h2 className="text-sm font-bold uppercase tracking-wider text-slate-700">
                  {t.student.myWaitlistTitle}
                </h2>
                <p className="text-xs text-slate-500">{t.student.waitlistHint}</p>
                {waitlist.length === 0 ? (
                    <div className="rounded-2xl border border-slate-200 bg-white p-6 text-center text-xs text-slate-500">
                      {t.student.noWaitlist}
                    </div>
                ) : (
                    waitlist.map((w) => (
                        <div
                            key={w.id}
                            className="rounded-2xl border border-amber-200 bg-amber-50/60 p-4 text-xs"
                        >
                          <div className="flex items-center justify-between">
                    <span className="inline-flex items-center gap-1 font-bold text-amber-900">
                      <Users className="h-3.5 w-3.5" />
                      {t.common.status[w.status]}
                    </span>
                            <span className="text-[11px] text-slate-500">{w.slotDate}</span>
                          </div>
                          <p className="mt-1.5 font-bold text-slate-900">{w.resourceTitle}</p>
                          <p className="mt-0.5 text-slate-600">
                            {w.startTime.slice(0, 5)} - {w.endTime.slice(0, 5)}
                          </p>
                        </div>
                    ))
                )}
              </div>
            </div>
        )}

        {/* TAB 3: Credit Score Ledger */}
        {activeTab === 'credits' && (
            <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="text-base font-bold text-slate-900">{t.student.creditLedgerTitle}</h2>
                  <p className="text-xs text-slate-500">{t.student.creditLedgerDesc}</p>
                </div>
                <div className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-50 px-3.5 py-2 text-xs font-bold text-emerald-800">
                  <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                  {t.common.creditLabel}: {user?.creditScore ?? 100} {t.common.creditsUnit}
                </div>
              </div>

              {creditLogs.length === 0 ? (
                  <p className="py-8 text-center text-xs text-slate-500">{t.student.noCreditLogs}</p>
              ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead>
                      <tr className="border-b border-slate-200 text-slate-500">
                        <th className="py-2.5 font-semibold">{t.student.colReason}</th>
                        <th className="py-2.5 font-semibold">{t.student.colChange}</th>
                        <th className="py-2.5 font-semibold">{t.student.colBalance}</th>
                        <th className="py-2.5 font-semibold">{t.student.colTime}</th>
                      </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                      {creditLogs.map((log) => (
                          <tr key={log.id}>
                            <td className="py-3 font-medium text-slate-800">{log.reason}</td>
                            <td
                                className={`py-3 font-bold ${
                                    log.delta >= 0 ? 'text-emerald-600' : 'text-rose-600'
                                }`}
                            >
                              {log.delta >= 0 ? `+${log.delta}` : log.delta}
                            </td>
                            <td className="py-3 font-mono font-semibold text-slate-700">
                              {log.balanceAfter}
                            </td>
                            <td className="py-3 text-slate-400">
                              {new Date(log.createdAt).toLocaleString()}
                            </td>
                          </tr>
                      ))}
                      </tbody>
                    </table>
                  </div>
              )}
            </div>
        )}
      </main>
  );
};