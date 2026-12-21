import {
  ArrowLeftRight,
  ArrowRight,
  Plus,
  Receipt,
  TrendingDown,
  TrendingUp,
  Users,
  Wallet,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';
import { CardGridSkeleton, ListSkeleton } from '../../components/common/LoadingSkeleton';
import { MemberAvatar } from '../../components/common/MemberAvatar';
import { SummaryCard } from '../../components/common/SummaryCard';
import { ExpenseItem } from '../../components/expenses/ExpenseItem';
import { CreateGroupModal } from '../../components/groups/CreateGroupModal';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { balanceService } from '../../services/balanceService';
import { expenseService } from '../../services/expenseService';
import { groupService } from '../../services/groupService';
import { settlementService } from '../../services/settlementService';
import type {
  ExpenseResponse,
  GroupDetailsResponse,
  PersonalBalancesResponse,
  SettlementResponse,
} from '../../types';
import { cn, formatDate, formatINR, getErrorMessage, getGreeting } from '../../utils/format';

const CHART_COLORS = ['#059669', '#0EA5E9', '#8B5CF6', '#F59E0B', '#EC4899', '#64748B'];

export function DashboardPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [groups, setGroups] = useState<GroupDetailsResponse[]>([]);
  const [expenses, setExpenses] = useState<ExpenseResponse[]>([]);
  const [settlements, setSettlements] = useState<SettlementResponse[]>([]);
  const [balances, setBalances] = useState<PersonalBalancesResponse | null>(null);
  const [createGroupOpen, setCreateGroupOpen] = useState(false);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [myGroups, myBalances] = await Promise.all([
        groupService.getMyGroups(),
        balanceService.getMyBalances(),
      ]);

      const detailsPromises = myGroups.map((g) => groupService.getGroupDetails(g.id));
      const expensesPromises = myGroups.map((g) => expenseService.getGroupExpenses(g.id));
      const settlementsPromises = myGroups.map((g) => settlementService.getGroupSettlements(g.id));

      const [detailsList, expensesLists, settlementsLists] = await Promise.all([
        Promise.all(detailsPromises),
        Promise.all(expensesPromises),
        Promise.all(settlementsPromises),
      ]);

      const allExpenses = expensesLists
        .flat()
        .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
      const allSettlements = settlementsLists
        .flat()
        .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());

      setGroups(detailsList);
      setExpenses(allExpenses);
      setSettlements(allSettlements);
      setBalances(myBalances);
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load dashboard data'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  const groupNameMap = useMemo(() => {
    const map = new Map<number, string>();
    groups.forEach((g) => map.set(g.id, g.name));
    return map;
  }, [groups]);

  const groupBalanceMap = useMemo(() => {
    const map = new Map<number, { netBalance: number; status: 'OWES' | 'GETS_BACK' | 'SETTLED' }>();
    balances?.groupBalances.forEach((gb) =>
      map.set(gb.groupId, { netBalance: gb.netBalance, status: gb.status })
    );
    return map;
  }, [balances]);

  const totalExpenses = useMemo(
    () => expenses.reduce((sum, e) => sum + Number(e.amount), 0),
    [expenses]
  );

  const monthlyData = useMemo(() => {
    const map = new Map<string, number>();
    expenses.forEach((e) => {
      const date = new Date(e.createdAt);
      if (Number.isNaN(date.getTime())) return;
      const key = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`;
      map.set(key, (map.get(key) ?? 0) + Number(e.amount));
    });
    return Array.from(map.entries())
      .sort(([a], [b]) => a.localeCompare(b))
      .slice(-6)
      .map(([month, amount]) => ({ month, amount: Number(amount.toFixed(2)) }));
  }, [expenses]);

  const categoryData = useMemo(() => {
    const map = new Map<string, number>();
    expenses.forEach((e) => {
      const cat = e.category || 'Other';
      map.set(cat, (map.get(cat) ?? 0) + Number(e.amount));
    });
    return Array.from(map.entries())
      .map(([name, value]) => ({ name, value: Number(value.toFixed(2)) }))
      .sort((a, b) => b.value - a.value);
  }, [expenses]);

  return (
    <PageContainer>
      <PageHeading
        title={getGreeting()}
        subtitle="Here's your expense overview across all your groups."
        action={
          <>
            <button
              type="button"
              onClick={() => setCreateGroupOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-[#E2E8F0] bg-white px-3.5 py-2 text-sm font-medium text-[#0F172A] hover:bg-slate-50"
            >
              <Users className="h-4 w-4 text-[#059669]" />
              Create Group
            </button>
            <Link
              to="/expenses/new"
              className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-3.5 py-2 text-sm font-medium text-white hover:bg-[#047857]"
            >
              <Plus className="h-4 w-4" />
              Add Expense
            </Link>
          </>
        }
      />

      {loading ? (
        <>
          <CardGridSkeleton count={4} />
          <ListSkeleton rows={4} />
        </>
      ) : error ? (
        <ErrorState message={error} onRetry={loadDashboard} />
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <SummaryCard
              title="You are owed"
              value={formatINR(balances?.totalReceivable ?? 0)}
              subtitle="Across all groups"
              icon={TrendingUp}
              tone="positive"
            />
            <SummaryCard
              title="You owe"
              value={formatINR(balances?.totalOwed ?? 0)}
              subtitle="Outstanding payables"
              icon={TrendingDown}
              tone="negative"
            />
            <SummaryCard
              title="Total expenses"
              value={formatINR(totalExpenses)}
              subtitle={`${expenses.length} recorded ${expenses.length === 1 ? 'expense' : 'expenses'}`}
              icon={Wallet}
              tone="emerald"
            />
            <SummaryCard
              title="Active groups"
              value={String(groups.length)}
              subtitle="Shared expense groups"
              icon={Users}
              tone="default"
            />
          </div>

          <div className="grid gap-6 lg:grid-cols-3">
            <div className="space-y-4 lg:col-span-2">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-semibold text-[#0F172A]">Recent expenses</h3>
                <Link
                  to="/expenses"
                  className="inline-flex items-center gap-1 text-xs font-medium text-[#059669] hover:text-[#047857]"
                >
                  View all <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>
              {expenses.length === 0 ? (
                <EmptyState
                  icon={Receipt}
                  title="No expenses yet"
                  description="Add your first shared expense to start tracking balances and spending."
                  action={
                    <Link
                      to="/expenses/new"
                      className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857]"
                    >
                      <Plus className="h-4 w-4" />
                      Add Expense
                    </Link>
                  }
                />
              ) : (
                <div className="space-y-3">
                  {expenses.slice(0, 5).map((expense) => (
                    <ExpenseItem
                      key={expense.id}
                      expense={expense}
                      groupName={groupNameMap.get(expense.groupId)}
                    />
                  ))}
                </div>
              )}
            </div>

            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-semibold text-[#0F172A]">My Groups</h3>
                <Link
                  to="/groups"
                  className="inline-flex items-center gap-1 text-xs font-medium text-[#059669] hover:text-[#047857]"
                >
                  Manage <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>
              {groups.length === 0 ? (
                <EmptyState
                  icon={Users}
                  title="No groups yet"
                  description="Create a group to split bills with friends or roommates."
                  action={
                    <button
                      type="button"
                      onClick={() => setCreateGroupOpen(true)}
                      className="rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857]"
                    >
                      Create Group
                    </button>
                  }
                />
              ) : (
                <div className="space-y-3">
                  {groups.slice(0, 5).map((g) => {
                    const bal = groupBalanceMap.get(g.id);
                    return (
                      <Link
                        key={g.id}
                        to={`/groups/${g.id}`}
                        className="flex items-center justify-between gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4 transition-colors hover:border-[#059669]/40"
                      >
                        <div className="min-w-0">
                          <p className="truncate text-sm font-semibold text-[#0F172A]">{g.name}</p>
                          <div className="mt-1.5 flex items-center gap-2">
                            <div className="flex -space-x-1.5">
                              {g.members.slice(0, 3).map((m) => (
                                <MemberAvatar key={m.userId} name={m.name} seed={m.userId} size="sm" />
                              ))}
                            </div>
                            <span className="text-xs text-[#64748B]">
                              {g.members.length} {g.members.length === 1 ? 'member' : 'members'}
                            </span>
                          </div>
                        </div>
                        {bal && (
                          <span
                            className={cn(
                              'shrink-0 text-xs font-semibold',
                              bal.status === 'GETS_BACK' && 'text-emerald-600',
                              bal.status === 'OWES' && 'text-rose-600',
                              bal.status === 'SETTLED' && 'text-[#64748B]'
                            )}
                          >
                            {bal.status === 'SETTLED'
                              ? 'Settled'
                              : bal.status === 'GETS_BACK'
                                ? `+${formatINR(Math.abs(bal.netBalance))}`
                                : `-${formatINR(Math.abs(bal.netBalance))}`}
                          </span>
                        )}
                      </Link>
                    );
                  })}
                </div>
              )}

              <div className="rounded-xl border border-[#E2E8F0] bg-white p-4">
                <h4 className="text-xs font-semibold uppercase tracking-wide text-[#64748B]">
                  Quick actions
                </h4>
                <div className="mt-3 grid grid-cols-1 gap-2">
                  <button
                    type="button"
                    onClick={() => setCreateGroupOpen(true)}
                    className="flex items-center justify-between rounded-lg border border-[#E2E8F0] px-3 py-2 text-sm font-medium text-[#0F172A] hover:bg-slate-50"
                  >
                    <span>Create Group</span>
                    <Users className="h-4 w-4 text-[#059669]" />
                  </button>
                  <Link
                    to="/expenses/new"
                    className="flex items-center justify-between rounded-lg border border-[#E2E8F0] px-3 py-2 text-sm font-medium text-[#0F172A] hover:bg-slate-50"
                  >
                    <span>Add Expense</span>
                    <Plus className="h-4 w-4 text-[#059669]" />
                  </Link>
                  <Link
                    to="/balances"
                    className="flex items-center justify-between rounded-lg border border-[#E2E8F0] px-3 py-2 text-sm font-medium text-[#0F172A] hover:bg-slate-50"
                  >
                    <span>View Balances</span>
                    <ArrowRight className="h-4 w-4 text-[#059669]" />
                  </Link>
                </div>
              </div>
            </div>
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <div className="rounded-xl border border-[#E2E8F0] bg-white p-5">
              <h3 className="text-base font-semibold text-[#0F172A]">Monthly spending</h3>
              <p className="text-xs text-[#64748B]">Total expenses recorded per month</p>
              {monthlyData.length === 0 ? (
                <div className="flex h-56 items-center justify-center text-sm text-[#64748B]">
                  Add expenses to view your monthly trend.
                </div>
              ) : (
                <div className="mt-4 h-60 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={monthlyData}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                      <XAxis dataKey="month" tick={{ fontSize: 12, fill: '#64748B' }} />
                      <YAxis tick={{ fontSize: 12, fill: '#64748B' }} />
                      <Tooltip formatter={(value) => formatINR(Number(value))} />
                      <Bar dataKey="amount" fill="#059669" radius={[6, 6, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              )}
            </div>

            <div className="rounded-xl border border-[#E2E8F0] bg-white p-5">
              <h3 className="text-base font-semibold text-[#0F172A]">Category-wise spending</h3>
              <p className="text-xs text-[#64748B]">Distribution across expense categories</p>
              {categoryData.length === 0 ? (
                <div className="flex h-56 items-center justify-center text-sm text-[#64748B]">
                  No category spending data yet.
                </div>
              ) : (
                <div className="mt-4 grid h-60 grid-cols-1 items-center gap-4 sm:grid-cols-2">
                  <ResponsiveContainer width="100%" height="100%">
                    <PieChart>
                      <Pie
                        data={categoryData}
                        dataKey="value"
                        nameKey="name"
                        innerRadius={50}
                        outerRadius={80}
                        paddingAngle={3}
                      >
                        {categoryData.map((entry, idx) => (
                          <Cell key={entry.name} fill={CHART_COLORS[idx % CHART_COLORS.length]} />
                        ))}
                      </Pie>
                      <Tooltip formatter={(value) => formatINR(Number(value))} />
                    </PieChart>
                  </ResponsiveContainer>
                  <div className="space-y-2 text-sm">
                    {categoryData.slice(0, 5).map((cat, idx) => (
                      <div key={cat.name} className="flex items-center justify-between gap-2">
                        <span className="inline-flex items-center gap-2 truncate text-[#0F172A]">
                          <span
                            className="h-2.5 w-2.5 shrink-0 rounded-full"
                            style={{ backgroundColor: CHART_COLORS[idx % CHART_COLORS.length] }}
                          />
                          {cat.name}
                        </span>
                        <span className="font-semibold text-[#0F172A]">{formatINR(cat.value)}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </div>

          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold text-[#0F172A]">Recent settlements</h3>
              <Link
                to="/settlements"
                className="inline-flex items-center gap-1 text-xs font-medium text-[#059669] hover:text-[#047857]"
              >
                View all <ArrowRight className="h-3.5 w-3.5" />
              </Link>
            </div>
            {settlements.length === 0 ? (
              <EmptyState
                icon={ArrowLeftRight}
                title="No settlements recorded yet"
                description="When members repay their balances, settlements will appear here."
              />
            ) : (
              <div className="grid gap-3 md:grid-cols-2">
                {settlements.slice(0, 4).map((s) => (
                  <div
                    key={s.id}
                    className="flex items-center justify-between gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <MemberAvatar name={s.paidByUserName} seed={s.paidByUserId} size="sm" />
                      <div className="min-w-0">
                        <p className="truncate text-sm font-medium text-[#0F172A]">
                          {s.paidByUserName} <span className="text-[#64748B]">paid</span>{' '}
                          {s.paidToUserName}
                        </p>
                        <p className="text-xs text-[#64748B]">
                          {groupNameMap.get(s.groupId) ?? 'Group'} • {formatDate(s.createdAt)}
                        </p>
                      </div>
                    </div>
                    <span className="shrink-0 text-sm font-bold text-emerald-600">
                      {formatINR(s.amount)}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </>
      )}

      <CreateGroupModal
        open={createGroupOpen}
        onClose={() => setCreateGroupOpen(false)}
        onCreated={() => void loadDashboard()}
      />
    </PageContainer>
  );
}
