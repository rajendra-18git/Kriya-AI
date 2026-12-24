import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, Pause, Play, Square, Timer, Zap } from 'lucide-react';
import {
  phase4Api,
  type FocusRecommendation,
  type FocusSession,
} from '../services/phase4Api';
import { PriorityBadge } from '../components/Badges';
import { CardSkeleton, ErrorBanner } from '../components/Feedback';
import { formatDuration } from '../utils/date';

function computeElapsedSeconds(session: FocusSession): number {
  if (session.status !== 'ACTIVE' || !session.lastResumedAt) {
    return session.actualFocusSeconds;
  }
  const serverOffsetMs = Date.now() - new Date(session.serverNow).getTime();
  const nowAdjusted = Date.now() - serverOffsetMs;
  const resumedMs = new Date(session.lastResumedAt).getTime();
  const deltaSec = Math.max(0, Math.floor((nowAdjusted - resumedMs) / 1000));
  return session.actualFocusSeconds + deltaSec;
}

function formatClock(totalSeconds: number): string {
  const clamped = Math.max(0, totalSeconds);
  const mins = Math.floor(clamped / 60);
  const secs = clamped % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

export function FocusPage() {
  const [session, setSession] = useState<FocusSession | null>(null);
  const [recommendation, setRecommendation] = useState<FocusRecommendation | null>(null);
  const [plannedMinutes, setPlannedMinutes] = useState(25);
  const [elapsedSeconds, setElapsedSeconds] = useState(0);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [finishPromptOpen, setFinishPromptOpen] = useState(false);

  const loadState = useCallback(async () => {
    setError(null);
    setLoading(true);
    try {
      const [active, rec] = await Promise.all([
        phase4Api.getActiveFocusSession().catch(() => undefined),
        phase4Api.getFocusRecommendation().catch(() => undefined),
      ]);
      if (active) {
        setSession(active);
        setElapsedSeconds(active.actualFocusSeconds);
      } else {
        setSession(null);
        setElapsedSeconds(0);
      }
      setRecommendation(rec ?? null);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load focus workspace');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadState();
  }, [loadState]);

  // Timestamp-based countdown so inactive tabs stay accurate
  useEffect(() => {
    if (!session || session.status !== 'ACTIVE') return;
    setElapsedSeconds(computeElapsedSeconds(session));
    const id = window.setInterval(() => {
      setElapsedSeconds(computeElapsedSeconds(session));
    }, 500);
    return () => window.clearInterval(id);
  }, [session]);

  async function startSession(minutes: number) {
    if (!recommendation || busy) return;
    setBusy(true);
    setError(null);
    try {
      const created = await phase4Api.startFocus(recommendation.taskId, minutes);
      setSession(created);
      setElapsedSeconds(created.actualFocusSeconds);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to start focus session');
    } finally {
      setBusy(false);
    }
  }

  async function handlePause() {
    if (!session || busy) return;
    setBusy(true);
    try {
      const updated = await phase4Api.pauseFocus(session.id);
      setSession(updated);
      setElapsedSeconds(updated.actualFocusSeconds);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to pause session');
    } finally {
      setBusy(false);
    }
  }

  async function handleResume() {
    if (!session || busy) return;
    setBusy(true);
    try {
      const updated = await phase4Api.resumeFocus(session.id);
      setSession(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to resume session');
    } finally {
      setBusy(false);
    }
  }

  async function handleConfirmFinish(markTaskCompleted: boolean) {
    if (!session || busy) return;
    setBusy(true);
    setFinishPromptOpen(false);
    try {
      await phase4Api.finishFocus(session.id, markTaskCompleted);
      await loadState();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to finish session');
    } finally {
      setBusy(false);
    }
  }

  if (loading) {
    return <CardSkeleton rows={3} />;
  }

  if (session) {
    const plannedTotalSec = session.plannedDurationMinutes * 60;
    const remainingSec = Math.max(0, plannedTotalSec - elapsedSeconds);
    const pct = plannedTotalSec > 0 ? Math.min(100, (elapsedSeconds * 100) / plannedTotalSec) : 0;

    return (
      <div className="mx-auto max-w-xl space-y-5">
        {error && <ErrorBanner message={error} />}
        <div className="rounded-3xl border border-slate-200 bg-white p-8 text-center shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-center gap-2">
            <PriorityBadge priority={session.priority} />
            <span className="text-xs font-medium text-slate-500 dark:text-slate-400">
              {session.status === 'PAUSED' ? 'Paused' : 'In focus'}
            </span>
          </div>

          <h2 className="mt-4 text-2xl font-semibold text-slate-900 dark:text-slate-100">
            {session.taskTitle}
          </h2>

          {session.firstIncompleteSubtask && (
            <p className="mt-2 text-sm text-indigo-600 dark:text-indigo-400">
              First step: {session.firstIncompleteSubtask}
            </p>
          )}

          <div className="my-8">
            <p className="text-6xl font-semibold tracking-tight tabular-nums text-slate-900 dark:text-slate-100">
              {formatClock(remainingSec)}
            </p>
            <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">
              Focused: {formatClock(elapsedSeconds)} · Estimated remaining: {formatDuration(session.remainingTaskDurationMinutes)}
            </p>
            <div className="mx-auto mt-4 h-2 max-w-xs overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
              <div
                className="h-full rounded-full bg-indigo-600 transition-all duration-300"
                style={{ width: `${pct}%` }}
              />
            </div>
          </div>

          <div className="flex flex-wrap justify-center gap-3">
            {session.status === 'ACTIVE' ? (
              <button
                type="button"
                onClick={handlePause}
                disabled={busy}
                className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-5 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
              >
                <Pause className="h-4 w-4" />
                Pause
              </button>
            ) : (
              <button
                type="button"
                onClick={handleResume}
                disabled={busy}
                className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                <Play className="h-4 w-4" />
                Resume
              </button>
            )}

            <button
              type="button"
              onClick={() => setFinishPromptOpen(true)}
              disabled={busy}
              className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700"
            >
              <Square className="h-4 w-4" />
              Finish
            </button>
          </div>
        </div>

        {finishPromptOpen && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/50 p-4 backdrop-blur-xs">
            <div className="w-full max-w-sm rounded-2xl border border-slate-200 bg-white p-6 shadow-xl dark:border-slate-800 dark:bg-slate-900">
              <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                How did it go?
              </h3>
              <p className="mt-2 text-sm text-slate-600 dark:text-slate-400">
                Is “{session.taskTitle}” finished, or does it still need more work?
              </p>
              <div className="mt-5 flex flex-col gap-2">
                <button
                  type="button"
                  onClick={() => handleConfirmFinish(true)}
                  className="inline-flex items-center justify-center gap-2 rounded-lg bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700"
                >
                  <CheckCircle2 className="h-4 w-4" />
                  Task is complete
                </button>
                <button
                  type="button"
                  onClick={() => handleConfirmFinish(false)}
                  className="rounded-lg border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
                >
                  Needs more work (keep open)
                </button>
                <button
                  type="button"
                  onClick={() => setFinishPromptOpen(false)}
                  className="py-1.5 text-xs text-slate-500 hover:text-slate-700 dark:text-slate-400"
                >
                  Back to timer
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-xl space-y-5">
      {error && <ErrorBanner message={error} onRetry={loadState} />}

      {!recommendation ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center dark:border-slate-800 dark:bg-slate-900">
          <Timer className="mx-auto h-10 w-10 text-indigo-500" />
          <h2 className="mt-4 text-lg font-semibold text-slate-900 dark:text-slate-100">
            No pending tasks to focus on
          </h2>
          <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
            Add a task from Dashboard or My Tasks to start a calm, distraction-free session.
          </p>
        </div>
      ) : (
        <div className="rounded-3xl border border-slate-200 bg-white p-8 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-medium uppercase tracking-wide text-indigo-600 dark:text-indigo-400">
              Recommended Next Task
            </span>
            <PriorityBadge priority={recommendation.priority} />
          </div>

          <h2 className="mt-3 text-2xl font-semibold text-slate-900 dark:text-slate-100">
            {recommendation.title}
          </h2>
          <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">{recommendation.reason}</p>

          {recommendation.firstIncompleteSubtask && (
            <div className="mt-4 rounded-xl border border-indigo-100 bg-indigo-50/60 px-4 py-3 text-sm text-indigo-900 dark:border-indigo-900/60 dark:bg-indigo-950/30 dark:text-indigo-200">
              <span className="font-medium">First actionable step:</span> {recommendation.firstIncompleteSubtask}
            </div>
          )}

          <div className="mt-6 flex flex-wrap items-center gap-3">
            <label className="text-xs font-medium text-slate-600 dark:text-slate-400">
              Session length (min)
              <select
                value={plannedMinutes}
                onChange={(e) => setPlannedMinutes(Number(e.target.value))}
                className="ml-2 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              >
                <option value={15}>15 min</option>
                <option value={25}>25 min</option>
                <option value={45}>45 min</option>
                <option value={60}>60 min</option>
              </select>
            </label>
            <span className="text-xs text-slate-500 dark:text-slate-400">
              Estimated remaining: {formatDuration(recommendation.remainingDurationMinutes)}
            </span>
          </div>

          <div className="mt-6 flex flex-wrap gap-3">
            <button
              type="button"
              onClick={() => startSession(plannedMinutes)}
              disabled={busy}
              className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              <Play className="h-4 w-4" />
              Start Focus
            </button>
            <button
              type="button"
              onClick={() => startSession(10)}
              disabled={busy}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
            >
              <Zap className="h-4 w-4 text-amber-500" />
              Quick Start (10 min)
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
