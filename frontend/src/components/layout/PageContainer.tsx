import type { ReactNode } from 'react';
import { cn } from '../../utils/format';

export function PageContainer({
  children,
  className,
}: {
  children: ReactNode;
  className?: string;
}) {
  return (
    <div className={cn('mx-auto w-full max-w-7xl space-y-6 p-4 pb-24 sm:p-6 lg:pb-8', className)}>
      {children}
    </div>
  );
}
