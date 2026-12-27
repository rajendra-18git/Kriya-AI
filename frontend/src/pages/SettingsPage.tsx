import { FormEvent, useEffect, useState } from 'react';
import { Check } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { settingsApi } from '../services/plannerApi';
import { phase4Api, type AiUsageSummary } from '../services/phase4Api';
import { t } from '../utils/i18n';
import { ErrorBanner } from '../components/Feedback';
import { SearchableLanguageSelect } from '../components/SearchableLanguageSelect';
import { getStoredLang, setStoredLang } from '../utils/languages';

const TIMEZONES = ['Asia/Kolkata', 'UTC', 'America/New_York', 'America/Los_Angeles', 'Europe/London', 'Asia/Singapore'];

export function SettingsPage() {
  const { user, setUser, language, setLanguage } = useAuth();
  const { theme, setTheme } = useTheme();

  const [name, setName] = useState(user?.name || '');
  const [timezone, setTimezone] = useState(user?.timezone || 'Asia/Kolkata');
  const [preferredLanguage, setPreferredLanguage] = useState<string>(user?.preferredLanguage || 'en-IN');
  const [responseLanguage, setResponseLanguage] = useState<string>(() =>
    getStoredLang('kriya_response_lang', user?.preferredLanguage || 'en-IN')
  );
  const [workingHoursStart, setWorkingHoursStart] = useState(user?.workingHoursStart?.slice(0, 5) || '09:00');
  const [workingHoursEnd, setWorkingHoursEnd] = useState(user?.workingHoursEnd?.slice(0, 5) || '18:00');
  const [breakMinutes, setBreakMinutes] = useState(user?.breakMinutes ?? 10);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const [usage, setUsage] = useState<AiUsageSummary | null>(null);

  useEffect(() => {
    phase4Api.getAiUsage().then(setUsage).catch(() => {});
  }, []);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSaved(false);
    setSaving(true);
    try {
      const updated = await settingsApi.update({
        name: name.trim(),
        timezone,
        preferredLanguage,
        workingHoursStart: `${workingHoursStart}:00`,
        workingHoursEnd: `${workingHoursEnd}:00`,
        breakMinutes: Number(breakMinutes),
      });
      setUser(updated);
      setLanguage(updated.preferredLanguage);
      setStoredLang('kriya_ui_lang', updated.preferredLanguage);
      setStoredLang('kriya_response_lang', responseLanguage);
      setSaved(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save settings');
    } finally {
      setSaving(false);
    }
  }

  return (
    <form
      onSubmit={handleSubmit}
      className="mx-auto max-w-2xl space-y-5 rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900"
    >
      <div>
        <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
          Workspace & Scheduling Preferences
        </h2>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          These settings are persisted in the backend and used directly by the scheduling engine.
        </p>
      </div>

      {error && <ErrorBanner message={error} />}
      {saved && (
        <div className="flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-sm text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/40 dark:text-emerald-200">
          <Check className="h-4 w-4" />
          <span>{t(language, 'saved')}</span>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2">
        <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
          Display name
          <input
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
        </label>

        <SearchableLanguageSelect
          label="Interface language (UI translations)"
          value={preferredLanguage}
          onChange={(code) => setPreferredLanguage(code)}
          mode="ui"
        />

        <SearchableLanguageSelect
          label="AI response language (independent of input)"
          value={responseLanguage}
          onChange={(code) => {
            setResponseLanguage(code);
            setStoredLang('kriya_response_lang', code);
          }}
          mode="llm"
        />

        <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
          Timezone
          <select
            value={timezone}
            onChange={(e) => setTimezone(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          >
            {TIMEZONES.map((tz) => (
              <option key={tz} value={tz}>{tz}</option>
            ))}
          </select>
        </label>

        <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
          Theme
          <select
            value={theme}
            onChange={(e) => setTheme(e.target.value as 'light' | 'dark')}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="light">Light</option>
            <option value="dark">Dark</option>
          </select>
        </label>

        <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
          Working hours start
          <input
            type="time"
            required
            value={workingHoursStart}
            onChange={(e) => setWorkingHoursStart(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
        </label>

        <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
          Working hours end
          <input
            type="time"
            required
            value={workingHoursEnd}
            onChange={(e) => setWorkingHoursEnd(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
        </label>

        <label className="block text-sm font-medium text-slate-700 dark:text-slate-300">
          Break duration (minutes)
          <input
            type="number"
            min={0}
            max={60}
            value={breakMinutes}
            onChange={(e) => setBreakMinutes(Number(e.target.value))}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
        </label>
      </div>

      <div className="flex justify-end pt-2">
        <button
          type="submit"
          disabled={saving}
          className="rounded-lg bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          {saving ? 'Saving…' : t(language, 'saveSettings')}
        </button>
      </div>

      {usage && (
        <div className="border-t border-slate-200 pt-5 dark:border-slate-800">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
            Recorded Sarvam AI Usage (Estimated)
          </h3>
          <div className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-4">
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/50">
              <p className="text-[11px] text-slate-500">STT Calls</p>
              <p className="mt-1 text-lg font-semibold tabular-nums">{usage.sttRequests}</p>
            </div>
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/50">
              <p className="text-[11px] text-slate-500">Extraction Calls</p>
              <p className="mt-1 text-lg font-semibold tabular-nums">{usage.extractionRequests}</p>
            </div>
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/50">
              <p className="text-[11px] text-slate-500">TTS Calls</p>
              <p className="mt-1 text-lg font-semibold tabular-nums">{usage.ttsRequests}</p>
            </div>
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/50">
              <p className="text-[11px] text-slate-500">Est. Spend (₹)</p>
              <p className="mt-1 text-lg font-semibold tabular-nums">₹{Number(usage.estimatedSpendInr).toFixed(4)}</p>
            </div>
          </div>
          <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">
            24h requests: {usage.requestsLast24Hours} / {usage.dailyRequestLimit} · {usage.note}
          </p>
        </div>
      )}
    </form>
  );
}
