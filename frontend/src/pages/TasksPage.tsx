import { FormEvent, useCallback, useEffect, useState } from 'react';
import { CheckCircle2, Circle, Pencil, Plus, Search, Trash2, X } from 'lucide-react';
import type { Task, TaskCreatePayload, TaskPriority, TaskStatus, TimeWindow } from '../types';
import { taskApi } from '../services/taskApi';
import { useAuth } from '../context/AuthContext';
import { t } from '../utils/i18n';
import { formatDuration } from '../utils/date';
import { PriorityBadge, StatusBadge } from '../components/Badges';
import { CardSkeleton, ConfirmDialog, ErrorBanner } from '../components/Feedback';

const VIEWS = ['TODAY', 'UPCOMING', 'COMPLETED', 'OVERDUE', 'UNSCHEDULED', 'ALL'] as const;

export function TasksPage() {
  const { language } = useAuth();
  const [view, setView] = useState<(typeof VIEWS)[number]>('TODAY');
  const [search, setSearch] = useState('');
  const [priority, setPriority] = useState<TaskPriority | ''>('');
  const [status, setStatus] = useState<TaskStatus | ''>('');
  const [sortBy, setSortBy] = useState('createdAt');
  const [tasks, setTasks] = useState<Task[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<Task | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<Task | null>(null);

  // Modal form state
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [formPriority, setFormPriority] = useState<TaskPriority>('MEDIUM');
  const [preferredDate, setPreferredDate] = useState('');
  const [preferredWindow, setPreferredWindow] = useState<TimeWindow>('ANY');
  const [duration, setDuration] = useState(30);
  const [deadlineLocal, setDeadlineLocal] = useState('');
  const [subtasksText, setSubtasksText] = useState('');
  const [saving, setSaving] = useState(false);

  const loadTasks = useCallback(async () => {
    setError(null);
    setLoading(true);
    try {
      const res = await taskApi.list({
        view,
        search: search.trim() || undefined,
        priority,
        status,
        sortBy,
        sortDir: sortBy === 'title' ? 'asc' : 'desc',
        size: 50,
      });
      setTasks(res.content);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load tasks');
    } finally {
      setLoading(false);
    }
  }, [view, search, priority, status, sortBy]);

  useEffect(() => {
    loadTasks();
  }, [loadTasks]);

  function openCreate() {
    setEditing(null);
    setTitle('');
    setDescription('');
    setFormPriority('MEDIUM');
    setPreferredDate('');
    setPreferredWindow('ANY');
    setDuration(30);
    setDeadlineLocal('');
    setSubtasksText('');
    setModalOpen(true);
  }

  function openEdit(task: Task) {
    setEditing(task);
    setTitle(task.title);
    setDescription(task.description ?? '');
    setFormPriority(task.priority);
    setPreferredDate(task.preferredDate ?? '');
    setPreferredWindow(task.preferredTimeWindow);
    setDuration(task.estimatedDurationMinutes);
    setDeadlineLocal(task.deadline ? task.deadline.slice(0, 16) : '');
    setSubtasksText(task.subtasks.map((s) => s.title).join('\n'));
    setModalOpen(true);
  }

  async function handleSave(e: FormEvent) {
    e.preventDefault();
    if (!title.trim()) return;
    setSaving(true);
    setError(null);
    const payload: TaskCreatePayload = {
      title: title.trim(),
      description: description.trim() || null,
      priority: formPriority,
      preferredDate: preferredDate || null,
      preferredTimeWindow: preferredWindow,
      estimatedDurationMinutes: Number(duration) || 30,
      deadline: deadlineLocal ? new Date(deadlineLocal).toISOString() : null,
      subtasks: subtasksText
        .split('\n')
        .map((s) => s.trim())
        .filter(Boolean),
    };
    try {
      if (editing) {
        await taskApi.update(editing.id, payload);
      } else {
        await taskApi.create({ ...payload, source: 'MANUAL' });
      }
      setModalOpen(false);
      await loadTasks();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save task');
    } finally {
      setSaving(false);
    }
  }

  async function handleToggleTask(task: Task) {
    try {
      await taskApi.updateStatus(task.id, task.status === 'COMPLETED' ? 'TODO' : 'COMPLETED');
      await loadTasks();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update task');
    }
  }

  async function handleToggleSubtask(subtaskId: string, completed: boolean) {
    try {
      await taskApi.updateSubtaskStatus(subtaskId, !completed);
      await loadTasks();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update subtask');
    }
  }

  async function handleDeleteConfirmed() {
    if (!deleteTarget) return;
    try {
      await taskApi.delete(deleteTarget.id);
      setDeleteTarget(null);
      await loadTasks();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete task');
    }
  }

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-1.5">
          {VIEWS.map((v) => (
            <button
              key={v}
              type="button"
              onClick={() => setView(v)}
              className={`rounded-lg px-3 py-1.5 text-xs font-medium transition ${
                view === v
                  ? 'bg-indigo-600 text-white'
                  : 'border border-slate-200 bg-white text-slate-600 hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-300 dark:hover:bg-slate-800'
              }`}
            >
              {v.charAt(0) + v.slice(1).toLowerCase()}
            </button>
          ))}
        </div>

        <button
          type="button"
          onClick={openCreate}
          className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3.5 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
        >
          <Plus className="h-4 w-4" />
          <span>{t(language, 'newTask')}</span>
        </button>
      </div>

      {/* Filters */}
      <div className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 sm:grid-cols-4 dark:border-slate-800 dark:bg-slate-900">
        <div className="relative sm:col-span-2">
          <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-slate-400" />
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search tasks…"
            className="w-full rounded-lg border border-slate-200 bg-slate-50 py-2 pr-3 pl-9 text-sm text-slate-900 outline-none focus:border-indigo-500 focus:bg-white dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
        </div>

        <select
          aria-label="Filter by priority"
          value={priority}
          onChange={(e) => setPriority(e.target.value as TaskPriority | '')}
          className="rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-700 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200"
        >
          <option value="">All priorities</option>
          <option value="URGENT">Urgent</option>
          <option value="HIGH">High</option>
          <option value="MEDIUM">Medium</option>
          <option value="LOW">Low</option>
        </select>

        <div className="flex gap-2">
          <select
            aria-label="Filter by status"
            value={status}
            onChange={(e) => setStatus(e.target.value as TaskStatus | '')}
            className="w-full rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-2 text-sm text-slate-700 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200"
          >
            <option value="">All statuses</option>
            <option value="TODO">To Do</option>
            <option value="IN_PROGRESS">In Progress</option>
            <option value="COMPLETED">Completed</option>
          </select>
          <select
            aria-label="Sort by"
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value)}
            className="w-full rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-2 text-sm text-slate-700 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200"
          >
            <option value="createdAt">Newest</option>
            <option value="deadline">Deadline</option>
            <option value="priority">Priority</option>
            <option value="title">Title</option>
          </select>
        </div>
      </div>

      {error && <ErrorBanner message={error} onRetry={loadTasks} />}

      {loading ? (
        <CardSkeleton rows={4} />
      ) : tasks.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-12 text-center dark:border-slate-700 dark:bg-slate-900">
          <p className="text-sm text-slate-500 dark:text-slate-400">{t(language, 'noTasks')}</p>
        </div>
      ) : (
        <div className="space-y-3">
          {tasks.map((task) => {
            const done = task.status === 'COMPLETED';
            return (
              <article
                key={task.id}
                className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
              >
                <div className="flex items-start gap-3">
                  <button
                    type="button"
                    onClick={() => handleToggleTask(task)}
                    className="mt-0.5 shrink-0 text-slate-400 hover:text-indigo-600"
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
                      <h3
                        className={`text-sm font-semibold ${
                          done ? 'text-slate-400 line-through' : 'text-slate-900 dark:text-slate-100'
                        }`}
                      >
                        {task.title}
                      </h3>
                      <div className="flex flex-wrap items-center gap-1.5">
                        {task.overdue && (
                          <span className="rounded-md bg-rose-100 px-2 py-0.5 text-xs font-medium text-rose-700 dark:bg-rose-950/60 dark:text-rose-300">
                            Overdue
                          </span>
                        )}
                        <PriorityBadge priority={task.priority} />
                        <StatusBadge status={task.status} />
                        <button
                          type="button"
                          onClick={() => openEdit(task)}
                          className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700 dark:hover:bg-slate-800"
                          aria-label={t(language, 'edit')}
                        >
                          <Pencil className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setDeleteTarget(task)}
                          className="rounded-lg p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/40"
                          aria-label={t(language, 'delete')}
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>

                    {task.description && (
                      <p className="mt-1 text-xs text-slate-600 dark:text-slate-400">{task.description}</p>
                    )}

                    <div className="mt-2 flex flex-wrap gap-3 text-xs text-slate-500 dark:text-slate-400">
                      <span>{formatDuration(task.estimatedDurationMinutes)}{task.durationAiEstimated ? ' (AI est.)' : ''}</span>
                      {task.preferredDate && <span>Preferred: {task.preferredDate} ({task.preferredTimeWindow})</span>}
                      {task.deadline && <span>Due: {task.deadline.slice(0, 10)}</span>}
                    </div>

                    {task.subtasks.length > 0 && (
                      <ul className="mt-3 space-y-1.5 border-t border-slate-100 pt-2.5 dark:border-slate-800">
                        {task.subtasks.map((s) => (
                          <li key={s.id} className="flex items-center gap-2 text-xs">
                            <input
                              type="checkbox"
                              checked={s.completed}
                              onChange={() => handleToggleSubtask(s.id, s.completed)}
                              className="h-3.5 w-3.5 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                            />
                            <span className={s.completed ? 'text-slate-400 line-through' : 'text-slate-700 dark:text-slate-300'}>
                              {s.title}
                            </span>
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}

      {/* Create/Edit Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/50 p-4 backdrop-blur-xs">
          <form
            onSubmit={handleSave}
            className="max-h-[90vh] w-full max-w-lg overflow-y-auto rounded-2xl border border-slate-200 bg-white p-6 shadow-xl dark:border-slate-800 dark:bg-slate-900"
          >
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                {editing ? 'Edit task' : 'Create task'}
              </h2>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="mt-4 space-y-3.5">
              <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
                Title
                <input
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>

              <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
                Description
                <textarea
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>

              <div className="grid grid-cols-2 gap-3">
                <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
                  Priority
                  <select
                    value={formPriority}
                    onChange={(e) => setFormPriority(e.target.value as TaskPriority)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  >
                    <option value="LOW">LOW</option>
                    <option value="MEDIUM">MEDIUM</option>
                    <option value="HIGH">HIGH</option>
                    <option value="URGENT">URGENT</option>
                  </select>
                </label>

                <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
                  Duration (min)
                  <input
                    type="number"
                    min={5}
                    max={480}
                    value={duration}
                    onChange={(e) => setDuration(Number(e.target.value))}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </label>

                <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
                  Preferred date
                  <input
                    type="date"
                    value={preferredDate}
                    onChange={(e) => setPreferredDate(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </label>

                <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
                  Time window
                  <select
                    value={preferredWindow}
                    onChange={(e) => setPreferredWindow(e.target.value as TimeWindow)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  >
                    <option value="ANY">Any</option>
                    <option value="MORNING">Morning</option>
                    <option value="AFTERNOON">Afternoon</option>
                    <option value="EVENING">Evening</option>
                  </select>
                </label>
              </div>

              <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
                Explicit deadline (optional)
                <input
                  type="datetime-local"
                  value={deadlineLocal}
                  onChange={(e) => setDeadlineLocal(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>

              <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
                Subtasks (one per line)
                <textarea
                  rows={3}
                  value={subtasksText}
                  onChange={(e) => setSubtasksText(e.target.value)}
                  placeholder="Review notes&#10;Complete draft"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
            </div>

            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 dark:border-slate-700 dark:text-slate-300"
              >
                {t(language, 'cancel')}
              </button>
              <button
                type="submit"
                disabled={saving}
                className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                {saving ? 'Saving…' : 'Save task'}
              </button>
            </div>
          </form>
        </div>
      )}

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete task?"
        message={`This will permanently remove "${deleteTarget?.title}" and its subtasks.`}
        confirmLabel="Delete"
        onConfirm={handleDeleteConfirmed}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
}
