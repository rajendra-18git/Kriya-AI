import { useEffect, useMemo, useRef, useState } from 'react';
import { ChevronDown, Globe, Search, Check } from 'lucide-react';
import {
  DEFAULT_LANGUAGES,
  filterLanguages,
  findLanguage,
  type LanguageCapability,
  type LanguageFilterMode,
} from '../utils/languages';

interface SearchableLanguageSelectProps {
  value: string;
  onChange: (code: string) => void;
  label?: string;
  mode?: LanguageFilterMode;
  languages?: LanguageCapability[];
  includeAuto?: boolean;
  showBadges?: boolean;
  compact?: boolean;
  id?: string;
  className?: string;
}

export function SearchableLanguageSelect({
  value,
  onChange,
  label,
  mode = 'all',
  languages = DEFAULT_LANGUAGES,
  includeAuto = false,
  showBadges = true,
  compact = false,
  id,
  className = '',
}: SearchableLanguageSelectProps) {
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const containerRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  const options = useMemo(() => {
    const base = filterLanguages(languages, mode);
    const withAuto = includeAuto
      ? base
      : base.filter((l) => l.code !== 'unknown');
    if (includeAuto && !withAuto.some((l) => l.code === 'unknown')) {
      const autoEntry = languages.find((l) => l.code === 'unknown');
      return autoEntry ? [autoEntry, ...withAuto] : withAuto;
    }
    return withAuto;
  }, [languages, mode, includeAuto]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return options;
    return options.filter(
      (l) =>
        l.name.toLowerCase().includes(q) ||
        l.nativeName.toLowerCase().includes(q) ||
        l.code.toLowerCase().includes(q) ||
        l.mixedLanguageLabel.toLowerCase().includes(q) ||
        l.script.toLowerCase().includes(q)
    );
  }, [options, query]);

  const selected = findLanguage(value, languages);

  useEffect(() => {
    if (!open) return;
    setTimeout(() => inputRef.current?.focus(), 10);
    const onDocClick = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', onDocClick);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDocClick);
      document.removeEventListener('keydown', onKey);
    };
  }, [open]);

  return (
    <div ref={containerRef} className={`relative ${className}`}>
      {label && (
        <label
          htmlFor={id}
          className="mb-1 block text-xs font-medium text-slate-600 dark:text-slate-400"
        >
          {label}
        </label>
      )}
      <button
        id={id}
        type="button"
        aria-haspopup="listbox"
        aria-expanded={open}
        onClick={() => {
          setQuery('');
          setOpen((v) => !v);
        }}
        className={`flex w-full items-center justify-between gap-2 rounded-lg border border-slate-300 bg-white text-left text-slate-800 transition hover:border-indigo-400 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-500 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100 ${
          compact ? 'px-2.5 py-1.5 text-xs' : 'px-3 py-2 text-sm'
        }`}
      >
        <span className="flex min-w-0 items-center gap-1.5">
          <Globe className="h-3.5 w-3.5 shrink-0 text-indigo-600 dark:text-indigo-400" />
          <span
            className="truncate font-medium"
            dir={selected?.direction ?? 'ltr'}
          >
            {selected ? selected.nativeName : value}
          </span>
          {selected && selected.nativeName !== selected.name && (
            <span className="hidden truncate text-xs text-slate-500 sm:inline dark:text-slate-400">
              {selected.name}
            </span>
          )}
        </span>
        <ChevronDown className="h-3.5 w-3.5 shrink-0 text-slate-400" />
      </button>

      {open && (
        <div
          role="listbox"
          className="absolute right-0 z-50 mt-1.5 w-72 overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xl dark:border-slate-700 dark:bg-slate-900"
        >
          <div className="flex items-center gap-2 border-b border-slate-100 px-3 py-2 dark:border-slate-800">
            <Search className="h-3.5 w-3.5 shrink-0 text-slate-400" />
            <input
              ref={inputRef}
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search language, script, code…"
              className="w-full bg-transparent text-xs text-slate-900 placeholder-slate-400 outline-none dark:text-slate-100"
            />
          </div>
          <ul className="max-h-64 overflow-y-auto p-1">
            {filtered.length === 0 ? (
              <li className="px-3 py-4 text-center text-xs text-slate-500">
                No matching language found.
              </li>
            ) : (
              filtered.map((lang) => {
                const isSelected = lang.code.toLowerCase() === value.toLowerCase();
                return (
                  <li key={lang.code}>
                    <button
                      type="button"
                      role="option"
                      aria-selected={isSelected}
                      onClick={() => {
                        onChange(lang.code);
                        setOpen(false);
                      }}
                      className={`flex w-full items-start justify-between gap-2 rounded-lg px-2.5 py-2 text-left text-xs transition ${
                        isSelected
                          ? 'bg-indigo-50 text-indigo-800 dark:bg-indigo-950/60 dark:text-indigo-200'
                          : 'text-slate-700 hover:bg-slate-100 dark:text-slate-200 dark:hover:bg-slate-800'
                      }`}
                    >
                      <div className="min-w-0">
                        <div className="flex items-center gap-1.5">
                          <span className="font-semibold" dir={lang.direction}>
                            {lang.nativeName}
                          </span>
                          {lang.nativeName !== lang.name && (
                            <span className="text-slate-500 dark:text-slate-400">
                              {lang.name}
                            </span>
                          )}
                        </div>
                        <div className="mt-0.5 flex flex-wrap items-center gap-1">
                          <span className="font-mono text-[10px] text-slate-400">
                            {lang.code}
                          </span>
                          {showBadges && (
                            <>
                              {lang.sttSupported && (
                                <span className="rounded bg-emerald-100 px-1 py-0.5 text-[9px] font-medium text-emerald-700 dark:bg-emerald-950/70 dark:text-emerald-300">
                                  STT
                                </span>
                              )}
                              {lang.llmSupported && (
                                <span className="rounded bg-indigo-100 px-1 py-0.5 text-[9px] font-medium text-indigo-700 dark:bg-indigo-950/70 dark:text-indigo-300">
                                  AI
                                </span>
                              )}
                              {lang.ttsSupported && (
                                <span className="rounded bg-violet-100 px-1 py-0.5 text-[9px] font-medium text-violet-700 dark:bg-violet-950/70 dark:text-violet-300">
                                  TTS
                                </span>
                              )}
                              {lang.direction === 'rtl' && (
                                <span className="rounded bg-amber-100 px-1 py-0.5 text-[9px] font-medium text-amber-700 dark:bg-amber-950/70 dark:text-amber-300">
                                  RTL
                                </span>
                              )}
                            </>
                          )}
                        </div>
                      </div>
                      {isSelected && (
                        <Check className="mt-0.5 h-3.5 w-3.5 shrink-0 text-indigo-600 dark:text-indigo-400" />
                      )}
                    </button>
                  </li>
                );
              })
            )}
          </ul>
        </div>
      )}
    </div>
  );
}
