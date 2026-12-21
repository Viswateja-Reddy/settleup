import { ArrowRight, Calendar, Users } from 'lucide-react';
import { Link } from 'react-router-dom';
import type { BalanceStatus, GroupMemberResponse, GroupResponse } from '../../types';
import { cn, formatDate, formatINR } from '../../utils/format';
import { MemberAvatar } from '../common/MemberAvatar';

interface GroupCardProps {
  group: GroupResponse;
  members?: GroupMemberResponse[];
  netBalance?: number;
  balanceStatus?: BalanceStatus;
}

export function GroupCard({ group, members, netBalance, balanceStatus }: GroupCardProps) {
  const displayMembers = members?.slice(0, 4) ?? [];
  const extraCount = members && members.length > 4 ? members.length - 4 : 0;

  return (
    <Link
      to={`/groups/${group.id}`}
      className="group flex flex-col justify-between rounded-xl border border-[#E2E8F0] bg-white p-5 shadow-xs transition-all hover:border-[#059669]/40 hover:shadow-sm"
    >
      <div>
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <h3 className="truncate text-base font-semibold text-[#0F172A] group-hover:text-[#059669]">
              {group.name}
            </h3>
            {group.description ? (
              <p className="mt-1 line-clamp-2 text-sm text-[#64748B]">{group.description}</p>
            ) : (
              <p className="mt-1 text-sm italic text-slate-400">No description</p>
            )}
          </div>
          {balanceStatus && netBalance !== undefined && (
            <span
              className={cn(
                'shrink-0 rounded-full px-2.5 py-0.5 text-xs font-semibold',
                balanceStatus === 'GETS_BACK' && 'bg-emerald-50 text-emerald-700',
                balanceStatus === 'OWES' && 'bg-rose-50 text-rose-700',
                balanceStatus === 'SETTLED' && 'bg-slate-100 text-slate-600'
              )}
            >
              {balanceStatus === 'SETTLED'
                ? 'Settled'
                : balanceStatus === 'GETS_BACK'
                  ? `+${formatINR(Math.abs(netBalance))}`
                  : `-${formatINR(Math.abs(netBalance))}`}
            </span>
          )}
        </div>

        <div className="mt-4 flex items-center justify-between">
          <div className="flex items-center">
            {displayMembers.length > 0 ? (
              <div className="flex -space-x-2">
                {displayMembers.map((m) => (
                  <MemberAvatar key={m.userId} name={m.name} seed={m.userId} size="sm" />
                ))}
                {extraCount > 0 && (
                  <span className="inline-flex h-7 w-7 items-center justify-center rounded-full bg-slate-100 text-[11px] font-semibold text-slate-600 ring-2 ring-white">
                    +{extraCount}
                  </span>
                )}
              </div>
            ) : (
              <span className="inline-flex items-center gap-1.5 text-xs text-[#64748B]">
                <Users className="h-3.5 w-3.5" />
                View members
              </span>
            )}
          </div>

          {members && (
            <span className="text-xs font-medium text-[#64748B]">
              {members.length} {members.length === 1 ? 'member' : 'members'}
            </span>
          )}
        </div>
      </div>

      <div className="mt-4 flex items-center justify-between border-t border-[#E2E8F0] pt-3 text-xs text-[#64748B]">
        <span className="inline-flex items-center gap-1.5">
          <Calendar className="h-3.5 w-3.5" />
          Created {formatDate(group.createdAt)}
        </span>
        <span className="inline-flex items-center gap-1 font-medium text-[#059669]">
          View Group
          <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
        </span>
      </div>
    </Link>
  );
}
