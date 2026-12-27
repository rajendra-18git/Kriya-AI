import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, CalendarClock, Clock, Lightbulb } from 'lucide-react';
import type { DashboardResponse } from '../types';
import { plannerApi } from '../services/plannerApi';
import { taskApi } from '../services/taskApi';
import { useAuth } from '../context/AuthContext';
import { t } from '../utils/i18n';
import { formatDuration, formatTimeInZone } from '../utils/date';
import { AiTaskCapture } from '../features/dashboard/AiTaskCapture';
import { TodayTimeline } from '../features/dashboard/TodayTimeline';
import { DailyBriefingCard } from '../features/dashboard/DailyBriefingCard';
import { AgentOverviewCard } from '../features/dashboard/AgentOverviewCard';
import { RescheduleSuggestionsCard } from '../features/planner/RescheduleSuggestionsCard';
import { CardSkeleton, ErrorBanner } from '../components/Feedback';
import { PriorityBadge } from '../components/Badges';

export function DashboardPage() {
  const { user, language } = useAuth();
  const [data, setData] = useState<DashboardResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadDashboard = useCallback(async () => {
    setError(null);
    try {
      const res = await plannerApi.getDashboard();
      setData(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load dashboard');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  async function handleToggleComplete(taskId: string, currentlyCompleted: boolean) {
    try {
      await taskApi.updateStatus(taskId, currentlyCompleted ? 'TODO' : 'COMPLETED');
      await loadDashboard();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update task status');
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-2">
        <div>
          <h2 className="text-2xl font-semibold tracking-tight text-slate-900 dark:text-slate-100">
            Welcome back, {user?.name?.split(' ')[0] || 'there'}
          </h2>
          <p className="mt-0.5 text-sm text-slate-500 dark:text-slate-400">
            Welcome to Kriya AI — turn your intentions into actions.
          </p>
        </div>
        <Link
          to="/planner"
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
        >
          <CalendarClock className="h-4 w-4 text-indigo-600 dark:text-indigo-400" />
          <span>{t(language, 'navPlanner')}</span>
          <ArrowRight className="h-3.5 w-3.5" />
        </Link>
      </div>

      <AiTaskCapture onTasksSaved={loadDashboard} />

      <AgentOverviewCard />

      {error && <ErrorBanner message={error} onRetry={loadDashboard} />}

      {loading ? (
        <CardSkeleton rows={4} />
      ) : data ? (
        <>
          {/* Progress Overview */}
          <section className="grid grid-cols-2 gap-4 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium text-slate-500 dark:text-slate-400">{t(language, 'scheduled')}</p>
              <p className="mt-2 text-2xl font-semibold tabular-nums text-slate-900 dark:text-slate-100">
                {data.scheduledTasksToday}
              </p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {data.unscheduledCount} unscheduled
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium text-slate-500 dark:text-slate-400">{t(language, 'completed')}</p>
              <p className="mt-2 text-2xl font-semibold tabular-nums text-emerald-600 dark:text-emerald-400">
                {data.completedScheduledTasks}
              </p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {formatDuration(data.completedDurationMinutes)} done
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium text-slate-500 dark:text-slate-400">{t(language, 'pending')}</p>
              <p className="mt-2 text-2xl font-semibold tabular-nums text-slate-900 dark:text-slate-100">
                {data.pendingScheduledTasks}
              </p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {data.overdueCount > 0 ? `${data.overdueCount} overdue` : 'No overdue deadlines'}
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <div className="flex items-center justify-between">
                <p className="text-xs font-medium text-slate-500 dark:text-slate-400">{t(language, 'progressTitle')}</p>
                <span className="text-xs font-semibold tabular-nums text-indigo-600 dark:text-indigo-400">
                  {data.completionPercentage}%
                </span>
              </div>
              <div className="mt-3 h-2 w-full overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                <div
                  className="h-full rounded-full bg-indigo-600 transition-all duration-300"
                  style={{ width: `${data.completionPercentage}%` }}
                />
              </div>
              <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">
                {formatDuration(data.remainingDurationMinutes)} {t(language, 'remaining').toLowerCase()}
              </p>
            </div>
          </section>

          {/* Timeline + Side Rail */}
          <div className="grid gap-6 lg:grid-cols-3">
            <section className="rounded-2xl border border-slate-200 bg-white p-5 lg:col-span-2 dark:border-slate-800 dark:bg-slate-900">
              <div className="mb-4 flex items-center justify-between">
                <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                  {t(language, 'timelineTitle')}
                </h3>
                <span className="text-xs text-slate-500 dark:text-slate-400">
                  {data.workingHoursStart.slice(0, 5)}–{data.workingHoursEnd.slice(0, 5)} ({data.timezone})
                </span>
              </div>
              <TodayTimeline
                blocks={data.todayBlocks}
                timeZone={data.timezone}
                breakMinutes={data.breakMinutes}
                onToggleComplete={handleToggleComplete}
              />
            </section>

            <div className="space-y-6">
              <DailyBriefingCard />

              <RescheduleSuggestionsCard timeZone={data.timezone} onUpdated={loadDashboard} />

              <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
                <div className="mb-3 flex items-center gap-2">
                  <Lightbulb className="h-4 w-4 text-indigo-600 dark:text-indigo-400" />
                  <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
                    {t(language, 'suggestionsTitle')}
                  </h3>
                </div>
                {data.suggestions.length === 0 ? (
                  <p className="text-xs text-slate-500 dark:text-slate-400">
                    Add tasks or generate a plan to receive smart scheduling suggestions.
                  </p>
                ) : (
                  <ul className="space-y-3">
                    {data.suggestions.map((s, idx) => (
                      <li
                        key={idx}
                        className="rounded-xl border border-slate-100 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-800/40"
                      >
                        <p className="text-xs font-semibold text-slate-900 dark:text-slate-100">{s.title}</p>
                        <p className="mt-1 text-xs text-slate-600 dark:text-slate-400">{s.description}</p>
                      </li>
                    ))}
                  </ul>
                )}
              </section>

              <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
                <div className="mb-3 flex items-center gap-2">
                  <Clock className="h-4 w-4 text-rose-500" />
                  <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
                    {t(language, 'upcomingDeadlines')}
                  </h3>
                </div>
                {data.upcomingDeadlines.length === 0 ? (
                  <p className="text-xs text-slate-500 dark:text-slate-400">No upcoming deadlines set.</p>
                ) : (
                  <ul className="space-y-2.5">
                    {data.upcomingDeadlines.map((task) => (
                      <li key={task.id} className="flex items-start justify-between gap-2 text-xs">
                        <div className="min-w-0">
                          <p className="truncate font-medium text-slate-800 dark:text-slate-200">{task.title}</p>
                          <p className={task.overdue ? 'text-rose-600 dark:text-rose-400' : 'text-slate-500 dark:text-slate-400'}>
                            {task.deadline ? `${task.deadline.slice(0, 10)} ${formatTimeInZone(task.deadline, data.timezone)}` : ''}
                            {task.overdue ? ' · Overdue' : ''}
                          </p>
                        </div>
                        <PriorityBadge priority={task.priority} />
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}
