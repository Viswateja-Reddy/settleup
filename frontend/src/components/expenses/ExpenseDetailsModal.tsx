import { X } from 'lucide-react';
import type { ExpenseResponse } from '../../types';
import { formatDateTime, formatINR } from '../../utils/format';
import { CategoryBadge } from '../common/CategoryBadge';
import { MemberAvatar } from '../common/MemberAvatar';

interface ExpenseDetailsModalProps {
  expense: ExpenseResponse | null;
  groupName?: string;
  onClose: () => void;
}

export function ExpenseDetailsModal({ expense, groupName, onClose }: ExpenseDetailsModalProps) {
  if (!expense) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-[1px]">
      <div className="w-full max-w-lg rounded-xl border border-[#E2E8F0] bg-white p-6 shadow-xl">
        <div className="flex items-start justify-between gap-3 border-b border-[#E2E8F0] pb-4">
          <div>
            <CategoryBadge category={expense.category} />
            <h3 className="mt-2 text-lg font-bold text-[#0F172A]">{expense.description}</h3>
            {groupName && <p className="text-xs text-[#64748B]">{groupName}</p>}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="rounded-lg p-1.5 text-[#64748B] hover:bg-slate-100 hover:text-[#0F172A]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="mt-4 grid grid-cols-2 gap-4 rounded-lg bg-[#F8FAFC] p-4 text-sm">
          <div>
            <p className="text-xs text-[#64748B]">Total Amount</p>
            <p className="mt-0.5 text-lg font-bold text-[#0F172A]">{formatINR(expense.amount)}</p>
          </div>
          <div>
            <p className="text-xs text-[#64748B]">Split Type</p>
            <p className="mt-0.5 font-semibold text-[#0F172A]">{expense.splitType}</p>
          </div>
          <div>
            <p className="text-xs text-[#64748B]">Paid By</p>
            <p className="mt-0.5 font-medium text-[#0F172A]">{expense.paidByUserName}</p>
          </div>
          <div>
            <p className="text-xs text-[#64748B]">Created</p>
            <p className="mt-0.5 font-medium text-[#0F172A]">{formatDateTime(expense.createdAt)}</p>
          </div>
        </div>

        <div className="mt-5">
          <h4 className="text-xs font-semibold uppercase tracking-wide text-[#64748B]">
            Split Breakdown ({expense.splits.length})
          </h4>
          <div className="mt-2 max-h-60 divide-y divide-[#E2E8F0] overflow-y-auto rounded-lg border border-[#E2E8F0]">
            {expense.splits.map((split) => (
              <div key={split.userId} className="flex items-center justify-between px-3 py-2.5">
                <div className="flex items-center gap-2.5">
                  <MemberAvatar name={split.userName} seed={split.userId} size="sm" />
                  <div>
                    <p className="text-sm font-medium text-[#0F172A]">{split.userName}</p>
                    <p className="text-xs text-[#64748B]">{split.userEmail}</p>
                  </div>
                </div>
                <div className="text-right">
                  <p className="text-sm font-semibold text-[#0F172A]">
                    {formatINR(split.shareAmount)}
                  </p>
                  {split.percentage !== null && (
                    <p className="text-xs text-[#64748B]">{Number(split.percentage).toFixed(2)}%</p>
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="mt-5 flex justify-end">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-[#E2E8F0] bg-white px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-slate-50"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
}
