import { ArrowRight, Scale, TrendingDown, TrendingUp } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';
import { CardGridSkeleton, ListSkeleton } from '../../components/common/LoadingSkeleton';
import { MemberAvatar } from '../../components/common/MemberAvatar';
import { SummaryCard } from '../../components/common/SummaryCard';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { useAuth } from '../../context/AuthContext';
import { balanceService } from '../../services/balanceService';
import { groupService } from '../../services/groupService';
import type { GroupBalancesResponse, PersonalBalancesResponse } from '../../types';
import { cn, formatINR, getErrorMessage } from '../../utils/format';

export function BalancesPage() {
  const { user } = useAuth();
  const [personal, setPersonal] = useState<PersonalBalancesResponse | null>(null);
  const [groupBalances, setGroupBalances] = useState<GroupBalancesResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadBalances = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [myBal, myGroups] = await Promise.all([
        balanceService.getMyBalances(),
        groupService.getMyGroups(),
      ]);
      const details = await Promise.all(myGroups.map((g) => balanceService.getGroupBalances(g.id)));
      setPersonal(myBal);
      setGroupBalances(details);
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load balances'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadBalances();
  }, [loadBalances]);

  const net = Number(personal?.totalNetBalance ?? 0);

  return (
    <PageContainer>
      <PageHeading
        title="Balances"
        subtitle="See who owes whom across all your groups based on recorded expenses and settlements."
        action={
          <Link
            to="/settlements"
            className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857]"
          >
            Settle Up
            <ArrowRight className="h-4 w-4" />
          </Link>
        }
      />

      {loading ? (
        <>
          <CardGridSkeleton count={3} />
          <ListSkeleton rows={4} />
        </>
      ) : error ? (
        <ErrorState message={error} onRetry={loadBalances} />
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            <SummaryCard
              title="You are owed"
              value={formatINR(personal?.totalReceivable ?? 0)}
              subtitle="Total receivable"
              icon={TrendingUp}
              tone="positive"
            />
            <SummaryCard
              title="You owe"
              value={formatINR(personal?.totalOwed ?? 0)}
              subtitle="Total payable"
              icon={TrendingDown}
              tone="negative"
            />
            <SummaryCard
              title="Net balance"
              value={
                net === 0 ? '₹0.00' : net > 0 ? `+${formatINR(net)}` : `-${formatINR(Math.abs(net))}`
              }
              subtitle={net > 0 ? 'Overall positive' : net < 0 ? 'Overall you owe' : 'All settled'}
              icon={Scale}
              tone={net > 0 ? 'positive' : net < 0 ? 'negative' : 'default'}
            />
          </div>

          {groupBalances.length === 0 ? (
            <EmptyState
              icon={Scale}
              title="No group balances yet"
              description="Join or create a group and add expenses to view balances."
            />
          ) : (
            <div className="space-y-6">
              {groupBalances.map((gb) => (
                <div
                  key={gb.groupId}
                  className="overflow-hidden rounded-xl border border-[#E2E8F0] bg-white"
                >
                  <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E2E8F0] bg-[#F8FAFC] px-5 py-3.5">
                    <div>
                      <Link
                        to={`/groups/${gb.groupId}`}
                        className="text-base font-semibold text-[#0F172A] hover:text-[#059669]"
                      >
                        {gb.groupName}
                      </Link>
                      <p className="text-xs text-[#64748B]">
                        Total group expenses: {formatINR(gb.totalGroupExpenses)}
                      </p>
                    </div>
                    <Link
                      to={`/settlements?groupId=${gb.groupId}`}
                      className="inline-flex items-center gap-1 rounded-lg bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-[#059669] hover:bg-emerald-100"
                    >
                      Settle Up
                      <ArrowRight className="h-3.5 w-3.5" />
                    </Link>
                  </div>

                  <div className="divide-y divide-[#E2E8F0]">
                    {gb.balances.map((m) => (
                      <div
                        key={m.userId}
                        className="flex flex-col gap-2 px-5 py-3.5 sm:flex-row sm:items-center sm:justify-between"
                      >
                        <div className="flex items-center gap-3">
                          <MemberAvatar name={m.userName} seed={m.userId} size="md" />
                          <div>
                            <p className="text-sm font-semibold text-[#0F172A]">
                              {m.userName}{' '}
                              {m.userId === user?.id && (
                                <span className="text-xs font-normal text-[#64748B]">(You)</span>
                              )}
                            </p>
                            <p className="text-xs text-[#64748B]">
                              Paid {formatINR(m.totalPaid)} • Share {formatINR(m.totalShare)}
                              {(Number(m.settlementsPaid) > 0 || Number(m.settlementsReceived) > 0) &&
                                ` • Settled out ${formatINR(m.settlementsPaid)} / in ${formatINR(m.settlementsReceived)}`}
                            </p>
                          </div>
                        </div>

                        <div className="flex items-center justify-between gap-3 sm:justify-end">
                          <div className="text-left sm:text-right">
                            <p
                              className={cn(
                                'text-sm font-bold',
                                m.status === 'GETS_BACK' && 'text-emerald-600',
                                m.status === 'OWES' && 'text-rose-600',
                                m.status === 'SETTLED' && 'text-[#64748B]'
                              )}
                            >
                              {m.status === 'SETTLED'
                                ? '₹0.00'
                                : m.status === 'GETS_BACK'
                                  ? `+${formatINR(Math.abs(m.netBalance))}`
                                  : `-${formatINR(Math.abs(m.netBalance))}`}
                            </p>
                            <p className="text-[11px] font-medium text-[#64748B]">
                              {m.status === 'GETS_BACK'
                                ? 'Gets back'
                                : m.status === 'OWES'
                                  ? 'Owes'
                                  : 'Settled'}
                            </p>
                          </div>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          )}
        </>
      )}
    </PageContainer>
  );
}
