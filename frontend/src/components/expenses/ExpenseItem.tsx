import { Eye, Pencil, Trash2 } from 'lucide-react';
import type { ExpenseResponse } from '../../types';
import { formatDate, formatINR } from '../../utils/format';
import { getCategoryIcon } from '../common/CategoryBadge';

interface ExpenseItemProps {
  expense: ExpenseResponse;
  groupName?: string;
  canModify?: boolean;
  onView?: (expense: ExpenseResponse) => void;
  onEdit?: (expense: ExpenseResponse) => void;
  onDelete?: (expense: ExpenseResponse) => void;
}

export function ExpenseItem({
  expense,
  groupName,
  canModify = false,
  onView,
  onEdit,
  onDelete,
}: ExpenseItemProps) {
  const Icon = getCategoryIcon(expense.category);

  return (
    <div className="flex flex-col gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4 transition-colors hover:border-slate-300 sm:flex-row sm:items-center sm:justify-between">
      <div className="flex min-w-0 items-center gap-3">
        <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-emerald-50 text-[#059669]">
          <Icon className="h-5 w-5" />
        </div>
        <div className="min-w-0">
          <p className="truncate text-sm font-semibold text-[#0F172A]">{expense.description}</p>
          <div className="mt-0.5 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-[#64748B]">
            {groupName && <span className="font-medium text-slate-700">{groupName}</span>}
            {groupName && <span>•</span>}
            <span>Paid by {expense.paidByUserName}</span>
            <span>•</span>
            <span>{formatDate(expense.createdAt)}</span>
            <span>•</span>
            <span className="uppercase">{expense.splitType}</span>
          </div>
        </div>
      </div>

      <div className="flex items-center justify-between gap-3 sm:justify-end">
        <div className="text-left sm:text-right">
          <p className="text-sm font-bold text-[#0F172A]">{formatINR(expense.amount)}</p>
          <p className="text-[11px] text-[#64748B]">
            {expense.splits.length} {expense.splits.length === 1 ? 'participant' : 'participants'}
          </p>
        </div>

        {(onView || (canModify && (onEdit || onDelete))) && (
          <div className="flex items-center gap-1">
            {onView && (
              <button
                type="button"
                onClick={() => onView(expense)}
                title="View details"
                className="rounded-lg p-1.5 text-[#64748B] hover:bg-slate-100 hover:text-[#0F172A]"
              >
                <Eye className="h-4 w-4" />
              </button>
            )}
            {canModify && onEdit && (
              <button
                type="button"
                onClick={() => onEdit(expense)}
                title="Edit expense"
                className="rounded-lg p-1.5 text-[#64748B] hover:bg-emerald-50 hover:text-[#059669]"
              >
                <Pencil className="h-4 w-4" />
              </button>
            )}
            {canModify && onDelete && (
              <button
                type="button"
                onClick={() => onDelete(expense)}
                title="Delete expense"
                className="rounded-lg p-1.5 text-[#64748B] hover:bg-rose-50 hover:text-rose-600"
              >
                <Trash2 className="h-4 w-4" />
              </button>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
