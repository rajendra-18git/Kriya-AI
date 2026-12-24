interface KriyaLogoProps {
  size?: 'sm' | 'md' | 'lg';
  showText?: boolean;
  showTelugu?: boolean;
  subtitle?: string;
}

const iconSizes = {
  sm: 'h-7 w-7',
  md: 'h-8 w-8',
  lg: 'h-10 w-10',
};

export function KriyaLogo({
  size = 'md',
  showText = true,
  showTelugu = false,
  subtitle,
}: KriyaLogoProps) {
  return (
    <div className="flex items-center gap-2.5">
      <svg
        viewBox="0 0 40 40"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className={`${iconSizes[size]} shrink-0`}
        aria-hidden="true"
      >
        <defs>
          <linearGradient id="kriya-brand-grad" x1="0" y1="0" x2="40" y2="40" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="#6366F1" />
            <stop offset="100%" stopColor="#8B5CF6" />
          </linearGradient>
        </defs>
        <rect width="40" height="40" rx="10" fill="url(#kriya-brand-grad)" />
        <path d="M12.5 10.5V29.5" stroke="#FFFFFF" strokeWidth="3.6" strokeLinecap="round" />
        <path
          d="M27.5 10.5L17.5 20L27.5 29.5"
          stroke="#FFFFFF"
          strokeWidth="3.6"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <circle cx="29.5" cy="20" r="2.2" fill="#E0E7FF" />
      </svg>

      {showText && (
        <div className="min-w-0">
          <div className="flex items-baseline gap-1.5">
            <span className={`${size === 'lg' ? 'text-xl' : 'text-base'} font-semibold tracking-tight text-slate-900 dark:text-slate-100`}>
              Kriya AI
            </span>
            {showTelugu && (
              <span className="text-xs font-medium text-indigo-600 dark:text-indigo-400">
                క్రియ
              </span>
            )}
          </div>
          {subtitle && (
            <p className="text-xs text-slate-500 dark:text-slate-400">{subtitle}</p>
          )}
        </div>
      )}
    </div>
  );
}
