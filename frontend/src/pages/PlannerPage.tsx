import { useCallback, useEffect, useState } from 'react';
import { CalendarClock, Check, Coffee, Sparkles } from 'lucide-react';
import type { PlannerResponse, ProposedBlock, UnscheduledTask } from '../types';
import { plannerApi } from '../services/plannerApi';
import { useAuth } from '../context/AuthContext';
import { t } from '../utils/i18n';
import {
  formatDuration,
  formatTimeInZone,
  isoToLocalTimeInput,
  localDateTimeToUtcIso,
  todayIsoDate,
} from '../utils/date';
import { PriorityBadge } from '../components/Badges';
import { CardSkeleton, ErrorBanner } from '../components/Feedback';

interface EditableProposal extends ProposedBlock {
  startHHMM: string;
  endHHMM: string;
}

export function PlannerPage() {
  const { user, language } = useAuth();
  const tz = user?.timezone || 'Asia/Kolkata';
  const [date, setDate] = useState(() => todayIsoDate(tz));
  const [plan, setPlan] = useState<PlannerResponse | null>(null);
  const [proposal, setProposal] = useState<EditableProposal[] | null>(null);
  const [proposalUnscheduled, setProposalUnscheduled] = useState<UnscheduledTask[]>([]);
  const [loading, setLoading] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadPlan = useCallback(async () => {
    setError(null);
    setLoading(true);
    try {
      const res = await plannerApi.getPlan(date);
      setPlan(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load daily plan');
    } finally {
      setLoading(false);
    }
  }, [date]);

  useEffect(() => {
    setProposal(null);
    setProposalUnscheduled([]);
    setSuccessMsg(null);
    loadPlan();
  }, [loadPlan]);

  async function handleGenerate() {
    setError(null);
    setSuccessMsg(null);
    setGenerating(true);
    try {
      const res = await plannerApi.generate(date, false);
      setProposal(
        res.proposedBlocks.map((b) => ({
          ...b,
          startHHMM: isoToLocalTimeInput(b.startTime, res.timezone),
          endHHMM: isoToLocalTimeInput(b.endTime, res.timezone),
        }))
      );
      setProposalUnscheduled(res.unscheduledTasks);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not generate schedule');
    } finally {
      setGenerating(false);
    }
  }

  function updateProposalTime(index: number, field: 'startHHMM' | 'endHHMM', value: string) {
    setProposal((prev) =>
      prev ? prev.map((item, i) => (i === index ? { ...item, [field]: value } : item)) : prev
    );
  }

  async function handleConfirm() {
    if (!proposal || proposal.length === 0) return;
    setError(null);
    setConfirming(true);
    try {
      const blocks = proposal.map((item) => ({
        taskId: item.taskId,
        startTime: localDateTimeToUtcIso(date, item.startHHMM, tz),
        endTime: localDateTimeToUtcIso(date, item.endHHMM, tz),
      }));
      const saved = await plannerApi.confirm(date, blocks, false);
      setPlan(saved);
      setProposal(null);
      setProposalUnscheduled([]);
      setSuccessMsg('Schedule confirmed and saved.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to confirm schedule');
    } finally {
      setConfirming(false);
    }
  }

  const capacity = plan?.totalCapacityMinutes ?? 0;
  const planned = plan?.plannedMinutes ?? 0;
  const pct = capacity > 0 ? Math.min(100, Math.round((planned * 100) / capacity)) : 0;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-center gap-3">
          <input
            type="date"
            aria-label="Planning date"
            value={date}
            onChange={(e) => setDate(e.target.value)}
            className="rounded-lg border border-slate-300 bg-slate-50 px-3 py-2 text-sm font-medium text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          {plan && (
            <span className="inline-flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400">
              <CalendarClock className="h-4 w-4 text-indigo-600 dark:text-indigo-400" />
              {plan.workingHoursStart.slice(0, 5)}–{plan.workingHoursEnd.slice(0, 5)} · {plan.breakMinutes}m breaks ({plan.timezone})
            </span>
          )}
        </div>

        <button
          type="button"
          onClick={handleGenerate}
          disabled={generating}
          className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          <Sparkles className="h-4 w-4" />
          <span>{generating ? 'Generating…' : t(language, 'generateSchedule')}</span>
        </button>
      </div>

      {/* Capacity bar */}
      {plan && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
            <span className="font-medium text-slate-700 dark:text-slate-200">Daily Time Capacity</span>
            <span className="tabular-nums text-slate-500 dark:text-slate-400">
              {formatDuration(planned)} planned / {formatDuration(capacity)} total ({formatDuration(plan.remainingMinutes)} free)
            </span>
          </div>
          <div className="mt-2.5 h-2.5 w-full overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
            <div
              className="h-full rounded-full bg-indigo-600 transition-all duration-300"
              style={{ width: `${pct}%` }}
            />
          </div>
        </div>
      )}

      {error && <ErrorBanner message={error} onRetry={loadPlan} />}

      {successMsg && (
        <div className="flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/40 dark:text-emerald-200">
          <Check className="h-4 w-4" />
          <span>{successMsg}</span>
        </div>
      )}

      {/* Editable Proposed Schedule */}
      {proposal && (
        <section className="rounded-2xl border border-indigo-300 bg-indigo-50/40 p-5 dark:border-indigo-800 dark:bg-indigo-950/20">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                Proposed Schedule (Unsaved Preview)
              </h2>
              <p className="text-xs text-slate-600 dark:text-slate-400">
                Adjust start/end times if needed, then confirm to save. Deterministic Java engine — zero AI credits used.
              </p>
            </div>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setProposal(null)}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
              >
                Discard
              </button>
              <button
                type="button"
                onClick={handleConfirm}
                disabled={confirming || proposal.length === 0}
                className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
              >
                <Check className="h-4 w-4" />
                <span>{confirming ? 'Saving…' : t(language, 'confirmSchedule')}</span>
              </button>
            </div>
          </div>

          <div className="mt-4 space-y-2.5">
            {proposal.map((item, idx) => (
              <div
                key={`${item.taskId}-${idx}`}
                className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white p-3.5 dark:border-slate-800 dark:bg-slate-900"
              >
                <div className="flex flex-wrap items-center gap-2">
                  <input
                    type="time"
                    value={item.startHHMM}
                    disabled={item.existing}
                    onChange={(e) => updateProposalTime(idx, 'startHHMM', e.target.value)}
                    className="rounded-lg border border-slate-200 bg-slate-50 px-2 py-1 text-xs font-medium tabular-nums disabled:opacity-60 dark:border-slate-700 dark:bg-slate-950"
                  />
                  <span className="text-xs text-slate-400">–</span>
                  <input
                    type="time"
                    value={item.endHHMM}
                    disabled={item.existing}
                    onChange={(e) => updateProposalTime(idx, 'endHHMM', e.target.value)}
                    className="rounded-lg border border-slate-200 bg-slate-50 px-2 py-1 text-xs font-medium tabular-nums disabled:opacity-60 dark:border-slate-700 dark:bg-slate-950"
                  />
                  <span className="text-sm font-medium text-slate-900 dark:text-slate-100">{item.taskTitle}</span>
                  {item.existing && (
                    <span className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-medium text-slate-500 dark:bg-slate-800 dark:text-slate-400">
                      Confirmed
                    </span>
                  )}
                </div>
                <PriorityBadge priority={item.priority} />
              </div>
            ))}
          </div>

          {proposalUnscheduled.length > 0 && (
            <div className="mt-4 rounded-xl border border-amber-200 bg-amber-50 p-3.5 dark:border-amber-900/70 dark:bg-amber-950/30">
              <p className="text-xs font-semibold text-amber-800 dark:text-amber-200">
                Could not fit ({proposalUnscheduled.length})
              </p>
              <ul className="mt-1.5 space-y-1 text-xs text-amber-700 dark:text-amber-300">
                {proposalUnscheduled.map((u) => (
                  <li key={u.taskId}>
                    <span className="font-medium">{u.taskTitle}</span> ({formatDuration(u.estimatedDurationMinutes)}) — {u.reason}
                  </li>
                ))}
              </ul>
            </div>
          )}
        </section>
      )}

      {/* Confirmed Schedule + Unscheduled Tasks */}
      {loading ? (
        <CardSkeleton rows={4} />
      ) : plan ? (
        <div className="grid gap-6 lg:grid-cols-3">
          <section className="rounded-2xl border border-slate-200 bg-white p-5 lg:col-span-2 dark:border-slate-800 dark:bg-slate-900">
            <h2 className="mb-4 text-base font-semibold text-slate-900 dark:text-slate-100">
              Confirmed Schedule
            </h2>
            {plan.scheduledBlocks.length === 0 ? (
              <p className="py-8 text-center text-sm text-slate-500 dark:text-slate-400">
                {t(language, 'noSchedule')}
              </p>
            ) : (
              <div className="space-y-2.5">
                {plan.scheduledBlocks.map((block, idx) => {
                  const next = plan.scheduledBlocks[idx + 1];
                  const gap = next
                    ? Math.round((new Date(next.startTime).getTime() - new Date(block.endTime).getTime()) / 60000)
                    : 0;
                  return (
                    <div key={block.id}>
                      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-slate-50/70 p-3.5 dark:border-slate-800 dark:bg-slate-800/40">
                        <div className="flex items-center gap-3">
                          <span className="text-xs font-semibold tabular-nums text-indigo-600 dark:text-indigo-400">
                            {formatTimeInZone(block.startTime, plan.timezone)}–{formatTimeInZone(block.endTime, plan.timezone)}
                          </span>
                          <span className={`text-sm font-medium ${block.taskStatus === 'COMPLETED' ? 'text-slate-400 line-through' : 'text-slate-900 dark:text-slate-100'}`}>
                            {block.taskTitle}
                          </span>
                        </div>
                        <PriorityBadge priority={block.priority} />
                      </div>
                      {gap > 0 && gap <= 30 && (
                        <div className="ml-4 flex items-center gap-1.5 py-1 text-xs text-slate-400">
                          <Coffee className="h-3.5 w-3.5" />
                          <span>{gap}m break</span>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <h2 className="mb-3 text-base font-semibold text-slate-900 dark:text-slate-100">
              Unscheduled Tasks ({plan.unscheduledTasks.length})
            </h2>
            {plan.unscheduledTasks.length === 0 ? (
              <p className="text-xs text-slate-500 dark:text-slate-400">All eligible tasks are scheduled.</p>
            ) : (
              <ul className="space-y-2.5">
                {plan.unscheduledTasks.map((u) => (
                  <li key={u.taskId} className="rounded-xl border border-slate-100 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-800/40">
                    <div className="flex items-center justify-between gap-2">
                      <span className="truncate text-xs font-semibold text-slate-900 dark:text-slate-100">
                        {u.taskTitle}
                      </span>
                      <PriorityBadge priority={u.priority} />
                    </div>
                    <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                      {formatDuration(u.estimatedDurationMinutes)} · {u.reason}
                    </p>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      ) : null}
    </div>
  );
}
