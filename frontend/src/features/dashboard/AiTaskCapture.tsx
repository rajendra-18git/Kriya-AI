import { useState } from 'react';
import { Sparkles, Trash2, Check, AlertTriangle } from 'lucide-react';
import type { ExtractedTask, TaskPriority, TaskSource, TimeWindow } from '../../types';
import { taskApi } from '../../services/taskApi';
import { useAuth } from '../../context/AuthContext';
import { t } from '../../utils/i18n';
import { ErrorBanner } from '../../components/Feedback';
import { VoiceRecorder } from './VoiceRecorder';
import { SearchableLanguageSelect } from '../../components/SearchableLanguageSelect';
import {
  AUTO_LANG_CODE,
  formatLanguageLabel,
  getStoredLang,
  getTextDirection,
  setStoredLang,
} from '../../utils/languages';

export function AiTaskCapture({ onTasksSaved }: { onTasksSaved: () => void }) {
  const { language } = useAuth();
  const [text, setText] = useState('');
  const [inputSource, setInputSource] = useState<TaskSource>('AI_TEXT');
  const [inputLanguage, setInputLanguage] = useState<string>(() =>
    getStoredLang('kriya_input_lang', AUTO_LANG_CODE)
  );
  const [responseLanguage, setResponseLanguage] = useState<string>(() =>
    getStoredLang('kriya_response_lang', language || 'en-IN')
  );
  const [detectedLanguage, setDetectedLanguage] = useState<string | null>(null);
  const [extracting, setExtracting] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [clarifications, setClarifications] = useState<string[]>([]);
  const [preview, setPreview] = useState<ExtractedTask[]>([]);
  const [savedMessage, setSavedMessage] = useState<string | null>(null);

  async function handleExtract() {
    if (!text.trim()) {
      setError('Enter your tasks in any supported Indian language or mixed language before extracting.');
      return;
    }
    setError(null);
    setSavedMessage(null);
    setExtracting(true);
    try {
      const res = await taskApi.extractFromText(
        text.trim(),
        inputSource,
        inputLanguage,
        responseLanguage
      );
      setPreview(res.tasks);
      setClarifications(res.clarifications || []);
      if (res.detectedLanguage && res.detectedLanguage !== 'unknown') {
        setDetectedLanguage(res.detectedLanguage);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not extract tasks.');
    } finally {
      setExtracting(false);
    }
  }

  function updateItem(index: number, patch: Partial<ExtractedTask>) {
    setPreview((prev) => prev.map((item, i) => (i === index ? { ...item, ...patch } : item)));
  }

  function removeItem(index: number) {
    setPreview((prev) => prev.filter((_, i) => i !== index));
  }

  async function handleConfirmSave() {
    if (preview.length === 0) return;
    setError(null);
    setSaving(true);
    try {
      const res = await taskApi.createBulk(
        preview.map((item) => ({
          title: item.title,
          description: item.description,
          priority: item.priority,
          deadline: item.deadline,
          preferredDate: item.preferredDate,
          preferredTimeWindow: item.preferredTimeWindow,
          estimatedDurationMinutes: item.estimatedDurationMinutes,
          durationEstimated: item.durationEstimated,
          priorityEstimated: true,
          source: 'AI_TEXT',
          subtasks: item.subtasks.filter((s) => s.trim().length > 0),
        }))
      );
      setPreview([]);
      setClarifications([]);
      setText('');
      setSavedMessage(`${res.createdCount} task(s) saved to your workspace.`);
      onTasksSaved();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save tasks.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs sm:p-6 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            {t(language, 'captureTitle')}
          </h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            {t(language, 'captureSubtitle')}
          </p>
        </div>
        {detectedLanguage && (
          <span className="rounded-lg border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-xs font-medium text-indigo-700 dark:border-indigo-800 dark:bg-indigo-950/60 dark:text-indigo-300">
            Detected: {formatLanguageLabel(detectedLanguage)}
          </span>
        )}
      </div>

      <div className="mt-3 grid gap-2 sm:grid-cols-2">
        <SearchableLanguageSelect
          label="Input language (Auto or manual)"
          value={inputLanguage}
          onChange={(code) => {
            setInputLanguage(code);
            setStoredLang('kriya_input_lang', code);
          }}
          mode="stt"
          includeAuto
          compact
        />
        <SearchableLanguageSelect
          label="AI response language (independent)"
          value={responseLanguage}
          onChange={(code) => {
            setResponseLanguage(code);
            setStoredLang('kriya_response_lang', code);
          }}
          mode="llm"
          compact
        />
      </div>

      <textarea
        rows={3}
        dir={getTextDirection(detectedLanguage || inputLanguage)}
        value={text}
        onChange={(e) => setText(e.target.value)}
        placeholder={t(language, 'capturePlaceholder')}
        className="mt-3 w-full resize-none rounded-xl border border-slate-300 bg-slate-50/50 p-3.5 text-sm text-slate-900 outline-none transition focus:border-indigo-500 focus:bg-white focus:ring-2 focus:ring-indigo-500/20 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100 dark:focus:bg-slate-950"
      />

      <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
        <VoiceRecorder
          onTranscribed={(transcript, lang) => {
            setError(null);
            setText(transcript);
            setInputSource('AI_VOICE');
            setDetectedLanguage(lang);
          }}
          onError={(msg) => setError(msg)}
        />

        <button
          type="button"
          onClick={handleExtract}
          disabled={extracting || !text.trim()}
          className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-indigo-700 disabled:opacity-50"
        >
          <Sparkles className="h-4 w-4" />
          <span>{extracting ? t(language, 'extracting') : t(language, 'extractTasks')}</span>
        </button>
      </div>

      {error && (
        <div className="mt-4">
          <ErrorBanner message={error} onRetry={handleExtract} />
        </div>
      )}

      {savedMessage && (
        <div className="mt-4 flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-sm text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/40 dark:text-emerald-200">
          <Check className="h-4 w-4 shrink-0" />
          <span>{savedMessage}</span>
        </div>
      )}

      {clarifications.length > 0 && (
        <div className="mt-4 rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-sm text-amber-800 dark:border-amber-900/70 dark:bg-amber-950/30 dark:text-amber-200">
          <div className="flex items-center gap-2 font-medium">
            <AlertTriangle className="h-4 w-4 shrink-0" />
            <span>Clarification needed</span>
          </div>
          <ul className="mt-1.5 list-disc space-y-1 pl-5 text-xs">
            {clarifications.map((c, idx) => (
              <li key={idx}>{c}</li>
            ))}
          </ul>
        </div>
      )}

      {preview.length > 0 && (
        <div className="mt-5 space-y-3 border-t border-slate-200 pt-5 dark:border-slate-800">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
              {t(language, 'previewTitle')} ({preview.length})
            </h3>
            <button
              type="button"
              onClick={handleConfirmSave}
              disabled={saving}
              className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3.5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <Check className="h-4 w-4" />
              <span>{saving ? t(language, 'saving') : t(language, 'confirmSave')}</span>
            </button>
          </div>

          <div className="grid gap-3">
            {preview.map((item, idx) => (
              <div
                key={idx}
                className="rounded-xl border border-slate-200 bg-slate-50/70 p-4 dark:border-slate-700 dark:bg-slate-800/40"
              >
                <div className="flex items-start justify-between gap-3">
                  <input
                    type="text"
                    value={item.title}
                    onChange={(e) => updateItem(idx, { title: e.target.value })}
                    aria-label={`Task ${idx + 1} title`}
                    className="w-full rounded-lg border border-transparent bg-transparent px-1 py-0.5 text-sm font-semibold text-slate-900 focus:border-indigo-400 focus:bg-white focus:outline-none dark:text-slate-100 dark:focus:bg-slate-900"
                  />
                  <button
                    type="button"
                    onClick={() => removeItem(idx)}
                    className="rounded-lg p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/40"
                    aria-label="Remove extracted task"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>

                <textarea
                  rows={2}
                  value={item.description ?? ''}
                  onChange={(e) => updateItem(idx, { description: e.target.value })}
                  placeholder="Description"
                  className="mt-2 w-full rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 outline-none focus:border-indigo-500 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
                />

                <div className="mt-3 grid grid-cols-2 gap-2.5 sm:grid-cols-4">
                  <label className="text-xs text-slate-500 dark:text-slate-400">
                    Priority
                    <select
                      value={item.priority}
                      onChange={(e) => updateItem(idx, { priority: e.target.value as TaskPriority })}
                      className="mt-1 w-full rounded-lg border border-slate-200 bg-white px-2 py-1.5 text-xs text-slate-800 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
                    >
                      <option value="LOW">LOW</option>
                      <option value="MEDIUM">MEDIUM</option>
                      <option value="HIGH">HIGH</option>
                      <option value="URGENT">URGENT</option>
                    </select>
                  </label>

                  <label className="text-xs text-slate-500 dark:text-slate-400">
                    Date
                    <input
                      type="date"
                      value={item.preferredDate ?? ''}
                      onChange={(e) => updateItem(idx, { preferredDate: e.target.value || null })}
                      className="mt-1 w-full rounded-lg border border-slate-200 bg-white px-2 py-1.5 text-xs text-slate-800 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
                    />
                  </label>

                  <label className="text-xs text-slate-500 dark:text-slate-400">
                    Window
                    <select
                      value={item.preferredTimeWindow}
                      onChange={(e) => updateItem(idx, { preferredTimeWindow: e.target.value as TimeWindow })}
                      className="mt-1 w-full rounded-lg border border-slate-200 bg-white px-2 py-1.5 text-xs text-slate-800 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
                    >
                      <option value="MORNING">Morning</option>
                      <option value="AFTERNOON">Afternoon</option>
                      <option value="EVENING">Evening</option>
                      <option value="ANY">Any</option>
                    </select>
                  </label>

                  <label className="text-xs text-slate-500 dark:text-slate-400">
                    Minutes {item.durationEstimated ? '(AI est.)' : ''}
                    <input
                      type="number"
                      min={5}
                      max={480}
                      value={item.estimatedDurationMinutes}
                      onChange={(e) =>
                        updateItem(idx, {
                          estimatedDurationMinutes: Number(e.target.value) || 30,
                          durationEstimated: false,
                        })
                      }
                      className="mt-1 w-full rounded-lg border border-slate-200 bg-white px-2 py-1.5 text-xs text-slate-800 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
                    />
                  </label>
                </div>

                {item.subtasks.length > 0 && (
                  <div className="mt-3">
                    <p className="text-xs font-medium text-slate-500 dark:text-slate-400">Suggested subtasks</p>
                    <ul className="mt-1 list-disc space-y-0.5 pl-4 text-xs text-slate-700 dark:text-slate-300">
                      {item.subtasks.map((s, sIdx) => (
                        <li key={sIdx}>{s}</li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            ))}
          </div>
        </div>
      )}
    </section>
  );
}
