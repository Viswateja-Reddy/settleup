import { Check, Loader2 } from 'lucide-react';
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { ErrorState } from '../../components/common/ErrorState';
import { FormField } from '../../components/common/FormField';
import { ListSkeleton } from '../../components/common/LoadingSkeleton';
import { MemberAvatar } from '../../components/common/MemberAvatar';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { useAuth } from '../../context/AuthContext';
import { expenseService } from '../../services/expenseService';
import { groupService } from '../../services/groupService';
import type { GroupDetailsResponse, GroupResponse, SplitType } from '../../types';
import { cn, formatINR, getErrorMessage } from '../../utils/format';

const DEFAULT_CATEGORIES = [
  'Food',
  'Travel',
  'Shopping',
  'Transport',
  'Accommodation',
  'Entertainment',
  'Utilities',
  'Other',
];

function computeEqualShares(amountPaise: number, userIds: number[]): Record<number, number> {
  const result: Record<number, number> = {};
  if (userIds.length === 0 || amountPaise <= 0) return result;
  const base = Math.floor(amountPaise / userIds.length);
  const remainder = amountPaise - base * userIds.length;
  userIds.forEach((uid, idx) => {
    result[uid] = (base + (idx < remainder ? 1 : 0)) / 100;
  });
  return result;
}

