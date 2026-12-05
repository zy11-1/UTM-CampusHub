import React, { useEffect, useState } from 'react';
import { PlusCircle, QrCode, AlertTriangle, CheckCircle2, RefreshCw, Plus } from 'lucide-react';
import { bookingApi, resourceApi } from '../api/services';
import { BookingItem, ResourceItem } from '../types/api';

interface Props {
  notify: (msg: string, type?: 'success' | 'error') => void;
}

export const AdminDashboardPage: React.FC<Props> = ({ notify }) => {
  const [resources, setResources] = useState<ResourceItem[]>([]);
  const [allBookings, setAllBookings] = useState<BookingItem[]>([]);
  const [qrInput, setQrInput] = useState('');

  // Create resource form state
  const [resourceType, setResourceType] = useState('VENUE');
  const [title, setTitle] = useState('');
  const [location, setLocation] = useState('');
  const [totalQuota, setTotalQuota] = useState(5);
  const [minCredit, setMinCredit] = useState(60);
  const [slotDate, setSlotDate] = useState(() => new Date(Date.now() + 86400000).toISOString().slice(0, 10));
  const [startTime, setStartTime] = useState('10:00');
  const [endTime, setEndTime] = useState('12:00');

  const loadData = async () => {
    try {
      const [resList, bks] = await Promise.all([resourceApi.list(), bookingApi.allBookings()]);
      setResources(resList);
      setAllBookings(bks);
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Failed to load admin data', 'error');
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const handleCreateResource = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await resourceApi.create({
        resourceType,
        title,
        location,
        maxPerUser: 1,
        minCredit,
        attributes: { managedBy: 'UTM Club Admin', autoPrewarmedRedis: true },
        slotDate,
        startTime: `${startTime}:00`,
        endTime: `${endTime}:00`,
        totalQuota
      });
      notify('Resource published & Redis stock counter pre-warmed!', 'success');
      setTitle('');
      setLocation('');
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Failed to publish resource', 'error');
    }
  };

  const handleRestock = async (slotId: number) => {
    try {
      await resourceApi.restockSlot(slotId, 1);
      notify('Added +1 quota! FIFO waitlist auto-promotion triggered if users were waiting.', 'success');
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Restock failed', 'error');
    }
  };

  const handleCheckIn = async (tokenToVerify?: string) => {
    const target = (tokenToVerify || qrInput).trim();
    if (!target) return;
    try {
      const res = await bookingApi.checkInByQr(target);
      notify(`Checked in ${res.userMatricNo} (${res.bookingNo})!`, 'success');
      setQrInput('');
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Check-in failed', 'error');
    }
  };

  const handleNoShow = async (bookingId: number) => {
    try {
      const res = await bookingApi.markNoShow(bookingId);
      notify(`Marked ${res.bookingNo} as NO_SHOW (-15 credit penalty applied)`, 'success');
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Action failed', 'error');
    }
  };

  return (
    <div className="mx-auto max-w-6xl space-y-6 px-4 py-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-bold text-slate-900">Club & Facility Admin Console</h1>
          <p className="text-xs text-slate-500">Manage resources, release waitlist slots, and verify student QR passes</p>
        </div>
        <button
          onClick={loadData}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
        >
          <RefreshCw className="h-3.5 w-3.5" /> Refresh
        </button>
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        {/* Publish Resource Form */}
        <form onSubmit={handleCreateResource} className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
            <PlusCircle className="h-4 w-4 text-rose-800" /> Publish New Resource & Slot
          </h2>

          <div>
            <label className="block text-xs font-medium text-slate-600">Resource Type</label>
            <select
              value={resourceType}
              onChange={(e) => setResourceType(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
            >
              <option value="VENUE">VENUE (Sports / Library)</option>
              <option value="EQUIPMENT">EQUIPMENT (Lab / Camera)</option>
              <option value="EVENT">EVENT (Talk / Workshop)</option>
            </select>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-600">Title</label>
            <input
              type="text"
              placeholder="e.g. N28 Robotics Lab Soldering Station"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
              required
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-600">Location</label>
            <input
              type="text"
              placeholder="e.g. Faculty of Computing, Block N28"
              value={location}
              onChange={(e) => setLocation(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
              required
            />
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="block text-xs font-medium text-slate-600">Total Quota</label>
              <input
                type="number"
                min={1}
                value={totalQuota}
                onChange={(e) => setTotalQuota(Number(e.target.value))}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-600">Min Credit</label>
              <input
                type="number"
                min={0}
                max={100}
                value={minCredit}
                onChange={(e) => setMinCredit(Number(e.target.value))}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-600">Slot Date</label>
            <input
              type="date"
              value={slotDate}
              onChange={(e) => setSlotDate(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
              required
            />
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="block text-xs font-medium text-slate-600">Start Time</label>
              <input
                type="time"
                value={startTime}
                onChange={(e) => setStartTime(e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-600">End Time</label>
              <input
                type="time"
                value={endTime}
                onChange={(e) => setEndTime(e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
          </div>

          <button
            type="submit"
            className="w-full rounded-xl bg-rose-900 py-2.5 text-xs font-semibold text-white hover:bg-rose-800"
          >
            Publish & Warm Redis Cache
          </button>
        </form>

        {/* Slot Inventory & QR Scanner */}
        <div className="space-y-6 lg:col-span-2">
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="mb-3 flex items-center gap-2 text-sm font-bold text-slate-900">
              <QrCode className="h-4 w-4 text-indigo-700" /> QR Check-In Verification
            </h2>
            <div className="flex gap-2">
              <input
                type="text"
                placeholder="Paste student QR token (e.g. QR-9F8A...)"
                value={qrInput}
                onChange={(e) => setQrInput(e.target.value)}
                className="flex-1 rounded-xl border border-slate-300 px-3 py-2 font-mono text-xs"
              />
              <button
                onClick={() => handleCheckIn()}
                className="rounded-xl bg-indigo-700 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-600"
              >
                Verify Check-In
              </button>
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="mb-3 text-sm font-bold text-slate-900">Live Slot Inventories (Release Quota / Trigger Waitlist)</h2>
            <div className="space-y-2">
              {resources.map((res) =>
                res.slots.map((slot) => (
                  <div
                    key={slot.id}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-100 bg-slate-50 px-3.5 py-2.5 text-xs"
                  >
                    <div>
                      <span className="font-bold text-slate-900">{res.title}</span>
                      <p className="text-slate-500">
                        {slot.slotDate} · {slot.startTime.slice(0, 5)}-{slot.endTime.slice(0, 5)}
                      </p>
                    </div>
                    <div className="flex items-center gap-3">
                      <span className="font-mono font-semibold text-slate-700">
                        Quota: {slot.availableQuota}/{slot.totalQuota}
                      </span>
                      <button
                        onClick={() => handleRestock(slot.id)}
                        className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-2.5 py-1.5 font-semibold text-white hover:bg-emerald-500"
                      >
                        <Plus className="h-3.5 w-3.5" /> +1 Release
                      </button>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="mb-3 text-sm font-bold text-slate-900">All Campus Bookings</h2>
            <div className="space-y-2">
              {allBookings.map((bk) => (
                <div
                  key={bk.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-100 px-3.5 py-2.5 text-xs"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-mono font-bold text-slate-700">{bk.bookingNo}</span>
                      <span className="rounded bg-slate-100 px-1.5 py-0.5 font-semibold text-slate-700">
                        {bk.userMatricNo}
                      </span>
                      <span className="font-bold text-indigo-700">{bk.status}</span>
                    </div>
                    <p className="mt-0.5 text-slate-500">
                      {bk.resourceTitle} · QR: <code className="font-mono">{bk.qrToken}</code>
                    </p>
                  </div>

                  {bk.status === 'CONFIRMED' && (
                    <div className="flex items-center gap-2">
                      <button
                        onClick={() => handleCheckIn(bk.qrToken)}
                        className="inline-flex items-center gap-1 rounded-lg bg-emerald-50 px-2.5 py-1 font-semibold text-emerald-700 hover:bg-emerald-100"
                      >
                        <CheckCircle2 className="h-3.5 w-3.5" /> Check-In
                      </button>
                      <button
                        onClick={() => handleNoShow(bk.id)}
                        className="inline-flex items-center gap-1 rounded-lg bg-rose-50 px-2.5 py-1 font-semibold text-rose-700 hover:bg-rose-100"
                      >
                        <AlertTriangle className="h-3.5 w-3.5" /> No-Show (-15)
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
