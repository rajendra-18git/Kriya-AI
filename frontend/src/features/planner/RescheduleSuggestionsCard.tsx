import { useCallback, useEffect, useState } from 'react';
import { AlertTriangle, CalendarSync, Check, Pencil, X } from 'lucide-react';
import { phase4Api, type RescheduleSuggestion } from '../../services/phase4Api';
import { formatTimeInZone, isoToLocalTimeInput, localDateTimeToUtcIso } from '../../utils/date';
import { PriorityBadge } from '../../components/Badges';

export function RescheduleSuggestionsCard({
  timeZone,
  onUpdated,
}: {
  timeZone: string;
  onUpdated: () => void;
}) {
  const [items, setItems] = useState<RescheduleSuggestion[]>([]);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editDate, setEditDate] = useState('');
  const [editStart, setEditStart] = useState('');
  const [editEnd, setEditEnd] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      const res = await phase4Api.getRescheduleSuggestions();
      setItems(res);
    } catch {
      // non-fatal on dashboard
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  function startEdit(s: RescheduleSuggestion) {
    setEditingId(s.blockId);
    setEditDate(s.proposedStart.slice(0, 10));
    setEditStart(isoToLocalTimeInput(s.proposedStart, timeZone));
    setEditEnd(isoToLocalTimeInput(s.proposedEnd, timeZone));
    setError(null);
  }

  async function act(
    s: RescheduleSuggestion,
    action: 'ACCEPT' | 'EDIT' | 'REJECT'
  ) {
    setBusyId(s.blockId);
    setError(null);
    try {
      await phase4Api.applyReschedule({
        blockId: s.blockId,
        action,
        newStartTime:
          action === 'ACCEPT'
            ? s.proposedStart
            : action === 'EDIT'
              ? localDateTimeToUtcIso(editDate, editStart, timeZone)
              : undefined,
        newEndTime:
          action === 'ACCEPT'
            ? s.proposedEnd
            : action === 'EDIT'
              ? localDateTimeToUtcIso(editDate, editEnd, timeZone)
              : undefined,
        reason: s.reason,
      });
      setEditingId(null);
      await load();
      onUpdated();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to apply reschedule');
    } finally {
      setBusyId(null);
    }
  }

  if (items.length === 0) return null;

  return (
    <section className="rounded-2xl border border-amber-200 bg-amber-50/50 p-5 dark:border-amber-900/70 dark:bg-amber-950/20">
      <div className="mb-3 flex items-center gap-2">
        <CalendarSync className="h-4 w-4 text-amber-600 dark:text-amber-400" />
        <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
          Smart Rescheduling Suggestions ({items.length})
        </h3>
      </div>

      {error && <p className="mb-3 text-xs text-rose-600 dark:text-rose-400">{error}</p>}

      <div className="space-y-3">
        {items.map((s) => (
          <div
            key={s.blockId}
            className="rounded-xl border border-slate-200 bg-white p-3.5 dark:border-slate-800 dark:bg-slate-900"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="text-sm font-medium text-slate-900 dark:text-slate-100">{s.taskTitle}</p>
              <PriorityBadge priority={s.priority} />
            </div>
            <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">{s.reason}</p>
            <div className="mt-2 flex flex-wrap gap-3 text-xs tabular-nums">
              <span className="text-slate-500 line-through">
                Previous: {s.previousStart.slice(0, 10)} {formatTimeInZone(s.previousStart, timeZone)}–{formatTimeInZone(s.previousEnd, timeZone)}
              </span>
              <span className="font-medium text-indigo-600 dark:text-indigo-400">
                Proposed: {s.proposedStart.slice(0, 10)} {formatTimeInZone(s.proposedStart, timeZone)}–{formatTimeInZone(s.proposedEnd, timeZone)}
              </span>
            </div>

            {s.deadlineConflict && (
              <p className="mt-1.5 flex items-center gap-1.5 text-xs font-medium text-rose-600 dark:text-rose-400">
                <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
                {s.deadlineWarning}
              </p>
            )}

            {editingId === s.blockId ? (
              <div className="mt-3 flex flex-wrap items-center gap-2">
                <input
                  type="date"
                  value={editDate}
                  onChange={(e) => setEditDate(e.target.value)}
                  className="rounded border border-slate-300 px-2 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                />
                <input
                  type="time"
                  value={editStart}
                  onChange={(e) => setEditStart(e.target.value)}
                  className="rounded border border-slate-300 px-2 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                />
                <span className="text-xs text-slate-400">–</span>
                <input
                  type="time"
                  value={editEnd}
                  onChange={(e) => setEditEnd(e.target.value)}
                  className="rounded border border-slate-300 px-2 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                />
                <button
                  type="button"
                  disabled={busyId === s.blockId}
                  onClick={() => act(s, 'EDIT')}
                  className="rounded-lg bg-indigo-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-indigo-700"
                >
                  Save slot
                </button>
                <button
                  type="button"
                  onClick={() => setEditingId(null)}
                  className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs text-slate-600 dark:border-slate-700 dark:text-slate-300"
                >
                  Cancel
                </button>
              </div>
            ) : (
              <div className="mt-3 flex flex-wrap gap-2">
                <button
                  type="button"
                  disabled={busyId === s.blockId}
                  onClick={() => act(s, 'ACCEPT')}
                  className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700"
                >
                  <Check className="h-3.5 w-3.5" />
                  Accept
                </button>
                <button
                  type="button"
                  disabled={busyId === s.blockId}
                  onClick={() => startEdit(s)}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
                >
                  <Pencil className="h-3.5 w-3.5" />
                  Edit
                </button>
                <button
                  type="button"
                  disabled={busyId === s.blockId}
                  onClick={() => act(s, 'REJECT')}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-slate-600 hover:bg-rose-50 hover:text-rose-600 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-300"
                >
                  <X className="h-3.5 w-3.5" />
                  Reject
                </button>
              </div>
            )}
          </div>
        ))}
      </div>
    </section>
  );
}
