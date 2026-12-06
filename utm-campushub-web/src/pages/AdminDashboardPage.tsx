import React, { useEffect, useState } from 'react';
import {
  PlusCircle,
  RefreshCw,
  QrCode,
  CheckCircle2,
  AlertTriangle,
  Layers,
} from 'lucide-react';
import { bookingApi, resourceApi } from '../api/services';
import { BookingItem, ResourceItem } from '../types/api';
import { useI18n } from '../i18n/LanguageContext';

interface Props {
  notify: (msg: string, type?: 'success' | 'error') => void;
}

export const AdminDashboardPage: React.FC<Props> = ({ notify }) => {
  const { t } = useI18n();

  const [resources, setResources] = useState<ResourceItem[]>([]);
  const [bookings, setBookings] = useState<BookingItem[]>([]);
  const [qrInput, setQrInput] = useState('');
  const [creating, setCreating] = useState(false);

  const tomorrow = new Date(Date.now() + 86400000).toISOString().slice(0, 10);

  const [form, setForm] = useState({
    resourceType: 'VENUE',
    title: '',
    location: '',
    slotDate: tomorrow,
    startTime: '14:00',
    endTime: '16:00',
    totalQuota: 4,
    minCredit: 60,
    attrsJson: '{"aircond": true}',
  });

  const loadData = async () => {
    try {
      const [resList, allB] = await Promise.all([
        resourceApi.list(),
        bookingApi.allBookings(),
      ]);
      setResources(resList);
      setBookings(allB);
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Failed to load admin data', 'error');
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const handleCreateResource = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreating(true);
    try {
      const parsedAttrs = form.attrsJson.trim() ? JSON.parse(form.attrsJson) : {};
      await resourceApi.create({
        resourceType: form.resourceType,
        title: form.title.trim(),
        location: form.location.trim(),
        maxPerUser: 1,
        minCredit: Number(form.minCredit),
        attributes: parsedAttrs,
        slotDate: form.slotDate,
        startTime: form.startTime,
        endTime: form.endTime,
        totalQuota: Number(form.totalQuota),
      });
      notify(t.admin.toastCreated, 'success');
      setForm({ ...form, title: '', location: '' });
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Create failed', 'error');
    } finally {
      setCreating(false);
    }
  };

  const handleRestock = async (slotId: number) => {
    try {
      await resourceApi.restockSlot(slotId, 1);
      notify(t.admin.toastRestocked, 'success');
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Restock failed', 'error');
    }
  };

  const handleQrCheckIn = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!qrInput.trim()) return;
    try {
      await bookingApi.checkInByQr(qrInput.trim());
      notify(t.admin.toastCheckedIn, 'success');
      setQrInput('');
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Check-in failed', 'error');
    }
  };

  const handleCheckInRow = async (qrToken: string) => {
    try {
      await bookingApi.checkInByQr(qrToken);
      notify(t.admin.toastCheckedIn, 'success');
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Check-in failed', 'error');
    }
  };

  const handleNoShow = async (bookingId: number) => {
    try {
      await bookingApi.markNoShow(bookingId);
      notify(t.admin.toastNoShow, 'success');
      await loadData();
    } catch (err: unknown) {
      notify(err instanceof Error ? err.message : 'Operation failed', 'error');
    }
  };

  return (
      <main className="mx-auto max-w-7xl space-y-6 px-4 py-6 sm:px-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900">{t.admin.title}</h1>
            <p className="text-xs text-slate-500">{t.admin.subtitle}</p>
          </div>
          <button
              type="button"
              onClick={loadData}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm hover:bg-slate-50"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            {t.common.refresh}
          </button>
        </div>

        <div className="grid gap-6 lg:grid-cols-2">
          {/* Left: Publish New Resource */}
          <form
              onSubmit={handleCreateResource}
              className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
          >
            <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
              <PlusCircle className="h-4 w-4 text-rose-800" />
              {t.admin.createTitle}
            </h2>

            <div className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldType}</label>
                <select
                    value={form.resourceType}
                    onChange={(e) => setForm({ ...form, resourceType: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 px-3 py-2"
                >
                  <option value="VENUE">{t.common.resourceType.VENUE}</option>
                  <option value="EQUIPMENT">{t.common.resourceType.EQUIPMENT}</option>
                  <option value="EVENT">{t.common.resourceType.EVENT}</option>
                  <option value="CARPOOL">{t.common.resourceType.CARPOOL}</option>
                </select>
              </div>
              <div>
                <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldDate}</label>
                <input
                    type="date"
                    value={form.slotDate}
                    onChange={(e) => setForm({ ...form, slotDate: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 px-3 py-2"
                    required
                />
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldTitle}</label>
                <input
                    type="text"
                    value={form.title}
                    onChange={(e) => setForm({ ...form, title: e.target.value })}
                    placeholder="e.g. N28 Robotics Lab Bench"
                    className="w-full rounded-xl border border-slate-300 px-3 py-2"
                    required
                />
              </div>
              <div>
                <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldLocation}</label>
                <input
                    type="text"
                    value={form.location}
                    onChange={(e) => setForm({ ...form, location: e.target.value })}
                    placeholder="e.g. Faculty of Computing, Skudai"
                    className="w-full rounded-xl border border-slate-300 px-3 py-2"
                    required
                />
              </div>
            </div>

            <div className="grid grid-cols-4 gap-2 text-xs">
              <div>
                <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldStart}</label>
                <input
                    type="time"
                    value={form.startTime}
                    onChange={(e) => setForm({ ...form, startTime: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 px-2.5 py-2"
                    required
                />
              </div>
              <div>
                <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldEnd}</label>
                <input
                    type="time"
                    value={form.endTime}
                    onChange={(e) => setForm({ ...form, endTime: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 px-2.5 py-2"
                    required
                />
              </div>
              <div>
                <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldQuota}</label>
                <input
                    type="number"
                    min={1}
                    value={form.totalQuota}
                    onChange={(e) => setForm({ ...form, totalQuota: Number(e.target.value) })}
                    className="w-full rounded-xl border border-slate-300 px-2.5 py-2"
                    required
                />
              </div>
              <div>
                <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldMinCredit}</label>
                <input
                    type="number"
                    min={0}
                    max={100}
                    value={form.minCredit}
                    onChange={(e) => setForm({ ...form, minCredit: Number(e.target.value) })}
                    className="w-full rounded-xl border border-slate-300 px-2.5 py-2"
                    required
                />
              </div>
            </div>

            <div className="text-xs">
              <label className="mb-1 block font-semibold text-slate-600">{t.admin.fieldAttrs}</label>
              <input
                  type="text"
                  value={form.attrsJson}
                  onChange={(e) => setForm({ ...form, attrsJson: e.target.value })}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 font-mono text-xs"
              />
            </div>

            <button
                type="submit"
                disabled={creating}
                className="w-full rounded-xl bg-rose-900 py-2.5 text-xs font-semibold text-white shadow hover:bg-rose-800 disabled:opacity-50"
            >
              {creating ? t.admin.creating : t.admin.btnCreate}
            </button>
          </form>

          {/* Right: Live Inventories + QR Check-in */}
          <div className="space-y-5">
            <form
                onSubmit={handleQrCheckIn}
                className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
            >
              <h2 className="mb-3 flex items-center gap-2 text-sm font-bold text-slate-900">
                <QrCode className="h-4 w-4 text-emerald-700" />
                {t.admin.qrTitle}
              </h2>
              <div className="flex gap-2">
                <input
                    type="text"
                    value={qrInput}
                    onChange={(e) => setQrInput(e.target.value)}
                    placeholder={t.admin.qrPlaceholder}
                    className="flex-1 rounded-xl border border-slate-300 px-3 py-2 font-mono text-xs"
                />
                <button
                    type="submit"
                    className="rounded-xl bg-emerald-700 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-600"
                >
                  {t.admin.btnVerifyQr}
                </button>
              </div>
            </form>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <Layers className="h-4 w-4 text-rose-800" />
                {t.admin.inventoryTitle}
              </h2>
              <p className="mb-3 mt-0.5 text-[11px] text-slate-500">{t.admin.inventoryHint}</p>
              <div className="max-h-60 space-y-2 overflow-y-auto pr-1">
                {resources.map((res) =>
                    res.slots.map((slot) => (
                        <div
                            key={slot.id}
                            className="flex items-center justify-between gap-2 rounded-xl bg-slate-50 px-3 py-2 text-xs"
                        >
                          <div>
                            <p className="font-bold text-slate-800">{res.title}</p>
                            <p className="text-[11px] text-slate-500">
                              {slot.slotDate} · {slot.startTime.slice(0, 5)}-{slot.endTime.slice(0, 5)} ·{' '}
                              <strong className="text-rose-900">
                                {slot.availableQuota}/{slot.totalQuota}
                              </strong>
                            </p>
                          </div>
                          <button
                              type="button"
                              onClick={() => handleRestock(slot.id)}
                              className="rounded-lg bg-slate-900 px-2.5 py-1.5 text-[11px] font-semibold text-white hover:bg-slate-700"
                          >
                            {t.admin.btnRestock}
                          </button>
                        </div>
                    ))
                )}
              </div>
            </div>
          </div>
        </div>

        {/* Bottom: All Campus Bookings Table */}
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="mb-4 text-sm font-bold text-slate-900">{t.admin.bookingsTitle}</h2>
          {bookings.length === 0 ? (
              <p className="py-6 text-center text-xs text-slate-500">{t.admin.noBookings}</p>
          ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead>
                  <tr className="border-b border-slate-200 text-slate-500">
                    <th className="py-2.5 font-semibold">{t.admin.colBookingNo}</th>
                    <th className="py-2.5 font-semibold">{t.admin.colStudent}</th>
                    <th className="py-2.5 font-semibold">{t.admin.colResource}</th>
                    <th className="py-2.5 font-semibold">{t.admin.colSlot}</th>
                    <th className="py-2.5 font-semibold">{t.admin.colStatus}</th>
                    <th className="py-2.5 font-semibold">{t.admin.colActions}</th>
                  </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                  {bookings.map((b) => (
                      <tr key={b.id}>
                        <td className="py-3 font-mono font-semibold text-slate-700">{b.bookingNo}</td>
                        <td className="py-3 font-mono font-bold text-slate-900">{b.userMatricNo}</td>
                        <td className="py-3 font-medium text-slate-800">{b.resourceTitle}</td>
                        <td className="py-3 text-slate-500">
                          {b.slotDate} {b.startTime.slice(0, 5)}-{b.endTime.slice(0, 5)}
                        </td>
                        <td className="py-3">
                      <span
                          className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                              b.status === 'CONFIRMED'
                                  ? 'bg-emerald-100 text-emerald-800'
                                  : b.status === 'CHECKED_IN'
                                      ? 'bg-blue-100 text-blue-800'
                                      : b.status === 'NO_SHOW'
                                          ? 'bg-rose-100 text-rose-800'
                                          : 'bg-slate-100 text-slate-600'
                          }`}
                      >
                        {t.common.status[b.status]}
                      </span>
                        </td>
                        <td className="py-3">
                          {b.status === 'CONFIRMED' && (
                              <div className="flex gap-2">
                                <button
                                    type="button"
                                    onClick={() => handleCheckInRow(b.qrToken)}
                                    className="inline-flex items-center gap-1 rounded-lg bg-emerald-50 px-2.5 py-1 text-[11px] font-semibold text-emerald-700 hover:bg-emerald-100"
                                >
                                  <CheckCircle2 className="h-3 w-3" />
                                  {t.admin.btnCheckIn}
                                </button>
                                <button
                                    type="button"
                                    onClick={() => handleNoShow(b.id)}
                                    className="inline-flex items-center gap-1 rounded-lg bg-rose-50 px-2.5 py-1 text-[11px] font-semibold text-rose-700 hover:bg-rose-100"
                                >
                                  <AlertTriangle className="h-3 w-3" />
                                  {t.admin.btnNoShow}
                                </button>
                              </div>
                          )}
                        </td>
                      </tr>
                  ))}
                  </tbody>
                </table>
              </div>
          )}
        </div>
      </main>
  );
};