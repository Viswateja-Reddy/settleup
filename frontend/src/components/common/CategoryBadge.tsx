import {
  Car,
  Film,
  Home,
  Plane,
  Receipt,
  ShoppingBag,
  Utensils,
  Zap,
  type LucideIcon,
} from 'lucide-react';
import { cn } from '../../utils/format';

const CATEGORY_META: Record<string, { icon: LucideIcon; color: string }> = {
  Food: { icon: Utensils, color: 'bg-amber-50 text-amber-700' },
  Travel: { icon: Plane, color: 'bg-sky-50 text-sky-700' },
  Shopping: { icon: ShoppingBag, color: 'bg-pink-50 text-pink-700' },
  Transport: { icon: Car, color: 'bg-indigo-50 text-indigo-700' },
  Accommodation: { icon: Home, color: 'bg-emerald-50 text-emerald-700' },
  Entertainment: { icon: Film, color: 'bg-violet-50 text-violet-700' },
  Utilities: { icon: Zap, color: 'bg-yellow-50 text-yellow-700' },
  Other: { icon: Receipt, color: 'bg-slate-100 text-slate-700' },
};

export function getCategoryIcon(category: string | null | undefined): LucideIcon {
  const key = category && CATEGORY_META[category] ? category : 'Other';
  return CATEGORY_META[key].icon;
}

export function CategoryBadge({ category }: { category: string | null | undefined }) {
  const label = category || 'Other';
  const meta = CATEGORY_META[label] ?? CATEGORY_META.Other;
  const Icon = meta.icon;

  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-medium',
        meta.color
      )}
    >
      <Icon className="h-3 w-3" />
      {label}
    </span>
  );
}
