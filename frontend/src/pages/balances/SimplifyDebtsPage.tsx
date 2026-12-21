import { ArrowRight, CheckCircle2, Info, Sparkles } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';
import { FilterDropdown } from '../../components/common/FilterDropdown';
import { ListSkeleton } from '../../components/common/LoadingSkeleton';
import { MemberAvatar } from '../../components/common/MemberAvatar';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { useAuth } from '../../context/AuthContext';
import { balanceService } from '../../services/balanceService';
import { groupService } from '../../services/groupService';
import type { GroupBalancesResponse, GroupResponse, SimplifiedDebtsResponse } from '../../types';
import { cn, formatINR, getErrorMessage } from '../../utils/format';

export function SimplifyDebtsPage() {
  const { user } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const initialGroupId = Number(searchParams.get('groupId') || 0);

  const [groups, setGroups] = useState<GroupResponse[]>([]);
  const [selectedGroupId, setSelectedGroupId] = useState<number>(initialGroupId);
  const [balances, setBalances] = useState<GroupBalancesResponse | null>(null);
  const [simplified, setSimplified] = useState<SimplifiedDebtsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadGroupData = useCallback(async (gid: number) => {
    setLoading(true);
    setError(null);
    try {
      const [bal, simp] = await Promise.all([
        balanceService.getGroupBalances(gid),
        balanceService.getSimplifiedDebts(gid),
      ]);
      setBalances(bal);
      setSimplified(simp);
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to simplify debts'));
    } finally {
      setLoading(false);
    }
  }, []);

  const loadGroups = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const myGroups = await groupService.getMyGroups();
      setGroups(myGroups);
      const targetId = initialGroupId || myGroups[0]?.id || 0;
      setSelectedGroupId(targetId);
      if (targetId) {
        await loadGroupData(targetId);
      } else {
        setLoading(false);
      }
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load groups'));
      setLoading(false);
    }
  }, [initialGroupId, loadGroupData]);

  useEffect(() => {
    void loadGroups();
  }, [loadGroups]);

  const handleGroupChange = (val: string) => {
    const gid = Number(val);
    setSelectedGroupId(gid);
    setSearchParams({ groupId: String(gid) });
    if (gid) void loadGroupData(gid);
  };

  return (
    <PageContainer>
      <PageHeading
        title="Simplify Debts"
        subtitle="Optimize repayments with fewer transactions while preserving every member's exact net balance."
        action={
          groups.length > 0 && (
            <FilterDropdown
              value={String(selectedGroupId)}
              onChange={handleGroupChange}
              options={groups.map((g) => ({ label: g.name, value: String(g.id) }))}
              className="min-w-[200px]"
            />
          )
        }
      />

      <div className="flex items-start gap-3 rounded-xl border border-emerald-200 bg-emerald-50/70 p-4 text-sm text-emerald-900">
        <Info className="mt-0.5 h-4.5 w-4.5 shrink-0 text-[#059669]" />
        <p>
          SettleUp simplifies group debts to reduce the number of payments required between members.
          Suggested payments do <strong>not</strong> modify your database until a repayment is
          recorded in Settlements.
        </p>
      </div>

      {loading ? (
        <ListSkeleton rows={4} />
      ) : error ? (
        <ErrorState message={error} onRetry={() => void loadGroups()} />
      ) : groups.length === 0 ? (
        <EmptyState
          icon={Sparkles}
          title="No groups available"
          description="Create a group and add expenses to generate debt simplification suggestions."
        />
      ) : (
        <div className="grid gap-6 lg:grid-cols-2">
          <div className="space-y-3">
            <h3 className="text-sm font-semibold uppercase tracking-wide text-[#64748B]">
              Original member balances
            </h3>
            <div className="divide-y divide-[#E2E8F0] rounded-xl border border-[#E2E8F0] bg-white">
              {balances?.balances.map((b) => (
                <div key={b.userId} className="flex items-center justify-between px-4 py-3.5">
                  <div className="flex items-center gap-3">
                    <MemberAvatar name={b.userName} seed={b.userId} size="sm" />
                    <span className="text-sm font-medium text-[#0F172A]">
                      {b.userName} {b.userId === user?.id && <span className="text-xs text-[#64748B]">(You)</span>}
                    </span>
                  </div>
                  <span
                    className={cn(
                      'text-sm font-bold',
                      b.status === 'GETS_BACK' && 'text-emerald-600',
                      b.status === 'OWES' && 'text-rose-600',
                      b.status === 'SETTLED' && 'text-[#64748B]'
                    )}
                  >
                    {b.status === 'SETTLED'
                      ? '₹0.00'
                      : b.status === 'GETS_BACK'
                        ? `+${formatINR(Math.abs(b.netBalance))}`
                        : `-${formatINR(Math.abs(b.netBalance))}`}
                  </span>
                </div>
              ))}
            </div>
          </div>

          <div className="space-y-3">
            <h3 className="text-sm font-semibold uppercase tracking-wide text-[#64748B]">
              Suggested optimized payments ({simplified?.suggestedPayments.length ?? 0})
            </h3>
            {!simplified || simplified.suggestedPayments.length === 0 ? (
              <EmptyState
                icon={CheckCircle2}
                title="Everything is settled!"
                description="No payments are needed in this group right now."
              />
            ) : (
              <div className="space-y-3">
                {simplified.suggestedPayments.map((p, idx) => (
                  <div
                    key={`${p.fromUserId}-${p.toUserId}-${idx}`}
                    className="flex flex-col gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4 sm:flex-row sm:items-center sm:justify-between"
                  >
                    <div className="flex min-w-0 items-center gap-2.5 text-sm">
                      <MemberAvatar name={p.fromUserName} seed={p.fromUserId} size="md" />
                      <span className="truncate font-semibold text-[#0F172A]">{p.fromUserName}</span>
                      <ArrowRight className="h-4 w-4 shrink-0 text-[#059669]" />
                      <MemberAvatar name={p.toUserName} seed={p.toUserId} size="md" />
                      <span className="truncate font-semibold text-[#0F172A]">{p.toUserName}</span>
                    </div>
                    <div className="flex items-center justify-between gap-3 sm:justify-end">
                      <span className="text-base font-bold text-[#0F172A]">
                        {formatINR(p.amount)}
                      </span>
                      {p.fromUserId === user?.id && (
                        <Link
                          to={`/settlements?groupId=${selectedGroupId}&paidTo=${p.toUserId}&amount=${p.amount}`}
                          className="rounded-lg bg-[#059669] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#047857]"
                        >
                          Pay
                        </Link>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}
    </PageContainer>
  );
}
