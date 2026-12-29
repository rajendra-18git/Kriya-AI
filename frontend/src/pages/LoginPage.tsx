import { FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { ErrorBanner } from '../components/Feedback';

function KriyaAuthMark({ size = 48 }: { size?: number }) {
  return (
    <svg
      className="kriya-auth-logo shrink-0"
      width={size}
      height={size}
      viewBox="0 0 48 48"
      aria-hidden="true"
    >
      <rect width="48" height="48" rx="12" fill="#7c5cf6" />
      <path
        d="M15 13v22M31 13L20 24l11 11"
        stroke="#fff"
        strokeWidth="4"
        fill="none"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="35" cy="24" r="2.5" fill="#fff" />
    </svg>
  );
}

export function LoginPage() {
  const { login, loginAsGuest } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showForgotNote, setShowForgotNote] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [guestLoading, setGuestLoading] = useState(false);

  async function handleGuestLogin() {
    setError(null);
    setGuestLoading(true);
    try {
      await loginAsGuest();
      navigate('/dashboard', { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to start guest session');
    } finally {
      setGuestLoading(false);
    }
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await login(email, password);
      navigate('/', { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to sign in');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="relative flex min-h-screen flex-wrap overflow-hidden bg-white text-[#0f172a] dark:bg-slate-950 dark:text-slate-100">
      <div className="kriya-auth-bg" aria-hidden="true">
        <i />
        <i />
        <i />
      </div>

      {/* Desktop left brand & voice-to-task preview panel */}
      <section className="relative z-10 hidden flex-1 basis-[560px] flex-col justify-between gap-10 bg-[#f3f2ff] px-16 py-14 dark:bg-slate-900/70 lg:flex">
        <Link
          to="/"
          className="inline-flex w-fit items-center gap-3 rounded-lg focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-[#4338ca]"
        >
          <KriyaAuthMark size={48} />
          <span className="kriya-heading text-2xl font-bold text-[#0f172a] dark:text-white">
            Kriya AI
          </span>
          <span lang="te" className="text-lg text-[#4338ca] dark:text-indigo-300">
            క్రియ
          </span>
        </Link>

        <div className="flex max-w-[560px] flex-col gap-8">
          <div className="kriya-auth-rise flex flex-col gap-3">
            <h2 className="kriya-heading m-0 text-[48px] font-bold leading-[1.12] text-[#0f172a] dark:text-white">
              Turn intentions into actions.
            </h2>
            <p className="m-0 text-lg leading-[1.6] text-[#475569] dark:text-slate-300">
              Speak in Telugu, English, or a mix of both.
            </p>
          </div>

          <div className="flex flex-col gap-3">
            <div className="kriya-auth-said inline-flex w-fit items-center gap-3.5 rounded-2xl bg-[#e4e1ff] px-5 py-4 text-[#0f172a] dark:bg-indigo-950/80 dark:text-indigo-50">
              <svg
                width="22"
                height="22"
                viewBox="0 0 24 24"
                fill="none"
                stroke="#4338ca"
                strokeWidth="2"
                strokeLinecap="round"
                className="shrink-0 dark:stroke-indigo-300"
                aria-hidden="true"
              >
                <rect x="9" y="3" width="6" height="11" rx="3" />
                <path d="M5 11a7 7 0 0014 0M12 18v3" />
              </svg>
              <span className="text-lg">
                “<span lang="te">రేపు ఉదయం 10 గంటలకు</span> project review{' '}
                <span lang="te">పెట్టు</span>”
              </span>
              <span className="kriya-auth-wave" aria-hidden="true">
                <i />
                <i />
                <i />
                <i />
              </span>
            </div>

            <div className="kriya-auth-task flex items-center gap-4 rounded-2xl border border-[#d9d6f5] bg-white px-5 py-[18px] shadow-xs dark:border-indigo-500/30 dark:bg-slate-900">
              <span
                className="h-6 w-6 shrink-0 rounded-[7px] border-2 border-[#818cf8]"
                aria-hidden="true"
              />
              <div className="flex flex-col gap-1">
                <span className="text-[17px] font-medium text-[#0f172a] dark:text-slate-100">
                  Project review
                </span>
                <span className="text-sm text-[#526077] dark:text-slate-400">
                  Tomorrow, 10:00 AM · added to your schedule
                </span>
              </div>
            </div>
          </div>
        </div>

        <p className="m-0 text-sm text-[#526077] dark:text-slate-400">Powered by Sarvam AI</p>
      </section>

      {/* Sign in form panel (shared desktop & mobile) */}
      <main className="relative z-10 flex flex-1 basis-[480px] flex-col items-center justify-center gap-8 px-6 py-10 sm:px-8 lg:py-14">
        <div className="w-full max-w-[400px]">
          {/* Mobile brand header */}
          <Link
            to="/"
            className="kriya-auth-rise mb-8 inline-flex items-center gap-3 rounded-lg focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-[#4338ca] lg:hidden"
          >
            <KriyaAuthMark size={44} />
            <div className="flex flex-col">
              <span className="kriya-heading text-xl font-bold text-[#0f172a] dark:text-white">
                Kriya AI{' '}
                <span
                  lang="te"
                  className="text-[15px] font-normal text-[#4338ca] dark:text-indigo-300"
                >
                  క్రియ
                </span>
              </span>
              <span className="text-[13px] text-[#526077] dark:text-slate-400">
                Turn intentions into actions.
              </span>
            </div>
          </Link>

          <form
            onSubmit={handleSubmit}
            className="kriya-auth-rise kriya-auth-d2 flex w-full flex-col gap-[18px] lg:gap-5"
          >
            <div className="flex flex-col gap-2 lg:mb-2">
              <h1 className="kriya-heading m-0 text-[30px] font-bold text-[#0f172a] dark:text-white lg:text-[34px]">
                Welcome back
              </h1>
              <p className="m-0 text-[15px] leading-normal text-[#526077] dark:text-slate-400 lg:text-base">
                Sign in to your workspace and daily schedule.
              </p>
            </div>

            {error && <ErrorBanner message={error} />}

            <div className="flex flex-col gap-2">
              <label
                htmlFor="email"
                className="text-[15px] font-medium text-[#334155] dark:text-slate-300"
              >
                Email
              </label>
              <input
                id="email"
                type="email"
                required
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="you@example.com"
                className="h-[52px] w-full rounded-xl border border-[#7c8aa5] bg-white px-4 text-base text-[#0f172a] placeholder-[#64748b] outline-none focus-visible:border-[#4338ca] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#4338ca] dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100 dark:placeholder-slate-500"
              />
            </div>

            <div className="flex flex-col gap-2">
              <div className="flex items-center justify-between">
                <label
                  htmlFor="password"
                  className="text-[15px] font-medium text-[#334155] dark:text-slate-300"
                >
                  Password
                </label>
                <button
                  type="button"
                  onClick={() => setShowForgotNote((prev) => !prev)}
                  className="text-sm text-[#4338ca] hover:text-[#312e81] hover:underline focus-visible:rounded focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#4338ca] dark:text-indigo-400 dark:hover:text-indigo-300"
                >
                  Forgot password?
                </button>
              </div>
              <div className="flex h-[52px] items-center rounded-xl border border-[#7c8aa5] bg-white focus-within:border-[#4338ca] focus-within:outline-2 focus-within:outline-offset-2 focus-within:outline-[#4338ca] dark:border-slate-700 dark:bg-slate-900">
                <input
                  id="password"
                  type={showPassword ? 'text' : 'password'}
                  required
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter your password"
                  className="h-[46px] min-w-0 flex-1 border-0 bg-transparent px-4 text-base text-[#0f172a] placeholder-[#64748b] outline-none dark:text-slate-100 dark:placeholder-slate-500"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  className="mr-1 h-11 min-w-16 rounded-lg border-0 bg-transparent text-sm font-medium text-[#4338ca] hover:text-[#312e81] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#4338ca] dark:text-indigo-400 dark:hover:text-indigo-300"
                >
                  {showPassword ? 'Hide' : 'Show'}
                </button>
              </div>
              {showForgotNote && (
                <p className="m-0 rounded-lg bg-[#f3f2ff] px-3 py-2 text-xs text-[#4338ca] dark:bg-indigo-950/60 dark:text-indigo-200">
                  Self-service password reset is not enabled yet. Please contact your workspace
                  administrator or create a new account.
                </p>
              )}
            </div>

            <button
              type="submit"
              disabled={submitting || guestLoading}
              className="kriya-auth-go mt-1 h-[52px] w-full rounded-xl border-0 bg-[#4f39f6] text-[17px] font-bold text-white hover:bg-[#4338ca] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#4338ca] disabled:cursor-not-allowed disabled:opacity-60"
            >
              {submitting ? 'Signing in…' : 'Sign in'}
            </button>

            <button
              type="button"
              disabled={submitting || guestLoading}
              onClick={handleGuestLogin}
              className="h-[48px] w-full rounded-xl border border-[#7c8aa5] bg-white text-[15px] font-semibold text-[#334155] transition hover:border-[#4338ca] hover:bg-[#f3f2ff] hover:text-[#4338ca] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#4338ca] disabled:cursor-not-allowed disabled:opacity-60 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
            >
              {guestLoading ? 'Opening guest workspace…' : 'Continue as Guest'}
            </button>

            <p className="m-0 mt-1 text-center text-[15px] text-[#526077] dark:text-slate-400 lg:mt-2">
              Don’t have an account?{' '}
              <Link
                to="/register"
                className="font-medium text-[#4338ca] hover:text-[#312e81] hover:underline focus-visible:rounded focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#4338ca] dark:text-indigo-400 dark:hover:text-indigo-300"
              >
                Create one
              </Link>
            </p>
          </form>
        </div>
      </main>
    </div>
  );
}
