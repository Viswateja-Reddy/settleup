import { Award, BarChart3, Receipt, Wallet } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';
import { FilterDropdown } from '../../components/common/FilterDropdown';
import { CardGridSkeleton, ListSkeleton } from '../../components/common/LoadingSkeleton';
import { SummaryCard } from '../../components/common/SummaryCard';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { analyticsService } from '../../services/analyticsService';
import { groupService } from '../../services/groupService';
import type { GroupAnalyticsResponse, GroupResponse } from '../../types';
import { formatINR, getErrorMessage } from '../../utils/format';

const COLORS = ['#059669', '#0EA5E9', '#8B5CF6', '#F59E0B', '#EC4899', '#64748B'];

export function AnalyticsPage() {
  const [groups, setGroups] = useState<GroupResponse[]>([]);
  const [selectedGroupId, setSelectedGroupId] = useState<number>(0);
  const [analytics, setAnalytics] = useState<GroupAnalyticsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadAnalytics = useCallback(async (gid: number) => {
    setLoading(true);
    setError(null);
    try {
      const res = await analyticsService.getGroupAnalytics(gid);
      setAnalytics(res);
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load analytics'));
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
      if (myGroups.length > 0) {
        setSelectedGroupId(myGroups[0].id);
        await loadAnalytics(myGroups[0].id);
      } else {
        setLoading(false);
      }
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load groups'));
      setLoading(false);
    }
  }, [loadAnalytics]);

  useEffect(() => {
    void loadGroups();
  }, [loadGroups]);

  const handleGroupChange = (val: string) => {
    const gid = Number(val);
    setSelectedGroupId(gid);
    if (gid) void loadAnalytics(gid);
  };

  return (
    <PageContainer>
      <PageHeading
        title="Analytics"
        subtitle="Real-time spending insights calculated from your group expense records."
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

      {loading ? (
        <>
          <CardGridSkeleton count={3} />
          <ListSkeleton rows={4} />
        </>
      ) : error ? (
        <ErrorState message={error} onRetry={() => void loadGroups()} />
      ) : groups.length === 0 ? (
        <EmptyState
          icon={BarChart3}
          title="No analytics yet"
          description="Create a group and add expenses to view spending trends and breakdowns."
        />
      ) : !analytics || analytics.expenseCount === 0 ? (
        <EmptyState
          icon={BarChart3}
          title="No expenses in this group yet"
          description="Add expenses in this group to generate spending charts and category insights."
        />
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            <SummaryCard
              title="Total spending"
              value={formatINR(analytics.totalSpending)}
              subtitle={analytics.groupName}
              icon={Wallet}
              tone="emerald"
            />
            <SummaryCard
              title="Expense count"
              value={String(analytics.expenseCount)}
              subtitle="Recorded transactions"
              icon={Receipt}
            />
            <SummaryCard
              title="Top category"
              value={analytics.highestCategory?.category ?? '—'}
              subtitle={
                analytics.highestCategory
                  ? formatINR(analytics.highestCategory.totalAmount)
                  : undefined
              }
              icon={Award}
              tone="positive"
            />
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <div className="rounded-xl border border-[#E2E8F0] bg-white p-5">
              <h3 className="text-base font-semibold text-[#0F172A]">Monthly spending trend</h3>
              <p className="text-xs text-[#64748B]">Expenses over time</p>
              <div className="mt-4 h-64 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={analytics.monthlyTrends}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                    <XAxis dataKey="month" tick={{ fontSize: 12, fill: '#64748B' }} />
                    <YAxis tick={{ fontSize: 12, fill: '#64748B' }} />
                    <Tooltip formatter={(value) => formatINR(Number(value))} />
                    <Line
                      type="monotone"
                      dataKey="totalAmount"
                      stroke="#059669"
                      strokeWidth={2.5}
                      dot={{ r: 4, fill: '#059669' }}
                    />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            </div>

            <div className="rounded-xl border border-[#E2E8F0] bg-white p-5">
              <h3 className="text-base font-semibold text-[#0F172A]">Category-wise spending</h3>
              <p className="text-xs text-[#64748B]">Breakdown by category</p>
              <div className="mt-4 grid h-64 grid-cols-1 items-center gap-4 sm:grid-cols-2">
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie
                      data={analytics.categoryBreakdown}
                      dataKey="totalAmount"
                      nameKey="category"
                      innerRadius={52}
                      outerRadius={84}
                      paddingAngle={3}
                    >
                      {analytics.categoryBreakdown.map((entry, idx) => (
                        <Cell key={entry.category} fill={COLORS[idx % COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip formatter={(value) => formatINR(Number(value))} />
                  </PieChart>
                </ResponsiveContainer>
                <div className="space-y-2 text-sm">
                  {analytics.categoryBreakdown.map((cat, idx) => (
                    <div key={cat.category} className="flex items-center justify-between gap-2">
                      <span className="inline-flex items-center gap-2 truncate text-[#0F172A]">
                        <span
                          className="h-2.5 w-2.5 shrink-0 rounded-full"
                          style={{ backgroundColor: COLORS[idx % COLORS.length] }}
                        />
                        {cat.category}
                      </span>
                      <span className="font-semibold text-[#0F172A]">
                        {formatINR(cat.totalAmount)}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>

          <div className="rounded-xl border border-[#E2E8F0] bg-white p-5">
            <h3 className="text-base font-semibold text-[#0F172A]">Spending by member</h3>
            <p className="text-xs text-[#64748B]">Total paid by each member in {analytics.groupName}</p>
            <div className="mt-4 h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={analytics.userBreakdown}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                  <XAxis dataKey="userName" tick={{ fontSize: 12, fill: '#64748B' }} />
                  <YAxis tick={{ fontSize: 12, fill: '#64748B' }} />
                  <Tooltip formatter={(value) => formatINR(Number(value))} />
                  <Bar dataKey="totalPaid" fill="#059669" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>
        </>
      )}
    </PageContainer>
  );
}
