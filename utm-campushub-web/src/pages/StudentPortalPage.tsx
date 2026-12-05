import React, { useEffect, useState } from 'react';
import { Calendar, Clock, MapPin, QrCode, Ticket, Award, RefreshCw, ListOrdered } from 'lucide-react';
import { bookingApi, creditApi, resourceApi } from '../api/services';
import { useAuth } from '../context/AuthContext';
import { BookingItem, CreditLogItem, ResourceItem, WaitlistItem } from '../types/api';

interface Props {
  notify: (msg: string, type?: 'success' | 'error') => void;
}

export const StudentPortalPage: React.FC<Props> = ({ notify }) => {
  const { refreshProfile } = useAuth();
  const [activeTab, setActiveTab] = useState<'BROWSE' | 'BOOKINGS' | 'CREDITS'>('BROWSE');
  const [filterType, setFilterType] = useState<string>('ALL');
  const [resources, setResources] = useState<ResourceItem[]>([]);
  const [bookings, setBookings] = useState<BookingItem[]>([]);
  const [waitlist, setWaitlist] = useState<WaitlistItem[]>([]);
  const [creditLogs, setCreditLogs] = useState<CreditLogItem[]>([]);
  const [busySlotId, setBusySlotId] = useState<number | null>(null);

  const loadAll = async () => {
    try {
      const [resList, myBk, myWl, logs] = await Promise.all([
        resourceApi.list(filterType),
        bookingApi.myBookings(),
        bookingApi.myWaitlist(),
        creditApi.myLogs()
      ]);
      setResources(resList);
      setBookings(myBk);
      setWaitlist(myWl);
      setCreditLogs(logs);
      await refreshProfile();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Failed to load data', 'error');
    }
  };

  useEffect(() => {
    loadAll();
  }, [filterType]);

  const handleBook = async (slotId: number) => {
    setBusySlotId(slotId);
    try {
      const booking = await bookingApi.create(slotId);
      notify(`Confirmed! Booking No: ${booking.bookingNo}`, 'success');
      await loadAll();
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
      notify('Joined FIFO waitlist! You will be auto-promoted when a slot opens.', 'success');
      await loadAll();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Waitlist failed', 'error');
    } finally {
      setBusySlotId(null);
    }
  };

  const handleCancel = async (bookingId: number) => {
    try {
      await bookingApi.cancel(bookingId);
      notify('Booking cancelled & quota returned to pool', 'success');
      await loadAll();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Cancel failed', 'error');
    }
  };

  return (
    <div className="mx-auto max-w-6xl px-4 py-6">
      {/* Top Tabs */}
      <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
        <div className="flex gap-2 rounded-xl bg-slate-200/70 p-1">
          <button
            onClick={() => setActiveTab('BROWSE')}
            className={`rounded-lg px-4 py-2 text-xs font-semibold transition ${
              activeTab === 'BROWSE' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Explore Campus Resources
          </button>
          <button
            onClick={() => setActiveTab('BOOKINGS')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-4 py-2 text-xs font-semibold transition ${
              activeTab === 'BOOKINGS' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <Ticket className="h-3.5 w-3.5" />
            My Bookings & Waitlist ({bookings.length})
          </button>
          <button
            onClick={() => setActiveTab('CREDITS')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-4 py-2 text-xs font-semibold transition ${
              activeTab === 'CREDITS' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <Award className="h-3.5 w-3.5" />
            Credit Score Ledger
          </button>
        </div>

        <button
          onClick={loadAll}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
        >
          <RefreshCw className="h-3.5 w-3.5" />
          Sync Live State
        </button>
      </div>

      {activeTab === 'BROWSE' && (
        <>
          <div className="mb-5 flex flex-wrap gap-2">
            {['ALL', 'VENUE', 'EQUIPMENT', 'EVENT'].map((type) => (
              <button
                key={type}
                onClick={() => setFilterType(type)}
                className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${
                  filterType === type
                    ? 'bg-rose-900 text-white'
                    : 'border border-slate-200 bg-white text-slate-600 hover:bg-slate-100'
                }`}
              >
                {type}
              </button>
            ))}
          </div>

          <div className="grid gap-4 md:grid-cols-2">
            {resources.map((res) => (
              <div key={res.id} className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div>
                  <div className="mb-2 flex items-center justify-between">
                    <span className="rounded-md bg-indigo-50 px-2.5 py-0.5 text-[11px] font-bold text-indigo-700">
                      {res.resourceType}
                    </span>
                    <span className="text-xs text-slate-500">Min Credit: {res.minCredit}</span>
                  </div>
                  <h3 className="text-base font-bold text-slate-900">{res.title}</h3>
                  <p className="mt-1 flex items-center gap-1 text-xs text-slate-500">
                    <MapPin className="h-3.5 w-3.5" />
                    {res.location}
                  </p>

                  {Object.keys(res.attributes || {}).length > 0 && (
                    <div className="mt-3 flex flex-wrap gap-1.5">
                      {Object.entries(res.attributes).map(([k, v]) => (
                        <span key={k} className="rounded bg-slate-100 px-2 py-0.5 text-[11px] text-slate-600">
                          {k}: <strong>{String(v)}</strong>
                        </span>
                      ))}
                    </div>
                  )}
                </div>

                <div className="mt-4 space-y-2 border-t border-slate-100 pt-3">
                  {res.slots.map((slot) => {
                    const soldOut = slot.availableQuota <= 0;
                    return (
                      <div
                        key={slot.id}
                        className="flex items-center justify-between rounded-xl bg-slate-50 px-3 py-2.5 text-xs"
                      >
                        <div>
                          <div className="flex items-center gap-2 font-semibold text-slate-800">
                            <Calendar className="h-3.5 w-3.5 text-slate-400" />
                            <span>{slot.slotDate}</span>
                            <Clock className="ml-1 h-3.5 w-3.5 text-slate-400" />
                            <span>
                              {slot.startTime.slice(0, 5)} - {slot.endTime.slice(0, 5)}
                            </span>
                          </div>
                          <div className="mt-0.5 text-[11px] text-slate-500">
                            Remaining Quota:{' '}
                            <strong className={soldOut ? 'text-rose-600' : 'text-emerald-700'}>
                              {slot.availableQuota} / {slot.totalQuota}
                            </strong>
                          </div>
                        </div>

                        {soldOut ? (
                          <button
                            disabled={busySlotId === slot.id}
                            onClick={() => handleWaitlist(slot.id)}
                            className="rounded-lg bg-amber-500 px-3 py-1.5 font-semibold text-white hover:bg-amber-600 disabled:opacity-50"
                          >
                            Join Waitlist
                          </button>
                        ) : (
                          <button
                            disabled={busySlotId === slot.id}
                            onClick={() => handleBook(slot.id)}
                            className="rounded-lg bg-rose-900 px-3.5 py-1.5 font-semibold text-white hover:bg-rose-800 disabled:opacity-50"
                          >
                            Book Now
                          </button>
                        )}
                      </div>
                    );
                  })}
                </div>
              </div>
            ))}
          </div>
        </>
      )}

      {activeTab === 'BOOKINGS' && (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-3 lg:col-span-2">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500">My Booking Passes</h2>
            {bookings.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
                No bookings yet. Explore campus resources to reserve a slot.
              </div>
            ) : (
              bookings.map((bk) => (
                <div key={bk.id} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-xs font-bold text-slate-500">{bk.bookingNo}</span>
                        <span
                          className={`rounded-full px-2.5 py-0.5 text-[11px] font-bold ${
                            bk.status === 'CONFIRMED'
                              ? 'bg-emerald-50 text-emerald-700'
                              : bk.status === 'CHECKED_IN'
                              ? 'bg-indigo-50 text-indigo-700'
                              : bk.status === 'NO_SHOW'
                              ? 'bg-rose-50 text-rose-700'
                              : 'bg-slate-100 text-slate-600'
                          }`}
                        >
                          {bk.status}
                        </span>
                      </div>
                      <h3 className="mt-1 font-bold text-slate-900">{bk.resourceTitle}</h3>
                      <p className="text-xs text-slate-500">
                        {bk.slotDate} · {bk.startTime?.slice(0, 5)} - {bk.endTime?.slice(0, 5)} · {bk.resourceLocation}
                      </p>
                    </div>

                    <div className="flex flex-col items-end gap-2">
                      <div className="flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 font-mono text-xs font-semibold text-slate-800">
                        <QrCode className="h-4 w-4 text-rose-800" />
                        {bk.qrToken}
                      </div>
                      {bk.status === 'CONFIRMED' && (
                        <button
                          onClick={() => handleCancel(bk.id)}
                          className="text-xs font-medium text-rose-600 hover:underline"
                        >
                          Cancel Booking
                        </button>
                      )}
                    </div>
                  </div>
                </div>
              ))
            )}
          </div>

          <div className="space-y-3">
            <h2 className="flex items-center gap-1.5 text-sm font-bold uppercase tracking-wider text-slate-500">
              <ListOrdered className="h-4 w-4" /> FIFO Waitlist Queue
            </h2>
            {waitlist.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-6 text-center text-xs text-slate-500">
                Not queued on any waitlist.
              </div>
            ) : (
              waitlist.map((wl) => (
                <div key={wl.id} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
                  <div className="flex items-center justify-between">
                    <span
                      className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${
                        wl.status === 'PROMOTED' ? 'bg-emerald-50 text-emerald-700' : 'bg-amber-50 text-amber-700'
                      }`}
                    >
                      {wl.status}
                    </span>
                    <span className="text-[11px] text-slate-400">#{wl.id}</span>
                  </div>
                  <p className="mt-1.5 text-sm font-bold text-slate-900">{wl.resourceTitle}</p>
                  <p className="text-xs text-slate-500">
                    {wl.slotDate} · {wl.startTime?.slice(0, 5)} - {wl.endTime?.slice(0, 5)}
                  </p>
                </div>
              ))
            )}
          </div>
        </div>
      )}

      {activeTab === 'CREDITS' && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="mb-4 text-base font-bold text-slate-900">Credit Score Audit Trail</h2>
          {creditLogs.length === 0 ? (
            <p className="text-sm text-slate-500">No credit deductions or bonuses recorded yet. Default score is 100.</p>
          ) : (
            <div className="divide-y divide-slate-100">
              {creditLogs.map((log) => (
                <div key={log.id} className="flex items-center justify-between py-3 text-sm">
                  <div>
                    <p className="font-medium text-slate-800">{log.reason}</p>
                    <p className="text-xs text-slate-400">{new Date(log.createdAt).toLocaleString()}</p>
                  </div>
                  <div className="text-right">
                    <span className={`font-bold ${log.delta >= 0 ? 'text-emerald-600' : 'text-rose-600'}`}>
                      {log.delta >= 0 ? `+${log.delta}` : log.delta}
                    </span>
                    <p className="text-xs text-slate-500">Balance: {log.balanceAfter}</p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
