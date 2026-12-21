import {
  ArrowRight,
  Plus,
  Receipt,
  Scale,
  ShieldCheck,
  Sparkles,
  Trash2,
  UserPlus,
  Users,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { ConfirmDialog } from '../../components/common/ConfirmDialog';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';
import { ListSkeleton } from '../../components/common/LoadingSkeleton';
import { MemberAvatar } from '../../components/common/MemberAvatar';
import { ExpenseDetailsModal } from '../../components/expenses/ExpenseDetailsModal';
import { ExpenseItem } from '../../components/expenses/ExpenseItem';
import { AddMemberModal } from '../../components/groups/AddMemberModal';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { useAuth } from '../../context/AuthContext';
import { balanceService } from '../../services/balanceService';
import { expenseService } from '../../services/expenseService';
import { groupService } from '../../services/groupService';
import type {
  ExpenseResponse,
  GroupBalancesResponse,
  GroupDetailsResponse,
  GroupMemberResponse,
  SimplifiedDebtsResponse,
} from '../../types';
import { cn, formatDate, formatINR, getErrorMessage } from '../../utils/format';

type TabKey = 'expenses' | 'balances' | 'members';

export function GroupDetailsPage() {
  const { groupId } = useParams();
  const numericGroupId = Number(groupId);
  const { user } = useAuth();
  const navigate = useNavigate();

  const [tab, setTab] = useState<TabKey>('expenses');
  const [group, setGroup] = useState<GroupDetailsResponse | null>(null);
  const [expenses, setExpenses] = useState<ExpenseResponse[]>([]);
  const [balances, setBalances] = useState<GroupBalancesResponse | null>(null);
  const [simplified, setSimplified] = useState<SimplifiedDebtsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [addMemberOpen, setAddMemberOpen] = useState(false);
  const [selectedExpense, setSelectedExpense] = useState<ExpenseResponse | null>(null);
  const [expenseToDelete, setExpenseToDelete] = useState<ExpenseResponse | null>(null);
  const [memberToRemove, setMemberToRemove] = useState<GroupMemberResponse | null>(null);
  const [busyAction, setBusyAction] = useState(false);

  const loadGroup = useCallback(async () => {
    if (!numericGroupId || Number.isNaN(numericGroupId)) {
      setError('Invalid group ID');
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [groupDetails, groupExpenses, groupBalances, simplifiedDebts] = await Promise.all([
        groupService.getGroupDetails(numericGroupId),
        expenseService.getGroupExpenses(numericGroupId),
        balanceService.getGroupBalances(numericGroupId),
        balanceService.getSimplifiedDebts(numericGroupId),
      ]);
      setGroup(groupDetails);
      setExpenses(
        groupExpenses.sort(
          (a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
        )
      );
      setBalances(groupBalances);
      setSimplified(simplifiedDebts);
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load group details'));
    } finally {
      setLoading(false);
    }
  }, [numericGroupId]);

  useEffect(() => {
    void loadGroup();
  }, [loadGroup]);

  const isAdmin = useMemo(() => {
    if (!group || !user) return false;
    return group.members.some((m) => m.userId === user.id && m.role === 'ADMIN');
  }, [group, user]);

  const handleRemoveMember = async () => {
    if (!memberToRemove || !group) return;
    setBusyAction(true);
    try {
      await groupService.removeMember(group.id, memberToRemove.userId);
      toast.success(`${memberToRemove.name} removed from ${group.name}`);
      setMemberToRemove(null);
      await loadGroup();
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to remove member'));
    } finally {
      setBusyAction(false);
    }
  };

  const handleDeleteExpense = async () => {
    if (!expenseToDelete || !group) return;
    setBusyAction(true);
    try {
      await expenseService.deleteExpense(group.id, expenseToDelete.id);
      toast.success('Expense deleted');
      setExpenseToDelete(null);
      await loadGroup();
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to delete expense'));
    } finally {
      setBusyAction(false);
    }
  };

  if (loading) {
    return (
      <PageContainer>
        <ListSkeleton rows={5} />
      </PageContainer>
    );
  }

  if (error || !group) {
    return (
      <PageContainer>
        <ErrorState message={error ?? 'Group not found'} onRetry={loadGroup} />
      </PageContainer>
    );
  }

  return (
    <PageContainer>
      <PageHeading
        title={group.name}
        subtitle={group.description || `Created on ${formatDate(group.createdAt)}`}
        breadcrumbs={[
          { label: 'My Groups', to: '/groups' },
          { label: group.name },
        ]}
        action={
          <>
            {isAdmin && (
              <button
                type="button"
                onClick={() => setAddMemberOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg border border-[#E2E8F0] bg-white px-3.5 py-2 text-sm font-medium text-[#0F172A] hover:bg-slate-50"
              >
                <UserPlus className="h-4 w-4 text-[#059669]" />
                Add Member
              </button>
            )}
            <Link
              to={`/expenses/new?groupId=${group.id}`}
              className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-3.5 py-2 text-sm font-medium text-white hover:bg-[#047857]"
            >
              <Plus className="h-4 w-4" />
              Add Expense
            </Link>
          </>
        }
      />

      <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-[#E2E8F0] bg-white p-4">
        <div className="flex items-center gap-3">
          <div className="flex -space-x-2">
            {group.members.slice(0, 6).map((m) => (
              <MemberAvatar key={m.userId} name={m.name} seed={m.userId} size="md" />
            ))}
          </div>
          <div className="text-sm">
            <p className="font-semibold text-[#0F172A]">
              {group.members.length} {group.members.length === 1 ? 'member' : 'members'}
            </p>
            <p className="text-xs text-[#64748B]">
              Total group spending:{' '}
              <span className="font-semibold text-[#0F172A]">
                {formatINR(balances?.totalGroupExpenses ?? 0)}
              </span>
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <Link
            to={`/simplify-debts?groupId=${group.id}`}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#E2E8F0] bg-white px-3 py-1.5 text-xs font-medium text-[#0F172A] hover:bg-slate-50"
          >
            <Sparkles className="h-3.5 w-3.5 text-[#059669]" />
            Simplify Debts
          </Link>
          <Link
            to={`/settlements?groupId=${group.id}`}
            className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-[#059669] hover:bg-emerald-100"
          >
            Settle Up
            <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>
      </div>

      <div className="flex gap-1 border-b border-[#E2E8F0]">
        {([
          { key: 'expenses', label: `Expenses (${expenses.length})`, icon: Receipt },
          { key: 'balances', label: 'Balances', icon: Scale },
          { key: 'members', label: `Members (${group.members.length})`, icon: Users },
        ] as const).map((t) => {
          const Icon = t.icon;
          return (
            <button
              key={t.key}
              type="button"
              onClick={() => setTab(t.key)}
              className={cn(
                'inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium transition-colors',
                tab === t.key
                  ? 'border-[#059669] text-[#059669]'
                  : 'border-transparent text-[#64748B] hover:text-[#0F172A]'
              )}
            >
              <Icon className="h-4 w-4" />
              {t.label}
            </button>
          );
        })}
      </div>

      {tab === 'expenses' && (
        <div className="space-y-3">
          {expenses.length === 0 ? (
            <EmptyState
              icon={Receipt}
              title="No expenses in this group"
              description="Add a bill to split it equally, by exact amounts, or by percentage."
              action={
                <Link
                  to={`/expenses/new?groupId=${group.id}`}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857]"
                >
                  <Plus className="h-4 w-4" />
                  Add Expense
                </Link>
              }
            />
          ) : (
            expenses.map((expense) => {
              const canModify = isAdmin || expense.createdByUserId === user?.id;
              return (
                <ExpenseItem
                  key={expense.id}
                  expense={expense}
                  canModify={canModify}
                  onView={setSelectedExpense}
                  onEdit={(e) => navigate(`/groups/${group.id}/expenses/${e.id}/edit`)}
                  onDelete={setExpenseToDelete}
                />
              );
            })
          )}
        </div>
      )}

      {tab === 'balances' && (
        <div className="grid gap-6 lg:grid-cols-2">
          <div className="space-y-3">
            <h3 className="text-sm font-semibold uppercase tracking-wide text-[#64748B]">
              Member-wise net balances
            </h3>
            {balances?.balances.map((b) => (
              <div
                key={b.userId}
                className="flex items-center justify-between gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4"
              >
                <div className="flex min-w-0 items-center gap-3">
                  <MemberAvatar name={b.userName} seed={b.userId} size="md" />
                  <div className="min-w-0">
                    <p className="truncate text-sm font-semibold text-[#0F172A]">
                      {b.userName} {b.userId === user?.id && <span className="text-xs text-[#64748B]">(You)</span>}
                    </p>
                    <p className="text-xs text-[#64748B]">
                      Paid {formatINR(b.totalPaid)} • Share {formatINR(b.totalShare)}
                    </p>
                  </div>
                </div>
                <div className="text-right">
                  <p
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
                  </p>
                  <p className="text-[11px] font-medium text-[#64748B]">
                    {b.status === 'GETS_BACK'
                      ? 'Gets back'
                      : b.status === 'OWES'
                        ? 'Owes'
                        : 'Settled'}
                  </p>
                </div>
              </div>
            ))}
          </div>

          <div className="space-y-3">
            <h3 className="text-sm font-semibold uppercase tracking-wide text-[#64748B]">
              Who owes whom (Simplified)
            </h3>
            {!simplified || simplified.suggestedPayments.length === 0 ? (
              <EmptyState
                icon={Scale}
                title="All settled up!"
                description="No pending payments are needed in this group."
              />
            ) : (
              <div className="space-y-3">
                {simplified.suggestedPayments.map((p, idx) => (
                  <div
                    key={`${p.fromUserId}-${p.toUserId}-${idx}`}
                    className="flex items-center justify-between gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4"
                  >
                    <div className="flex min-w-0 items-center gap-2 text-sm">
                      <MemberAvatar name={p.fromUserName} seed={p.fromUserId} size="sm" />
                      <span className="truncate font-medium text-[#0F172A]">{p.fromUserName}</span>
                      <ArrowRight className="h-4 w-4 shrink-0 text-[#059669]" />
                      <MemberAvatar name={p.toUserName} seed={p.toUserId} size="sm" />
                      <span className="truncate font-medium text-[#0F172A]">{p.toUserName}</span>
                    </div>
                    <span className="shrink-0 text-sm font-bold text-[#0F172A]">
                      {formatINR(p.amount)}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'members' && (
        <div className="space-y-3">
          {group.members.map((m) => (
            <div
              key={m.userId}
              className="flex flex-col gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4 sm:flex-row sm:items-center sm:justify-between"
            >
              <div className="flex items-center gap-3">
                <MemberAvatar name={m.name} seed={m.userId} size="md" />
                <div>
                  <div className="flex items-center gap-2">
                    <p className="text-sm font-semibold text-[#0F172A]">
                      {m.name} {m.userId === user?.id && <span className="text-xs text-[#64748B]">(You)</span>}
                    </p>
                    <span
                      className={cn(
                        'inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-semibold',
                        m.role === 'ADMIN'
                          ? 'bg-emerald-50 text-emerald-700'
                          : 'bg-slate-100 text-slate-600'
                      )}
                    >
                      {m.role === 'ADMIN' && <ShieldCheck className="h-3 w-3" />}
                      {m.role}
                    </span>
                  </div>
                  <p className="text-xs text-[#64748B]">
                    {m.email} • Joined {formatDate(m.joinedAt)}
                  </p>
                </div>
              </div>

              {isAdmin && m.role !== 'ADMIN' && (
                <button
                  type="button"
                  onClick={() => setMemberToRemove(m)}
                  className="inline-flex items-center gap-1.5 self-start rounded-lg border border-rose-200 px-3 py-1.5 text-xs font-medium text-rose-600 hover:bg-rose-50 sm:self-auto"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                  Remove
                </button>
              )}
            </div>
          ))}
        </div>
      )}

      <AddMemberModal
        open={addMemberOpen}
        groupId={group.id}
        groupName={group.name}
        onClose={() => setAddMemberOpen(false)}
        onAdded={() => void loadGroup()}
      />

      <ExpenseDetailsModal
        expense={selectedExpense}
        groupName={group.name}
        onClose={() => setSelectedExpense(null)}
      />

      <ConfirmDialog
        open={Boolean(memberToRemove)}
        title="Remove member"
        description={`Are you sure you want to remove ${memberToRemove?.name} from ${group.name}? Historical expenses will be preserved.`}
        confirmLabel="Remove"
        variant="danger"
        isLoading={busyAction}
        onConfirm={() => void handleRemoveMember()}
        onCancel={() => setMemberToRemove(null)}
      />

      <ConfirmDialog
        open={Boolean(expenseToDelete)}
        title="Delete expense"
        description={`Delete "${expenseToDelete?.description}" (${formatINR(expenseToDelete?.amount)})? All member balances in ${group.name} will be recalculated.`}
        confirmLabel="Delete"
        variant="danger"
        isLoading={busyAction}
        onConfirm={() => void handleDeleteExpense()}
        onCancel={() => setExpenseToDelete(null)}
      />
    </PageContainer>
  );
}
