import { cn } from '../../utils/format';

export function LoadingSkeleton({ className }: { className?: string }) {
  return <div className={cn('animate-pulse rounded-lg bg-slate-200/70', className)} />;
}

export function CardGridSkeleton({ count = 4 }: { count?: number }) {
  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} className="rounded-xl border border-[#E2E8F0] bg-white p-5">
          <LoadingSkeleton className="h-3.5 w-24" />
          <LoadingSkeleton className="mt-3 h-7 w-32" />
          <LoadingSkeleton className="mt-2 h-3 w-20" />
        </div>
      ))}
    </div>
  );
}

export function ListSkeleton({ rows = 4 }: { rows?: number }) {
  return (
    <div className="space-y-3">
      {Array.from({ length: rows }).map((_, i) => (
        <div
          key={i}
          className="flex items-center justify-between rounded-xl border border-[#E2E8F0] bg-white p-4"
        >
          <div className="flex items-center gap-3">
            <LoadingSkeleton className="h-10 w-10 rounded-full" />
            <div className="space-y-2">
              <LoadingSkeleton className="h-4 w-40" />
              <LoadingSkeleton className="h-3 w-24" />
            </div>
          </div>
          <LoadingSkeleton className="h-5 w-20" />
        </div>
      ))}
    </div>
  );
}