export function AddExpensePage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { groupId: editGroupIdParam, expenseId: editExpenseIdParam } = useParams();

  const isEditMode = Boolean(editGroupIdParam && editExpenseIdParam);
  const initialGroupId = editGroupIdParam
    ? Number(editGroupIdParam)
    : Number(searchParams.get('groupId') || 0);

  const [groups, setGroups] = useState<GroupResponse[]>([]);
  const [categories, setCategories] = useState<string[]>(DEFAULT_CATEGORIES);
  const [selectedGroupId, setSelectedGroupId] = useState<number>(initialGroupId);
  const [groupDetails, setGroupDetails] = useState<GroupDetailsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [description, setDescription] = useState('');
  const [amountStr, setAmountStr] = useState('');
  const [category, setCategory] = useState('Food');
  const [paidByUserId, setPaidByUserId] = useState<number>(user?.id ?? 0);
  const [splitType, setSplitType] = useState<SplitType>('EQUAL');
  const [selectedUserIds, setSelectedUserIds] = useState<number[]>([]);
  const [exactAmounts, setExactAmounts] = useState<Record<number, string>>({});
  const [percentages, setPercentages] = useState<Record<number, string>>({});

  const loadInitial = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [myGroups, apiCategories] = await Promise.all([
        groupService.getMyGroups(),
        expenseService.getCategories().catch(() => DEFAULT_CATEGORIES),
      ]);
      setGroups(myGroups);
      if (apiCategories.length > 0) setCategories(apiCategories);

      const targetGroupId = initialGroupId || myGroups[0]?.id || 0;
      if (targetGroupId) {
        setSelectedGroupId(targetGroupId);
        const details = await groupService.getGroupDetails(targetGroupId);
        setGroupDetails(details);

        if (isEditMode && editExpenseIdParam) {
          const existing = await expenseService.getExpenseById(
            targetGroupId,
            Number(editExpenseIdParam)
          );
          setDescription(existing.description);
          setAmountStr(String(existing.amount));
          setCategory(existing.category || 'Other');
          setPaidByUserId(existing.paidByUserId);
          setSplitType(existing.splitType);
          setSelectedUserIds(existing.splits.map((s) => s.userId));

          const exactMap: Record<number, string> = {};
          const pctMap: Record<number, string> = {};
          existing.splits.forEach((s) => {
            exactMap[s.userId] = String(s.shareAmount);
            if (s.percentage !== null) pctMap[s.userId] = String(s.percentage);
          });
          setExactAmounts(exactMap);
          setPercentages(pctMap);
        } else {
          setSelectedUserIds(details.members.map((m) => m.userId));
          const defaultPayer = details.members.some((m) => m.userId === user?.id)
            ? user!.id
            : details.members[0]?.userId ?? 0;
          setPaidByUserId(defaultPayer);
        }
      }
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load expense form'));
    } finally {
      setLoading(false);
    }
  }, [editExpenseIdParam, initialGroupId, isEditMode, user]);

  useEffect(() => {
    void loadInitial();
  }, [loadInitial]);

  const handleGroupChange = async (newGroupId: number) => {
    setSelectedGroupId(newGroupId);
    if (!newGroupId) {
      setGroupDetails(null);
      setSelectedUserIds([]);
      return;
    }
    try {
      const details = await groupService.getGroupDetails(newGroupId);
      setGroupDetails(details);
      setSelectedUserIds(details.members.map((m) => m.userId));
      const defaultPayer = details.members.some((m) => m.userId === user?.id)
        ? user!.id
        : details.members[0]?.userId ?? 0;
      setPaidByUserId(defaultPayer);
      setExactAmounts({});
      setPercentages({});
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to load group members'));
    }
  };

  const toggleParticipant = (userId: number) => {
    setSelectedUserIds((prev) =>
      prev.includes(userId) ? prev.filter((id) => id !== userId) : [...prev, userId]
    );
  };

  const selectAllParticipants = () => {
    if (!groupDetails) return;
    if (selectedUserIds.length === groupDetails.members.length) {
      setSelectedUserIds([]);
    } else {
      setSelectedUserIds(groupDetails.members.map((m) => m.userId));
    }
  };

  const totalAmount = Number(amountStr);
  const amountPaise = Number.isFinite(totalAmount) && totalAmount > 0 ? Math.round(totalAmount * 100) : 0;

  const equalShares = useMemo(
    () => computeEqualShares(amountPaise, selectedUserIds),
    [amountPaise, selectedUserIds]
  );

  const exactTotal = useMemo(
    () =>
      selectedUserIds.reduce((sum, uid) => sum + (parseFloat(exactAmounts[uid] || '0') || 0), 0),
    [exactAmounts, selectedUserIds]
  );

  const exactRemaining = Number(((amountPaise / 100) - exactTotal).toFixed(2));

  const percentageTotal = useMemo(
    () =>
      selectedUserIds.reduce((sum, uid) => sum + (parseFloat(percentages[uid] || '0') || 0), 0),
    [percentages, selectedUserIds]
  );

  const percentageRemaining = Number((100 - percentageTotal).toFixed(2));

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();

    if (!selectedGroupId) {
      toast.error('Please select a group');
      return;
    }
    if (!description.trim()) {
      toast.error('Description is required');
      return;
    }
    if (!Number.isFinite(totalAmount) || totalAmount <= 0) {
      toast.error('Amount must be greater than zero');
      return;
    }
    if (!paidByUserId) {
      toast.error('Please select who paid');
      return;
    }
    if (selectedUserIds.length === 0) {
      toast.error('Select at least one participant');
      return;
    }

    if (splitType === 'EXACT' && Math.abs(exactRemaining) > 0.009) {
      toast.error(`Exact shares must equal ${formatINR(totalAmount)} (remaining: ${formatINR(exactRemaining)})`);
      return;
    }
    if (splitType === 'PERCENTAGE' && Math.abs(percentageRemaining) > 0.009) {
      toast.error(`Percentages must total 100% (remaining: ${percentageRemaining}%)`);
      return;
    }

    const participants = selectedUserIds.map((userId) => {
      if (splitType === 'EXACT') {
        return { userId, shareAmount: Number((parseFloat(exactAmounts[userId] || '0') || 0).toFixed(2)) };
      }
      if (splitType === 'PERCENTAGE') {
        return { userId, percentage: Number((parseFloat(percentages[userId] || '0') || 0).toFixed(2)) };
      }
      return { userId };
    });

    setSubmitting(true);
    try {
      const payload = {
        description: description.trim(),
        amount: Number(totalAmount.toFixed(2)),
        paidByUserId,
        category,
        splitType,
        participants,
      };

      if (isEditMode && editExpenseIdParam) {
        await expenseService.updateExpense(selectedGroupId, Number(editExpenseIdParam), payload);
        toast.success('Expense updated successfully');
      } else {
        await expenseService.createExpense(selectedGroupId, payload);
        toast.success('Expense added successfully');
      }
      navigate(`/groups/${selectedGroupId}`);
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to save expense'));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <PageContainer>
        <ListSkeleton rows={4} />
      </PageContainer>
    );
  }

  if (error) {
    return (
      <PageContainer>
        <ErrorState message={error} onRetry={loadInitial} />
      </PageContainer>
    );
  }

  return (
    <PageContainer className="max-w-4xl">
      <PageHeading
        title={isEditMode ? 'Edit Expense' : 'Add Expense'}
        subtitle={
          isEditMode
            ? 'Update expense details and recalculate member splits.'
            : 'Split a bill equally, by exact amounts, or by percentages.'
        }
        breadcrumbs={[
          { label: 'Expenses', to: '/expenses' },
          { label: isEditMode ? 'Edit' : 'Add Expense' },
        ]}
      />

      <form onSubmit={handleSubmit} className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-5 rounded-xl border border-[#E2E8F0] bg-white p-6 lg:col-span-2">
          <div className="grid gap-4 sm:grid-cols-2">
            <FormField label="Group" htmlFor="exp-group" required>
              <select
                id="exp-group"
                value={selectedGroupId}
                disabled={isEditMode}
                onChange={(e) => void handleGroupChange(Number(e.target.value))}
                className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20 disabled:bg-slate-50"
              >
                <option value={0}>Select a group...</option>
                {groups.map((g) => (
                  <option key={g.id} value={g.id}>
                    {g.name}
                  </option>
                ))}
              </select>
            </FormField>

            <FormField label="Category" htmlFor="exp-category">
              <select
                id="exp-category"
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
              >
                {categories.map((c) => (
                  <option key={c} value={c}>
                    {c}
                  </option>
                ))}
              </select>
            </FormField>
          </div>

          <FormField label="Description" htmlFor="exp-desc" required>
            <input
              id="exp-desc"
              type="text"
              placeholder="e.g., Dinner at Olive Bistro"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] placeholder:text-[#64748B] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
            />
          </FormField>

          <div className="grid gap-4 sm:grid-cols-2">
            <FormField label="Amount (₹)" htmlFor="exp-amount" required>
              <input
                id="exp-amount"
                type="number"
                step="0.01"
                min="0.01"
                placeholder="0.00"
                value={amountStr}
                onChange={(e) => setAmountStr(e.target.value)}
                className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm font-semibold text-[#0F172A] placeholder:text-[#64748B] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
              />
            </FormField>

            <FormField label="Paid by" htmlFor="exp-payer" required>
              <select
                id="exp-payer"
                value={paidByUserId}
                onChange={(e) => setPaidByUserId(Number(e.target.value))}
                className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
              >
                {groupDetails?.members.map((m) => (
                  <option key={m.userId} value={m.userId}>
                    {m.name} {m.userId === user?.id ? '(You)' : ''}
                  </option>
                ))}
              </select>
            </FormField>
          </div>

          <div className="space-y-2">
            <span className="block text-sm font-medium text-[#0F172A]">Split type</span>
            <div className="grid grid-cols-3 gap-2 rounded-lg bg-[#F8FAFC] p-1">
              {(['EQUAL', 'EXACT', 'PERCENTAGE'] as SplitType[]).map((type) => (
                <button
                  key={type}
                  type="button"
                  onClick={() => setSplitType(type)}
                  className={cn(
                    'rounded-md px-3 py-2 text-xs font-semibold transition-colors sm:text-sm',
                    splitType === type
                      ? 'bg-white text-[#059669] shadow-xs ring-1 ring-[#E2E8F0]'
                      : 'text-[#64748B] hover:text-[#0F172A]'
                  )}
                >
                  {type === 'EQUAL' ? 'Equal' : type === 'EXACT' ? 'Exact (₹)' : 'Percent (%)'}
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-sm font-medium text-[#0F172A]">
                Participants ({selectedUserIds.length})
              </span>
              {groupDetails && groupDetails.members.length > 0 && (
                <button
                  type="button"
                  onClick={selectAllParticipants}
                  className="text-xs font-medium text-[#059669] hover:text-[#047857]"
                >
                  {selectedUserIds.length === groupDetails.members.length
                    ? 'Deselect all'
                    : 'Select all'}
                </button>
              )}
            </div>

            {!groupDetails ? (
              <p className="rounded-lg border border-dashed border-[#E2E8F0] p-4 text-center text-sm text-[#64748B]">
                Select a group to choose participants.
              </p>
            ) : (
              <div className="divide-y divide-[#E2E8F0] rounded-lg border border-[#E2E8F0]">
                {groupDetails.members.map((member) => {
                  const selected = selectedUserIds.includes(member.userId);
                  return (
                    <div
                      key={member.userId}
                      className="flex flex-wrap items-center justify-between gap-3 px-3 py-2.5"
                    >
                      <button
                        type="button"
                        onClick={() => toggleParticipant(member.userId)}
                        className="flex min-w-0 flex-1 items-center gap-2.5 text-left"
                      >
                        <span
                          className={cn(
                            'flex h-5 w-5 shrink-0 items-center justify-center rounded border transition-colors',
                            selected
                              ? 'border-[#059669] bg-[#059669] text-white'
                              : 'border-slate-300 bg-white'
                          )}
                        >
                          {selected && <Check className="h-3.5 w-3.5" />}
                        </span>
                        <MemberAvatar name={member.name} seed={member.userId} size="sm" />
                        <span className="truncate text-sm font-medium text-[#0F172A]">
                          {member.name} {member.userId === user?.id && <span className="text-xs text-[#64748B]">(You)</span>}
                        </span>
                      </button>

                      {selected && splitType === 'EQUAL' && (
                        <span className="text-sm font-semibold text-[#0F172A]">
                          {formatINR(equalShares[member.userId] ?? 0)}
                        </span>
                      )}

                      {selected && splitType === 'EXACT' && (
                        <div className="flex items-center gap-1">
                          <span className="text-xs text-[#64748B]">₹</span>
                          <input
                            type="number"
                            step="0.01"
                            min="0"
                            placeholder="0.00"
                            value={exactAmounts[member.userId] ?? ''}
                            onChange={(e) =>
                              setExactAmounts((prev) => ({
                                ...prev,
                                [member.userId]: e.target.value,
                              }))
                            }
                            className="h-8 w-24 rounded-md border border-[#E2E8F0] px-2 text-right text-sm focus:border-[#059669] focus:outline-none"
                          />
                        </div>
                      )}

                      {selected && splitType === 'PERCENTAGE' && (
                        <div className="flex items-center gap-2">
                          <span className="text-xs text-[#64748B]">
                            {formatINR(
                              ((amountPaise / 100) * (parseFloat(percentages[member.userId] || '0') || 0)) / 100
                            )}
                          </span>
                          <input
                            type="number"
                            step="0.01"
                            min="0"
                            max="100"
                            placeholder="0"
                            value={percentages[member.userId] ?? ''}
                            onChange={(e) =>
                              setPercentages((prev) => ({
                                ...prev,
                                [member.userId]: e.target.value,
                              }))
                            }
                            className="h-8 w-20 rounded-md border border-[#E2E8F0] px-2 text-right text-sm focus:border-[#059669] focus:outline-none"
                          />
                          <span className="text-xs text-[#64748B]">%</span>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>

        <div className="space-y-4">
          <div className="rounded-xl border border-[#E2E8F0] bg-white p-5">
            <h3 className="text-sm font-semibold text-[#0F172A]">Live summary</h3>
            <dl className="mt-4 space-y-2.5 text-sm">
              <div className="flex justify-between">
                <dt className="text-[#64748B]">Total amount</dt>
                <dd className="font-bold text-[#0F172A]">{formatINR(amountPaise / 100)}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-[#64748B]">Participants</dt>
                <dd className="font-medium text-[#0F172A]">{selectedUserIds.length}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-[#64748B]">Split method</dt>
                <dd className="font-medium text-[#0F172A]">{splitType}</dd>
              </div>
              {splitType === 'EXACT' && (
                <div className="flex justify-between border-t border-[#E2E8F0] pt-2.5">
                  <dt className="text-[#64748B]">Remaining</dt>
                  <dd
                    className={cn(
                      'font-bold',
                      Math.abs(exactRemaining) <= 0.009 ? 'text-emerald-600' : 'text-rose-600'
                    )}
                  >
                    {formatINR(exactRemaining)}
                  </dd>
                </div>
              )}
              {splitType === 'PERCENTAGE' && (
                <div className="flex justify-between border-t border-[#E2E8F0] pt-2.5">
                  <dt className="text-[#64748B]">Remaining %</dt>
                  <dd
                    className={cn(
                      'font-bold',
                      Math.abs(percentageRemaining) <= 0.009 ? 'text-emerald-600' : 'text-rose-600'
                    )}
                  >
                    {percentageRemaining.toFixed(2)}%
                  </dd>
                </div>
              )}
            </dl>

            <div className="mt-6 flex flex-col gap-2">
              <button
                type="submit"
                disabled={submitting || !selectedGroupId}
                className="flex h-10 w-full items-center justify-center gap-2 rounded-lg bg-[#059669] text-sm font-semibold text-white hover:bg-[#047857] disabled:opacity-60"
              >
                {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
                {isEditMode ? 'Update Expense' : 'Save Expense'}
              </button>
              <button
                type="button"
                onClick={() => navigate(-1)}
                disabled={submitting}
                className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white text-sm font-medium text-[#0F172A] hover:bg-slate-50"
              >
                Cancel
              </button>
            </div>
          </div>
        </div>
      </form>
    </PageContainer>
  );
}
