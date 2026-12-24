import { useRef, useState } from 'react';
import { Pause, Play, RotateCcw, Volume2 } from 'lucide-react';
import { phase4Api, type BriefingResponse } from '../../services/phase4Api';
import { useAuth } from '../../context/AuthContext';

export function DailyBriefingCard() {
  const { language } = useAuth();
  const [lang, setLang] = useState<'en-IN' | 'te-IN'>(language);
  const [briefing, setBriefing] = useState<BriefingResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [playing, setPlaying] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const audioRef = useRef<HTMLAudioElement | null>(null);

  async function handleGenerate() {
    if (loading) return;
    setLoading(true);
    setError(null);
    setPlaying(false);
    try {
      const res = await phase4Api.getAudioBriefing(lang);
      setBriefing(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to generate daily briefing');
    } finally {
      setLoading(false);
    }
  }

  function handlePlayPause() {
    const el = audioRef.current;
    if (!el) return;
    if (el.paused) {
      el.play().catch(() => {});
      setPlaying(true);
    } else {
      el.pause();
      setPlaying(false);
    }
  }

  function handleReplay() {
    const el = audioRef.current;
    if (!el) return;
    el.currentTime = 0;
    el.play().catch(() => {});
    setPlaying(true);
  }

  const audioSrc = briefing?.audioBase64
    ? `data:${briefing.mimeType || 'audio/wav'};base64,${briefing.audioBase64}`
    : null;

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Volume2 className="h-4 w-4 text-indigo-600 dark:text-indigo-400" />
          <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">Daily Voice Briefing</h3>
        </div>
        <select
          aria-label="Briefing language"
          value={lang}
          onChange={(e) => setLang(e.target.value as 'en-IN' | 'te-IN')}
          className="rounded-lg border border-slate-200 bg-slate-50 px-2 py-1 text-xs font-medium text-slate-700 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
        >
          <option value="en-IN">English</option>
          <option value="te-IN">తెలుగు</option>
        </select>
      </div>

      <div className="mt-3 flex flex-wrap gap-2">
        <button
          type="button"
          onClick={handleGenerate}
          disabled={loading}
          className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          {loading ? 'Generating…' : 'Generate Briefing'}
        </button>

        {audioSrc && (
          <>
            <button
              type="button"
              onClick={handlePlayPause}
              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
            >
              {playing ? <Pause className="h-3.5 w-3.5" /> : <Play className="h-3.5 w-3.5" />}
              {playing ? 'Pause' : 'Play'}
            </button>
            <button
              type="button"
              onClick={handleReplay}
              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              Replay
            </button>
          </>
        )}
      </div>

      {error && <p className="mt-2.5 text-xs text-rose-600 dark:text-rose-400">{error}</p>}

      {briefing && (
        <div className="mt-3 space-y-2">
          <p className="rounded-xl bg-slate-50 p-3 text-xs leading-relaxed text-slate-700 dark:bg-slate-800/50 dark:text-slate-300">
            {briefing.scriptText}
          </p>
          <div className="flex flex-wrap items-center gap-2 text-[11px] text-slate-500 dark:text-slate-400">
            <span>{briefing.cached ? 'Served from cache (0 TTS credits used)' : briefing.audioAvailable ? `Generated via ${briefing.model}` : 'Written briefing fallback'}</span>
          </div>
          {briefing.fallbackMessage && (
            <p className="text-[11px] text-amber-700 dark:text-amber-300">{briefing.fallbackMessage}</p>
          )}
          {audioSrc && (
            <audio
              ref={audioRef}
              src={audioSrc}
              onEnded={() => setPlaying(false)}
              onPause={() => setPlaying(false)}
              onPlay={() => setPlaying(true)}
              className="hidden"
            />
          )}
        </div>
      )}
    </section>
  );
}
