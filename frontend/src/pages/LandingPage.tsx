import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { KriyaLogo } from '../components/KriyaLogo';
import { SearchableLanguageSelect } from '../components/SearchableLanguageSelect';
import { AUTO_LANG_CODE, getStoredLang, setStoredLang } from '../utils/languages';
import { useAuth } from '../context/AuthContext';

const PRIORITY_LEVELS = ['High', 'Medium', 'Low'] as const;

export function LandingPage() {
  const { loginAsGuest } = useAuth();
  const navigate = useNavigate();
  const [guestLoading, setGuestLoading] = useState(false);
  const [prioAIdx, setPrioAIdx] = useState(0);

  async function handleGuestEntry() {
    if (guestLoading) return;
    setGuestLoading(true);
    try {
      await loginAsGuest();
      navigate('/dashboard');
    } catch {
      navigate('/login');
    } finally {
      setGuestLoading(false);
    }
  }
  const [prioBIdx, setPrioBIdx] = useState(0);
  const [secondsLeft, setSecondsLeft] = useState(1500);
  const [timerRunning, setTimerRunning] = useState(false);
  const [audioPreviewOn, setAudioPreviewOn] = useState(false);
  const [selectedLang, setSelectedLang] = useState<string>(() =>
    getStoredLang('kriya_input_lang', AUTO_LANG_CODE)
  );
  const intervalRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (intervalRef.current) window.clearInterval(intervalRef.current);
    };
  }, []);

  function toggleTimer() {
    if (intervalRef.current) {
      window.clearInterval(intervalRef.current);
      intervalRef.current = null;
    }
    if (timerRunning) {
      setTimerRunning(false);
      return;
    }
    setSecondsLeft((prev) => (prev > 0 ? prev : 1500));
    setTimerRunning(true);
    intervalRef.current = window.setInterval(() => {
      setSecondsLeft((prev) => {
        if (prev <= 1) {
          if (intervalRef.current) {
            window.clearInterval(intervalRef.current);
            intervalRef.current = null;
          }
          setTimerRunning(false);
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
  }

  const mm = String(Math.floor(secondsLeft / 60)).padStart(2, '0');
  const ss = String(secondsLeft % 60).padStart(2, '0');
  const prioA = PRIORITY_LEVELS[prioAIdx];
  const prioB = PRIORITY_LEVELS[prioBIdx];

  return (
    <div
      className="min-h-screen w-full overflow-x-clip bg-white text-[#17152B]"
      style={{ fontFamily: "'DM Sans', 'Lakki Reddy', 'Noto Sans Telugu', system-ui, sans-serif", lineHeight: 1.55 }}
    >
      {/* Header */}
      <header className="sticky top-0 z-20 border-b border-[#E8E6F4] bg-white/95 backdrop-blur-xs">
        <nav
          aria-label="Main"
          className="mx-auto flex max-w-[1180px] flex-wrap items-center justify-between gap-3 px-6 py-3.5"
        >
          <a href="#top" className="flex items-center gap-2.5 text-[#17152B]">
            <KriyaLogo size="md" showText={false} />
            <span className="kriya-heading text-xl font-extrabold text-[#17152B]">Kriya AI</span>
          </a>

          <div className="hidden flex-wrap gap-7 text-[15px] font-medium md:flex">
            <a href="#features" className="py-2 text-[#3D3A55] transition hover:text-[#4A3BC4]">
              Features
            </a>
            <a href="#how" className="py-2 text-[#3D3A55] transition hover:text-[#4A3BC4]">
              How It Works
            </a>
            <a href="#why" className="py-2 text-[#3D3A55] transition hover:text-[#4A3BC4]">
              Why Kriya
            </a>
          </div>

          <div className="flex items-center gap-3">
            <div className="hidden w-40 sm:block">
              <SearchableLanguageSelect
                aria-label="Preview language"
                value={selectedLang}
                onChange={(code) => {
                  setSelectedLang(code);
                  setStoredLang('kriya_input_lang', code);
                }}
                mode="stt"
                includeAuto
                compact
              />
            </div>
            <button
              type="button"
              disabled={guestLoading}
              onClick={handleGuestEntry}
              className="rounded-[10px] border border-[#5B4BDB]/30 bg-[#F3F2FF] px-3.5 py-2 text-[14px] font-semibold text-[#4A3BC4] transition hover:bg-[#E4E1FF] disabled:opacity-60"
            >
              {guestLoading ? 'Opening…' : 'Try as Guest'}
            </button>
            <Link
              to="/login"
              className="py-2 text-[15px] font-semibold text-[#17152B] transition hover:text-[#4A3BC4]"
            >
              Login
            </Link>
            <Link
              to="/register"
              className="rounded-[10px] bg-[#5B4BDB] px-5 py-2.5 text-[15px] font-semibold text-white transition hover:-translate-y-0.5 hover:brightness-110"
            >
              Get Started
            </Link>
          </div>
        </nav>
      </header>

      <main id="top">
        {/* Hero */}
        <section className="mx-auto flex max-w-[1180px] flex-wrap items-center gap-14 px-6 pt-20 pb-24 lg:pt-[88px]">
          <div className="flex min-w-0 flex-1 basis-[420px] flex-col gap-6">
            <p className="kriya-mono text-[13px] font-medium uppercase tracking-[0.14em] text-[#4A3BC4]">
              Speak. Plan. Focus. Achieve.
            </p>
            <h1 className="kriya-heading text-[clamp(42px,5.6vw,70px)] font-extrabold text-[#17152B]">
              Stop procrastinating.
              <br />
              <span className="kriya-serif italic text-[1.12em] font-normal text-[#5B4BDB]">
                Start achieving.
              </span>
            </h1>
            <p className="max-w-[480px] text-lg text-[#55536B]">
              Speak your thoughts in Telugu, English, or both. Kriya AI turns them into actionable
              tasks, realistic daily plans and focused work sessions.
            </p>
            <div className="flex flex-wrap gap-3">
              <Link
                to="/register"
                className="rounded-xl bg-[#5B4BDB] px-7 py-3.5 text-[15px] font-semibold text-white transition hover:-translate-y-0.5 hover:brightness-110"
              >
                Get Started
              </Link>
              <a
                href="#demo"
                className="rounded-xl border border-[#CFCBEA] px-7 py-3.5 text-[15px] font-semibold text-[#17152B] transition hover:-translate-y-0.5 hover:bg-[#F6F5FC]"
              >
                See How It Works
              </a>
            </div>
            <p className="text-[13px] text-[#55536B]">Powered by Sarvam AI.</p>
          </div>

          <figure className="m-0 flex min-w-0 flex-1 basis-[480px] flex-col gap-2.5">
            <div className="flex flex-col gap-3.5 rounded-[22px] border border-[#E2DFF3] bg-[#F6F5FC] p-4.5 shadow-[0_30px_70px_rgba(50,38,140,0.14)]">
              <div className="flex items-center justify-between text-[13px]">
                <strong className="text-[15px] text-[#17152B]">Today</strong>
                <span className="text-[#55536B]">1 of 3 tasks done</span>
              </div>
              <div
                role="img"
                aria-label="Daily progress: 1 of 3 tasks"
                className="h-1.5 rounded-full bg-[#E2DFF3]"
              >
                <div className="h-1.5 w-1/3 rounded-full bg-[#5B4BDB]" />
              </div>

              <div className="flex items-center gap-3 rounded-[14px] border border-[#E2DFF3] bg-white p-3.5">
                <div aria-hidden="true" className="flex h-7 items-center gap-[3px]">
                  <span className="kriya-bar h-3.5" />
                  <span className="kriya-bar h-7" style={{ animationDelay: '-0.4s' }} />
                  <span className="kriya-bar h-5" style={{ animationDelay: '-0.8s' }} />
                  <span className="kriya-bar h-6.5" style={{ animationDelay: '-0.2s' }} />
                  <span className="kriya-bar h-3" style={{ animationDelay: '-0.6s' }} />
                </div>
                <div className="min-w-0">
                  <div className="kriya-mono text-[11px] font-semibold uppercase tracking-wider text-[#B42355]">
                    ● Recording
                  </div>
                  <div className="kriya-serif truncate text-[18px] italic text-[#17152B]">
                    “Repu morning Java practice cheyali…”
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap gap-3.5">
                <div className="flex flex-1 basis-[210px] flex-col gap-2">
                  <strong className="text-[13px] text-[#17152B]">Extracted tasks</strong>
                  <div className="rounded-xl border border-[#E2DFF3] bg-white p-3 text-sm text-[#17152B]">
                    Java practice
                    <div className="kriya-mono text-[11px] text-[#55536B]">45 min · High</div>
                  </div>
                  <div className="rounded-xl border border-[#E2DFF3] bg-white p-3 text-sm text-[#17152B]">
                    Complete project
                    <div className="kriya-mono text-[11px] text-[#55536B]">90 min · High</div>
                  </div>
                  <div className="rounded-xl border border-[#E2DFF3] bg-white p-3 text-sm text-[#55536B]">
                    <s>Review notes</s>
                    <div className="text-xs">Done</div>
                  </div>
                </div>

                <div className="flex flex-1 basis-[210px] flex-col gap-2">
                  <strong className="text-[13px] text-[#17152B]">Today’s timeline</strong>
                  <div className="flex gap-2.5 text-xs">
                    <span className="kriya-mono w-11 text-[#55536B]">8:00</span>
                    <div className="flex-1 rounded-lg bg-[#E9E7F4] px-2.5 py-2 text-[#55536B]">
                      Review notes
                    </div>
                  </div>
                  <div className="flex gap-2.5 text-xs">
                    <span className="kriya-mono w-11 text-[#55536B]">9:00</span>
                    <div className="flex-1 rounded-lg bg-[#5B4BDB] px-2.5 py-3.5 text-white">
                      Java practice
                    </div>
                  </div>
                  <div className="flex gap-2.5 text-xs">
                    <span className="kriya-mono w-11 text-[#55536B]">18:00</span>
                    <div className="flex-1 rounded-lg bg-[#E3DFFC] px-2.5 py-6 text-[#17152B]">
                      Complete project
                    </div>
                  </div>
                </div>
              </div>
            </div>
            <figcaption className="text-center text-xs text-[#55536B]">
              Illustrative product preview with sample data
            </figcaption>
          </figure>
        </section>

        {/* Interactive Demo Strip */}
        <section id="demo" className="kriya-reveal bg-[#F6F5FC] px-6 py-24">
          <div className="mx-auto flex max-w-[1180px] flex-col gap-10">
            <div className="flex flex-col gap-2.5">
              <h2 className="kriya-heading text-[clamp(30px,3.6vw,44px)] font-bold text-[#17152B]">
                From thoughts to action, in seconds.
              </h2>
              <p className="text-[#55536B]">
                An illustrative example. Select a priority to change it.
              </p>
            </div>

            <div className="grid grid-cols-[repeat(auto-fit,minmax(min(100%,300px),1fr))] gap-5">
              <div className="flex flex-col gap-4.5 rounded-[18px] border border-[#E2DFF3] bg-white p-6">
                <h3 className="kriya-heading text-lg font-bold text-[#17152B]">1. Speak naturally</h3>
                <p className="kriya-serif text-[26px] italic leading-[1.35] text-[#17152B]">
                  “Repu morning Java practice cheyali, evening project complete cheyali.”
                </p>
                <p className="kriya-mono text-[12px] text-[#55536B]">Telugu and English, mixed</p>
              </div>

              <div className="flex flex-col gap-3.5 rounded-[18px] border border-[#E2DFF3] bg-white p-6">
                <h3 className="kriya-heading text-lg font-bold text-[#17152B]">
                  2. Kriya AI understands
                </h3>
                <div className="flex items-center justify-between gap-2.5 rounded-xl border border-[#E2DFF3] p-3.5">
                  <div>
                    <strong className="text-[#17152B]">Java practice</strong>
                    <div className="text-[13px] text-[#55536B]">Suggested: 45 min</div>
                  </div>
                  <button
                    type="button"
                    onClick={() => setPrioAIdx((i) => (i + 1) % 3)}
                    aria-label="Change priority of Java practice"
                    className="min-h-11 rounded-[10px] border border-[#CFCBEA] bg-[#F6F5FC] px-3.5 text-sm font-semibold text-[#35299A] transition hover:bg-[#EEECFC]"
                  >
                    {prioA}
                  </button>
                </div>

                <div className="flex items-center justify-between gap-2.5 rounded-xl border border-[#E2DFF3] p-3.5">
                  <div>
                    <strong className="text-[#17152B]">Complete project</strong>
                    <div className="text-[13px] text-[#55536B]">Suggested: 90 min</div>
                  </div>
                  <button
                    type="button"
                    onClick={() => setPrioBIdx((i) => (i + 1) % 3)}
                    aria-label="Change priority of Complete project"
                    className="min-h-11 rounded-[10px] border border-[#CFCBEA] bg-[#F6F5FC] px-3.5 text-sm font-semibold text-[#35299A] transition hover:bg-[#EEECFC]"
                  >
                    {prioB}
                  </button>
                </div>
              </div>

              <div className="flex flex-col gap-3.5 rounded-[18px] border border-[#E2DFF3] bg-white p-6">
                <h3 className="kriya-heading text-lg font-bold text-[#17152B]">
                  3. Your day is planned
                </h3>
                <div className="flex flex-col gap-3.5 border-l-2 border-[#CFCBEA] pl-4">
                  <div>
                    <div className="kriya-mono text-[12px] text-[#55536B]">9:00 – 9:45 AM</div>
                    <div className="rounded-[10px] bg-[#5B4BDB] p-3 text-sm text-white">
                      Java practice · {prioA}
                    </div>
                  </div>
                  <div className="kriya-mono text-[12px] text-[#55536B]">Open time</div>
                  <div>
                    <div className="kriya-mono text-[12px] text-[#55536B]">6:00 – 7:30 PM</div>
                    <div className="rounded-[10px] bg-[#E3DFFC] px-3 py-4.5 text-sm text-[#17152B]">
                      Complete project · {prioB}
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Why Kriya */}
        <section
          id="why"
          className="kriya-reveal mx-auto flex max-w-[1180px] flex-wrap gap-12 px-6 py-[104px]"
        >
          <h2 className="kriya-heading flex-1 basis-[340px] text-[clamp(30px,3.4vw,42px)] font-bold text-[#17152B]">
            Your problem isn’t laziness. Sometimes,{' '}
            <span className="kriya-serif italic text-[1.12em] font-normal text-[#5B4BDB]">
              getting started
            </span>{' '}
            is the hardest part.
          </h2>
          <div className="flex min-w-0 flex-2 basis-[520px] flex-col">
            {[
              [
                'Too many tasks in your head',
                'Say them once. Structured task capture holds them for you.',
              ],
              [
                'Unclear priorities',
                'Each task gets a priority you can change, so planning starts with what matters.',
              ],
              [
                'Unrealistic schedules',
                'Plans fit your available time. If something slips, reschedule it.',
              ],
              [
                'Difficulty starting important work',
                'A focus session opens with one task and one small first step.',
              ],
            ].map(([heading, body], idx) => (
              <div
                key={heading}
                className={`flex flex-wrap gap-x-8 gap-y-2 border-t border-[#E2DFF3] py-5.5 ${
                  idx === 3 ? 'border-b' : ''
                }`}
              >
                <h3 className="kriya-heading flex-1 basis-[220px] text-[19px] font-bold text-[#17152B]">
                  {heading}
                </h3>
                <p className="flex-1 basis-[260px] text-[#55536B]">{body}</p>
              </div>
            ))}
          </div>
        </section>

        {/* Features Bento */}
        <section id="features" className="bg-[#F6F5FC] px-6 py-24">
          <div className="mx-auto flex max-w-[1180px] flex-col gap-10">
            <h2 className="kriya-heading text-[clamp(30px,3.6vw,44px)] font-bold text-[#17152B]">
              Everything between a thought and done.
            </h2>

            <div className="flex flex-wrap gap-5">
              <article className="kriya-reveal flex min-w-0 flex-2 basis-[540px] flex-col gap-3.5 rounded-[20px] border border-[#E2DFF3] bg-white p-7 transition hover:-translate-y-0.5 hover:shadow-[0_14px_32px_rgba(40,30,110,0.10)]">
                <h3 className="kriya-heading text-[22px] font-bold">Multilingual Voice Capture</h3>
                <p className="text-[#55536B]">
                  Speak naturally in Telugu, English or a mixture of both.
                </p>
                <div className="mt-auto flex items-center gap-4 rounded-[14px] bg-[#F6F5FC] p-4.5">
                  <span
                    aria-hidden="true"
                    className="flex h-13 w-13 shrink-0 items-center justify-center rounded-full bg-[#5B4BDB]"
                  >
                    <svg
                      width="22"
                      height="22"
                      viewBox="0 0 24 24"
                      fill="none"
                      stroke="#fff"
                      strokeWidth="2"
                      strokeLinecap="round"
                    >
                      <rect x="9" y="3" width="6" height="11" rx="3" />
                      <path d="M5 11a7 7 0 0 0 14 0M12 18v3" />
                    </svg>
                  </span>
                  <div>
                    <div className="text-xs text-[#55536B]">Transcript preview</div>
                    <div className="text-sm text-[#17152B]">Repu morning Java practice cheyali</div>
                  </div>
                </div>
              </article>

              <article className="kriya-reveal flex min-w-0 flex-1 basis-[340px] flex-col gap-3.5 rounded-[20px] border border-[#E2DFF3] bg-white p-7 transition hover:-translate-y-0.5 hover:shadow-[0_14px_32px_rgba(40,30,110,0.10)]">
                <h3 className="kriya-heading text-[22px] font-bold">AI Task Extraction</h3>
                <p className="text-[#55536B]">
                  Turn unstructured thoughts into actionable, editable tasks.
                </p>
                <div className="mt-auto flex flex-col gap-2 text-sm">
                  <div className="rounded-[10px] bg-[#F6F5FC] px-3 py-2.5 text-[#17152B]">
                    “evening project complete cheyali”
                  </div>
                  <div aria-hidden="true" className="text-center text-[#5B4BDB]">
                    ↓
                  </div>
                  <div className="rounded-[10px] border border-[#5B4BDB] px-3 py-2.5 text-[#17152B]">
                    <strong>Complete project</strong>
                    <div className="text-xs text-[#55536B]">Evening · 90 min</div>
                  </div>
                </div>
              </article>

              <article className="kriya-reveal flex min-w-0 flex-1 basis-[340px] flex-col gap-3.5 rounded-[20px] border border-[#E2DFF3] bg-white p-7 transition hover:-translate-y-0.5 hover:shadow-[0_14px_32px_rgba(40,30,110,0.10)]">
                <h3 className="kriya-heading text-[22px] font-bold">Intelligent Daily Planner</h3>
                <p className="text-[#55536B]">
                  Realistic schedules based on priorities, deadlines and available time.
                </p>
                <div className="mt-auto flex flex-col gap-1.5 text-[13px]">
                  <div className="rounded-lg bg-[#5B4BDB] p-2.5 text-white">9:00 · Java practice</div>
                  <div className="rounded-lg border border-dashed border-[#CFCBEA] p-2.5 text-[#55536B]">
                    13:00 · Break
                  </div>
                  <div className="rounded-lg bg-[#E3DFFC] px-2.5 py-4.5 text-[#17152B]">
                    18:00 · Complete project
                  </div>
                </div>
              </article>

              <article className="kriya-reveal flex min-w-0 flex-2 basis-[540px] flex-col gap-3.5 rounded-[20px] border border-[#E2DFF3] bg-white p-7 transition hover:-translate-y-0.5 hover:shadow-[0_14px_32px_rgba(40,30,110,0.10)]">
                <h3 className="kriya-heading text-[22px] font-bold">Focus Mode</h3>
                <p className="text-[#55536B]">
                  Start working on one clear task with a focus timer.
                </p>
                <div className="mt-auto flex flex-wrap items-center gap-6 rounded-[14px] bg-[#17142F] p-5.5 text-white">
                  <div className="kriya-mono text-5xl font-semibold">25:00</div>
                  <div>
                    <div className="text-xs text-[#BDB6F5]">First step</div>
                    <div>Open your Java editor and pick one problem</div>
                  </div>
                </div>
              </article>

              <article className="kriya-reveal flex min-w-0 flex-2 basis-[540px] flex-col gap-3.5 rounded-[20px] border border-[#E2DFF3] bg-white p-7 transition hover:-translate-y-0.5 hover:shadow-[0_14px_32px_rgba(40,30,110,0.10)]">
                <h3 className="kriya-heading text-[22px] font-bold">Smart Rescheduling</h3>
                <p className="text-[#55536B]">
                  Find suitable new time slots for unfinished tasks.
                </p>
                <div className="mt-auto flex flex-wrap gap-3.5 text-sm">
                  <div className="flex-1 basis-[200px] rounded-xl bg-[#F6F5FC] p-4">
                    <div className="text-xs text-[#55536B]">Before</div>
                    <s>Today 6:00 PM</s>
                    <div>Complete project · unfinished</div>
                  </div>
                  <div className="flex-1 basis-[200px] rounded-xl border border-[#5B4BDB] p-4">
                    <div className="text-xs font-semibold text-[#4A3BC4]">After</div>
                    <strong>Tomorrow 10:00 AM</strong>
                    <div>Complete project · rescheduled</div>
                  </div>
                </div>
              </article>

              <article className="kriya-reveal flex min-w-0 flex-1 basis-[340px] flex-col gap-3.5 rounded-[20px] border border-[#E2DFF3] bg-white p-7 transition hover:-translate-y-0.5 hover:shadow-[0_14px_32px_rgba(40,30,110,0.10)]">
                <h3 className="kriya-heading text-[22px] font-bold">Daily Voice Briefing</h3>
                <p className="text-[#55536B]">
                  Listen to your plan in Telugu or English, using Sarvam text-to-speech.
                </p>
                <div className="mt-auto flex flex-col gap-2.5 rounded-[14px] bg-[#F6F5FC] p-4">
                  <div className="flex items-center gap-3">
                    <button
                      type="button"
                      onClick={() => setAudioPreviewOn((v) => !v)}
                      aria-label={audioPreviewOn ? 'Pause briefing preview' : 'Play briefing preview'}
                      className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-[#5B4BDB] text-base text-white transition hover:brightness-110"
                    >
                      {audioPreviewOn ? '❚❚' : '▶'}
                    </button>
                    <div className="h-1.5 flex-1 rounded-full bg-[#E2DFF3]">
                      <div
                        className="h-1.5 rounded-full bg-[#5B4BDB] transition-all duration-300"
                        style={{ width: audioPreviewOn ? '60%' : '8%' }}
                      />
                    </div>
                  </div>
                  <p className="kriya-serif text-[19px] italic text-[#17152B]">
                    “Good morning. First up: Java practice at 9.”
                  </p>
                  <p className="text-xs text-[#55536B]">Player preview — sign in for live audio</p>
                </div>
              </article>
            </div>
          </div>
        </section>

        {/* How It Works */}
        <section
          id="how"
          className="kriya-reveal mx-auto flex max-w-[1180px] flex-col gap-10 px-6 py-[104px]"
        >
          <h2 className="kriya-heading text-[clamp(30px,3.6vw,44px)] font-bold text-[#17152B]">
            How it works
          </h2>
          <ol className="m-0 grid list-none grid-cols-[repeat(auto-fit,minmax(min(100%,240px),1fr))] gap-7 p-0">
            <li className="border-t-2 border-[#5B4BDB] pt-5">
              <svg aria-hidden="true" width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#5B4BDB" strokeWidth="1.8" strokeLinecap="round">
                <rect x="9" y="3" width="6" height="11" rx="3" />
                <path d="M5 11a7 7 0 0 0 14 0M12 18v3" />
              </svg>
              <h3 className="kriya-heading mt-3 text-[22px] font-bold">Speak</h3>
              <p className="mt-1 text-[#55536B]">Say what’s on your mind.</p>
            </li>
            <li className="border-t-2 border-[#5B4BDB] pt-5">
              <svg aria-hidden="true" width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#5B4BDB" strokeWidth="1.8" strokeLinecap="round">
                <path d="M4 6h16M4 12h10M4 18h13" />
              </svg>
              <h3 className="kriya-heading mt-3 text-[22px] font-bold">Understand</h3>
              <p className="mt-1 text-[#55536B]">Get clear, editable tasks.</p>
            </li>
            <li className="border-t-2 border-[#5B4BDB] pt-5">
              <svg aria-hidden="true" width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#5B4BDB" strokeWidth="1.8" strokeLinecap="round">
                <rect x="4" y="5" width="16" height="15" rx="2" />
                <path d="M8 3v4M16 3v4M4 10h16" />
              </svg>
              <h3 className="kriya-heading mt-3 text-[22px] font-bold">Plan</h3>
              <p className="mt-1 text-[#55536B]">See your day laid out.</p>
            </li>
            <li className="border-t-2 border-[#5B4BDB] pt-5">
              <svg aria-hidden="true" width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#5B4BDB" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
                <circle cx="12" cy="12" r="9" />
                <path d="M8 12l3 3 5-6" />
              </svg>
              <h3 className="kriya-heading mt-3 text-[22px] font-bold">Achieve</h3>
              <p className="mt-1 text-[#55536B]">Focus on one task and finish.</p>
            </li>
          </ol>
        </section>

        {/* Multilingual Section */}
        <section className="kriya-reveal bg-[#EEECFC] px-6 py-24">
          <div className="mx-auto flex max-w-[920px] flex-col items-center gap-6 text-center">
            <h2 className="kriya-heading text-[clamp(30px,3.6vw,44px)] font-bold text-[#17152B]">
              Productivity in your own language.
            </h2>
            <p className="text-[#46435F]">
              Say it in Telugu, English or both. All three lead to the same task.
            </p>
            <div className="grid w-full grid-cols-[repeat(auto-fit,minmax(min(100%,260px),1fr))] gap-4 text-left">
              <div className="rounded-[14px] bg-white p-5">
                <div className="kriya-mono text-[11px] font-semibold uppercase tracking-wider text-[#4A3BC4]">
                  Telugu
                </div>
                <p lang="te" className="kriya-telugu mt-1.5 text-[24px] leading-relaxed text-[#17152B]">
                  రేపు ఉదయం జావా ప్రాక్టీస్ చేయాలి.
                </p>
              </div>
              <div className="rounded-[14px] bg-white p-5">
                <div className="kriya-mono text-[11px] font-semibold uppercase tracking-wider text-[#4A3BC4]">
                  English
                </div>
                <p className="kriya-serif mt-1.5 text-[22px] italic text-[#17152B]">
                  I need to practice Java tomorrow morning.
                </p>
              </div>
              <div className="rounded-[14px] bg-white p-5">
                <div className="kriya-mono text-[11px] font-semibold uppercase tracking-wider text-[#4A3BC4]">
                  Mixed-language
                </div>
                <p className="kriya-serif mt-1.5 text-[22px] italic text-[#17152B]">
                  Repu morning Java practice cheyali.
                </p>
              </div>
            </div>
            <div aria-hidden="true" className="text-[26px] text-[#5B4BDB]">
              ↓
            </div>
            <div className="rounded-[14px] bg-[#5B4BDB] px-7 py-4.5 text-white">
              <strong className="text-lg">Java practice</strong>
              <div className="text-sm text-indigo-100">Tomorrow · Morning</div>
            </div>
            <p className="text-sm text-[#46435F]">
              Multilingual understanding, transcription and voice synthesis are powered by Sarvam AI.
            </p>
          </div>
        </section>

        {/* Dark Focus Section */}
        <section className="kriya-reveal bg-[#100E24] px-6 py-28 text-white">
          <div className="mx-auto flex max-w-[1080px] flex-wrap items-center gap-14">
            <div className="flex flex-1 basis-[360px] flex-col gap-4.5">
              <h2 className="kriya-heading text-[clamp(34px,4.4vw,56px)] font-extrabold">
                One task.{' '}
                <span className="kriya-serif italic text-[1.12em] font-normal text-[#BDB6F5]">
                  Full attention.
                </span>
              </h2>
              <p className="text-lg text-[#C4C1E0]">
                No more deciding what to do next. Kriya shows the current task and its first small
                step, so all you have to do is begin.
              </p>
            </div>
            <div className="flex flex-1 basis-[360px] flex-col items-center gap-4.5 rounded-3xl border border-[#34305F] bg-[#1B1838] px-7 py-10 text-center">
              <div className="text-sm text-[#BDB6F5]">Current task</div>
              <h3 className="kriya-heading text-2xl font-bold">Java practice</h3>
              <div
                role="timer"
                aria-label="Focus countdown"
                className="kriya-mono text-[clamp(56px,7.5vw,84px)] font-semibold leading-none tracking-tight"
              >
                {mm}:{ss}
              </div>
              <div className="rounded-xl bg-[#27234C] px-4.5 py-3.5 text-[15px] text-slate-100">
                First step: open your editor and pick one array problem
              </div>
              <button
                type="button"
                onClick={toggleTimer}
                className="min-h-13 rounded-xl bg-[#8B7CF6] px-9 text-[15px] font-semibold text-[#100E24] transition hover:-translate-y-0.5 hover:brightness-110"
              >
                {timerRunning ? 'Pause' : 'Start Focus'}
              </button>
            </div>
          </div>
        </section>

        {/* Final CTA */}
        <section id="start" className="px-6 py-[104px]">
          <div className="mx-auto flex max-w-[1080px] flex-col items-center gap-5 rounded-[28px] bg-[#5B4BDB] px-7 py-18 text-center text-white">
            <h2 className="kriya-heading max-w-[720px] text-[clamp(30px,4vw,48px)] font-extrabold">
              Your next achievement starts with{' '}
              <span className="kriya-serif italic text-[1.12em] font-normal text-indigo-100">
                one action.
              </span>
            </h2>
            <p className="max-w-[560px] text-lg text-indigo-100">
              Stop carrying every task in your head. Let Kriya help you turn your thoughts into a
              plan.
            </p>
            <Link
              to="/register"
              className="rounded-xl bg-white px-8 py-4 text-[15px] font-semibold text-[#35299A] transition hover:-translate-y-0.5 hover:brightness-105"
            >
              Start with Kriya AI
            </Link>
          </div>
        </section>
      </main>

      {/* Footer */}
      <footer className="border-t border-[#E8E6F4] px-6 py-10">
        <div className="mx-auto flex max-w-[1180px] flex-wrap items-center justify-between gap-6">
          <div className="flex items-center gap-3">
            <KriyaLogo size="lg" showText={false} />
            <div>
              <strong className="kriya-heading text-[#17152B]">Kriya AI</strong>
              <div className="text-sm text-[#55536B]">Turn intentions into actions.</div>
            </div>
          </div>
          <div className="flex gap-6 text-sm font-medium">
            <a href="#features" className="py-3 text-[#4A3BC4] hover:text-[#35299A]">
              Features
            </a>
            <a href="#how" className="py-3 text-[#4A3BC4] hover:text-[#35299A]">
              How It Works
            </a>
            <Link to="/login" className="py-3 text-[#4A3BC4] hover:text-[#35299A]">
              Login
            </Link>
          </div>
          <p className="text-[13px] text-[#55536B]">Built for Sarvam Year-End Hackathon 2026.</p>
        </div>
      </footer>
    </div>
  );
}
