import { Plus, Receipt } from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ConfirmDialog } from '../../components/common/ConfirmDialog';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';
import { FilterDropdown } from '../../components/common/FilterDropdown';
import { ListSkeleton } from '../../components/common/LoadingSkeleton';
import { SearchBar } from '../../components/common/SearchBar';
import { ExpenseDetailsModal } from '../../components/expenses/ExpenseDetailsModal';
import { ExpenseItem } from '../../components/expenses/ExpenseItem';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { useAuth } from '../../context/AuthContext';
import { expenseService } from '../../services/expenseService';
import { groupService } from '../../services/groupService';
import type { ExpenseResponse, GroupDetailsResponse } from '../../types';
import { getErrorMessage } from '../../utils/format';

export function AllExpensesPage() {
  const { user } = useAuth();
  const navigate = useNavigate();

  const [groups, setGroups] = useState<GroupDetailsResponse[]>([]);
  const [expenses, setExpenses] = useState<ExpenseResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState('');
  const [groupFilter, setGroupFilter] = useState('all');
  const [categoryFilter, setCategoryFilter] = useState('all');
  const [sortBy, setSortBy] = useState('newest');

  const [selectedExpense, setSelectedExpense] = useState<ExpenseResponse | null>(null);
  const [expenseToDelete, setExpenseToDelete] = useState<ExpenseResponse | null>(null);
  const [deleting, setDeleting] = useState(false);

  const loadExpenses = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const myGroups = await groupService.getMyGroups();
      const [detailsList, expensesLists] = await Promise.all([
        Promise.all(myGroups.map((g) => groupService.getGroupDetails(g.id))),
        Promise.all(myGroups.map((g) => expenseService.getGroupExpenses(g.id))),
      ]);
      setGroups(detailsList);
      setExpenses(expensesLists.flat());
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load expenses'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadExpenses();
  }, [loadExpenses]);

  const groupNameMap = useMemo(() => {
    const map = new Map<number, string>();
    groups.forEach((g) => map.set(g.id, g.name));
    return map;
  }, [groups]);

  const adminGroupIds = useMemo(() => {
    const set = new Set<number>();
    groups.forEach((g) => {
      if (g.members.some((m) => m.userId === user?.id && m.role === 'ADMIN')) {
        set.add(g.id);
      }
    });
    return set;
  }, [groups, user]);

  const categoryOptions = useMemo(() => {
    const cats = new Set<string>();
    expenses.forEach((e) => cats.add(e.category || 'Other'));
    return [
      { label: 'All categories', value: 'all' },
      ...Array.from(cats)
        .sort()
        .map((c) => ({ label: c, value: c })),
    ];
  }, [expenses]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return expenses
      .filter((e) => {
        if (groupFilter !== 'all' && e.groupId !== Number(groupFilter)) return false;
        if (categoryFilter !== 'all' && (e.category || 'Other') !== categoryFilter) return false;
        if (
          q &&
          !e.description.toLowerCase().includes(q) &&
          !e.paidByUserName.toLowerCase().includes(q)
        ) {
          return false;
        }
        return true;
      })
      .sort((a, b) => {
        if (sortBy === 'oldest') {
          return new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime();
        }
        if (sortBy === 'amount_desc') return Number(b.amount) - Number(a.amount);
        if (sortBy === 'amount_asc') return Number(a.amount) - Number(b.amount);
        return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
      });
  }, [expenses, groupFilter, categoryFilter, search, sortBy]);

  const handleDelete = async () => {
    if (!expenseToDelete) return;
    setDeleting(true);
    try {
      await expenseService.deleteExpense(expenseToDelete.groupId, expenseToDelete.id);
      toast.success('Expense deleted');
      setExpenseToDelete(null);
      await loadExpenses();
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to delete expense'));
    } finally {
      setDeleting(false);
    }
  };

  return (
    <PageContainer>
      <PageHeading
        title="All Expenses"
        subtitle="Browse, search, filter, and manage expenses across all your groups."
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

      <div className="grid gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4 sm:grid-cols-2 lg:grid-cols-4">
        <SearchBar
          value={search}
          onChange={setSearch}
          placeholder="Search description or payer..."
        />
        <FilterDropdown
          value={groupFilter}
          onChange={setGroupFilter}
          options={[
            { label: 'All groups', value: 'all' },
            ...groups.map((g) => ({ label: g.name, value: String(g.id) })),
          ]}
        />
        <FilterDropdown
          value={categoryFilter}
          onChange={setCategoryFilter}
          options={categoryOptions}
        />
        <FilterDropdown
          value={sortBy}
          onChange={setSortBy}
          options={[
            { label: 'Newest first', value: 'newest' },
            { label: 'Oldest first', value: 'oldest' },
            { label: 'Amount: High to low', value: 'amount_desc' },
            { label: 'Amount: Low to high', value: 'amount_asc' },
          ]}
        />
      </div>

      {loading ? (
        <ListSkeleton rows={5} />
      ) : error ? (
        <ErrorState message={error} onRetry={loadExpenses} />
      ) : filtered.length === 0 ? (
        <EmptyState
          icon={Receipt}
          title={expenses.length === 0 ? 'No expenses recorded yet' : 'No matching expenses'}
          description={
            expenses.length === 0
              ? 'Add an expense in any group to see it here.'
              : 'Try adjusting your search or filters.'
          }
          action={
            expenses.length === 0 ? (
              <Link
                to="/expenses/new"
                className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857]"
              >
                <Plus className="h-4 w-4" />
                Add Expense
              </Link>
            ) : undefined
          }
        />
      ) : (
        <div className="space-y-3">
          {filtered.map((expense) => {
            const canModify =
              adminGroupIds.has(expense.groupId) || expense.createdByUserId === user?.id;
            return (
              <ExpenseItem
                key={expense.id}
                expense={expense}
                groupName={groupNameMap.get(expense.groupId)}
                canModify={canModify}
                onView={setSelectedExpense}
                onEdit={(e) => navigate(`/groups/${e.groupId}/expenses/${e.id}/edit`)}
                onDelete={setExpenseToDelete}
              />
            );
          })}
        </div>
      )}

      <ExpenseDetailsModal
        expense={selectedExpense}
        groupName={selectedExpense ? groupNameMap.get(selectedExpense.groupId) : undefined}
        onClose={() => setSelectedExpense(null)}
      />

      <ConfirmDialog
        open={Boolean(expenseToDelete)}
        title="Delete expense"
        description={`Are you sure you want to delete "${expenseToDelete?.description}"? Group balances will recalculate automatically.`}
        confirmLabel="Delete"
        variant="danger"
        isLoading={deleting}
        onConfirm={() => void handleDelete()}
        onCancel={() => setExpenseToDelete(null)}
      />
    </PageContainer>
  );
}
