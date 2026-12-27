import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Sparkles } from 'lucide-react';
import { agentApi, type AgentOverview, type NextActionRecommendation } from '../../services/agentApi';

export function AgentOverviewCard() {
  const [overview, setOverview] = useState<AgentOverview | null>(null);
  const [nextAction, setNextAction] = useState<NextActionRecommendation | null>(null);

  useEffect(() => {
    agentApi.getOverview().then(setOverview).catch(() => {});
    agentApi.getNextAction().then(setNextAction).catch(() => {});
  }, []);

  if (!overview && !nextAction) return null;

  return (
    <section className="grid gap-4 lg:grid-cols-3">
      {nextAction && (
        <div className="rounded-2xl border border-indigo-200 bg-indigo-50/60 p-5 lg:col-span-2 dark:border-indigo-900/70 dark:bg-indigo-950/30">
          <div className="flex items-center gap-2 text-xs font-semibold text-indigo-700 dark:text-indigo-300">
            <Sparkles className="h-3.5 w-3.5" />
            <span>Kriya Recommended Next Action</span>
          </div>
          <h3 className="mt-2 text-base font-semibold text-slate-900 dark:text-slate-100">
            {nextAction.title}
          </h3>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
            {nextAction.reason}
          </p>
          <div className="mt-3 flex flex-wrap items-center gap-3">
            <Link
              to={nextAction.targetRoute || '/agent'}
              className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
            >
              <span>{nextAction.ctaLabel}</span>
              <ArrowRight className="h-3.5 w-3.5" />
            </Link>
            {nextAction.estimatedDurationMinutes ? (
              <span className="text-xs text-slate-500 dark:text-slate-400">
                ~{nextAction.estimatedDurationMinutes} min
              </span>
            ) : null}
          </div>
        </div>
      )}

      {overview && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
              AI Execution Overview
            </h3>
            <Link
              to="/agent"
              className="text-xs font-medium text-indigo-600 hover:underline dark:text-indigo-400"
            >
              Open Agent
            </Link>
          </div>
          <div className="mt-3 grid grid-cols-2 gap-2 text-xs">
            <div className="rounded-lg bg-amber-50 p-2.5 dark:bg-amber-950/30">
              <p className="text-amber-700 dark:text-amber-300">Awaiting Approval</p>
              <p className="mt-0.5 text-lg font-semibold tabular-nums text-amber-900 dark:text-amber-100">
                {overview.awaitingApproval}
              </p>
            </div>
            <div className="rounded-lg bg-emerald-50 p-2.5 dark:bg-emerald-950/30">
              <p className="text-emerald-700 dark:text-emerald-300">Approved</p>
              <p className="mt-0.5 text-lg font-semibold tabular-nums text-emerald-900 dark:text-emerald-100">
                {overview.approved}
              </p>
            </div>
            <div className="rounded-lg bg-slate-50 p-2.5 dark:bg-slate-800/50">
              <p className="text-slate-600 dark:text-slate-400">Needs Input</p>
              <p className="mt-0.5 text-lg font-semibold tabular-nums text-slate-900 dark:text-slate-100">
                {overview.needsInput}
              </p>
            </div>
            <div className="rounded-lg bg-rose-50 p-2.5 dark:bg-rose-950/30">
              <p className="text-rose-700 dark:text-rose-300">Failed</p>
              <p className="mt-0.5 text-lg font-semibold tabular-nums text-rose-900 dark:text-rose-100">
                {overview.failed}
              </p>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
