import type { LucideIcon } from 'lucide-react';
import { cn } from '../../utils/format';

interface SummaryCardProps {
  title: string;
  value: string;
  subtitle?: string;
  icon: LucideIcon;
  tone?: 'default' | 'positive' | 'negative' | 'emerald';
}

const TONE_STYLES = {
  default: 'bg-slate-100 text-slate-600',
  positive: 'bg-emerald-50 text-emerald-600',
  negative: 'bg-rose-50 text-rose-600',
  emerald: 'bg-emerald-50 text-emerald-700',
};

const VALUE_STYLES = {
  default: 'text-[#0F172A]',
  positive: 'text-emerald-600',
  negative: 'text-rose-600',
  emerald: 'text-[#0F172A]',
};

export function SummaryCard({ title, value, subtitle, icon: Icon, tone = 'default' }: SummaryCardProps) {
  return (
    <div className="rounded-xl border border-[#E2E8F0] bg-white p-5 shadow-xs transition-shadow hover:shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-xs font-medium uppercase tracking-wide text-[#64748B]">{title}</p>
          <p className={cn('mt-2 truncate text-2xl font-bold tracking-tight', VALUE_STYLES[tone])}>
            {value}
          </p>
          {subtitle && <p className="mt-1 text-xs text-[#64748B]">{subtitle}</p>}
        </div>
        <div className={cn('flex h-10 w-10 shrink-0 items-center justify-center rounded-lg', TONE_STYLES[tone])}>
          <Icon className="h-5 w-5" />
        </div>
      </div>
    </div>
  );
}
