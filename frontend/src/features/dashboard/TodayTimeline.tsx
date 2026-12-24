import { CheckCircle2, Circle, Coffee } from 'lucide-react';
import type { ScheduleBlock } from '../../types';
import { formatDuration, formatTimeInZone } from '../../utils/date';
import { PriorityBadge } from '../../components/Badges';

export function TodayTimeline({
  blocks,
  timeZone,
  breakMinutes,
  onToggleComplete,
}: {
  blocks: ScheduleBlock[];
  timeZone: string;
  breakMinutes: number;
  onToggleComplete: (taskId: string, currentlyCompleted: boolean) => void;
}) {
  const nowMs = Date.now();

  if (blocks.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-slate-300 px-4 py-8 text-center text-sm text-slate-500 dark:border-slate-700 dark:text-slate-400">
        No schedule blocks confirmed for today yet. Visit Daily Planner to generate your schedule.
      </div>
    );
  }

  return (
    <div className="space-y-2.5">
      {blocks.map((block, idx) => {
        const startMs = new Date(block.startTime).getTime();
        const endMs = new Date(block.endTime).getTime();
        const isCurrent = nowMs >= startMs && nowMs <= endMs;
        const done = block.taskStatus === 'COMPLETED';
        const nextBlock = blocks[idx + 1];
        const gapMin = nextBlock
          ? Math.round((new Date(nextBlock.startTime).getTime() - endMs) / 60000)
          : 0;

        return (
          <div key={block.id}>
            <div
              className={`flex items-start gap-3 rounded-xl border p-3.5 transition ${
                isCurrent
                  ? 'border-indigo-400 bg-indigo-50/50 dark:border-indigo-600 dark:bg-indigo-950/30'
                  : 'border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900/60'
              }`}
            >
              <div className="w-24 shrink-0 pt-0.5 text-xs font-medium tabular-nums text-slate-500 dark:text-slate-400">
                <div>{formatTimeInZone(block.startTime, timeZone)}</div>
                <div className="text-slate-400 dark:text-slate-500">{formatTimeInZone(block.endTime, timeZone)}</div>
              </div>

              <button
                type="button"
                onClick={() => onToggleComplete(block.taskId, done)}
                className="mt-0.5 shrink-0 text-slate-400 hover:text-indigo-600 dark:hover:text-indigo-400"
                aria-label={done ? 'Mark incomplete' : 'Mark complete'}
              >
                {done ? (
                  <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400" />
                ) : (
                  <Circle className="h-5 w-5" />
                )}
              </button>

              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p
                    className={`text-sm font-medium ${
                      done
                        ? 'text-slate-400 line-through dark:text-slate-500'
                        : 'text-slate-900 dark:text-slate-100'
                    }`}
                  >
                    {block.taskTitle}
                  </p>
                  <div className="flex items-center gap-2">
                    {isCurrent && (
                      <span className="rounded-full bg-indigo-600 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-white">
                        Now
                      </span>
                    )}
                    <PriorityBadge priority={block.priority} />
                  </div>
                </div>
                <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                  {formatDuration(block.durationMinutes)}
                </p>
              </div>
            </div>

            {gapMin > 0 && gapMin <= Math.max(breakMinutes + 5, 30) && (
              <div className="ml-24 flex items-center gap-1.5 py-1.5 pl-3 text-xs text-slate-400 dark:text-slate-500">
                <Coffee className="h-3.5 w-3.5" />
                <span>{gapMin}m break</span>
              </div>
            )}
          </div>
        );
      })}
    </div>
  );
}
