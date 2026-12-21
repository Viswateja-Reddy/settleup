import { ArrowLeftRight, ArrowRight, CheckCircle2, Loader2 } from 'lucide-react';
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { ConfirmDialog } from '../../components/common/ConfirmDialog';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';
import { FormField } from '../../components/common/FormField';
import { ListSkeleton } from '../../components/common/LoadingSkeleton';
import { MemberAvatar } from '../../components/common/MemberAvatar';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { useAuth } from '../../context/AuthContext';
import { balanceService } from '../../services/balanceService';
import { groupService } from '../../services/groupService';
import { settlementService } from '../../services/settlementService';
import type {
  GroupBalancesResponse,
  GroupDetailsResponse,
  GroupResponse,
  SettlementResponse,
} from '../../types';
import { formatDateTime, formatINR, getErrorMessage } from '../../utils/format';

export function SettlementsPage() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const initialGroupId = Number(searchParams.get('groupId') || 0);
  const initialPaidTo = Number(searchParams.get('paidTo') || 0);
  const initialAmount = searchParams.get('amount') || '';

  const [groups, setGroups] = useState<GroupResponse[]>([]);
  const [selectedGroupId, setSelectedGroupId] = useState<number>(initialGroupId);
  const [groupDetails, setGroupDetails] = useState<GroupDetailsResponse | null>(null);
  const [balances, setBalances] = useState<GroupBalancesResponse | null>(null);
  const [history, setHistory] = useState<SettlementResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [paidToUserId, setPaidToUserId] = useState<number>(initialPaidTo);
  const [amountStr, setAmountStr] = useState<string>(initialAmount);
  const [note, setNote] = useState<string>('');
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const loadGroupSettlementData = useCallback(
    async (gid: number) => {
      const [details, bal, settlements] = await Promise.all([
        groupService.getGroupDetails(gid),
        balanceService.getGroupBalances(gid),
        settlementService.getGroupSettlements(gid),
      ]);
      setGroupDetails(details);
      setBalances(bal);
      setHistory(
        settlements.sort(
          (a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
        )
      );

      if (initialPaidTo && details.members.some((m) => m.userId === initialPaidTo)) {
        setPaidToUserId(initialPaidTo);
      } else {
        const firstOther = details.members.find((m) => m.userId !== user?.id);
        setPaidToUserId(firstOther?.userId ?? 0);
      }
    },
    [initialPaidTo, user]
  );

  const loadInitial = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const myGroups = await groupService.getMyGroups();
      setGroups(myGroups);
      const targetId = initialGroupId || myGroups[0]?.id || 0;
      setSelectedGroupId(targetId);
      if (targetId) {
        await loadGroupSettlementData(targetId);
      }
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load settlements'));
    } finally {
      setLoading(false);
    }
  }, [initialGroupId, loadGroupSettlementData]);

  useEffect(() => {
    void loadInitial();
  }, [loadInitial]);

  const handleGroupChange = async (newGroupId: number) => {
    setSelectedGroupId(newGroupId);
    setAmountStr('');
    setNote('');
    if (!newGroupId) return;
    try {
      await loadGroupSettlementData(newGroupId);
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to load group settlements'));
    }
  };

  const myBalance = useMemo(
    () => balances?.balances.find((b) => b.userId === user?.id) ?? null,
    [balances, user]
  );

  const recipientOptions = useMemo(
    () => groupDetails?.members.filter((m) => m.userId !== user?.id) ?? [],
    [groupDetails, user]
  );

  const recipientName = useMemo(
    () => recipientOptions.find((m) => m.userId === paidToUserId)?.name ?? '',
    [recipientOptions, paidToUserId]
  );

  const recipientBalance = useMemo(
    () => balances?.balances.find((b) => b.userId === paidToUserId) ?? null,
    [balances, paidToUserId]
  );

  const maxSettleable = useMemo(() => {
    if (!myBalance || !recipientBalance) return 0;
    if (myBalance.netBalance >= 0 || recipientBalance.netBalance <= 0) return 0;
    return Math.min(Math.abs(myBalance.netBalance), recipientBalance.netBalance);
  }, [myBalance, recipientBalance]);

  const handleFormSubmit = (e: FormEvent) => {
    e.preventDefault();
    const amount = Number(amountStr);
    if (!selectedGroupId) {
      toast.error('Select a group');
      return;
    }
    if (!paidToUserId) {
      toast.error('Select a recipient');
      return;
    }
    if (!Number.isFinite(amount) || amount <= 0) {
      toast.error('Enter a valid amount greater than zero');
      return;
    }
    setConfirmOpen(true);
  };

  const confirmSettlement = async () => {
    const amount = Number(Number(amountStr).toFixed(2));
    setSubmitting(true);
    try {
      const idempotencyKey =
        typeof crypto !== 'undefined' && 'randomUUID' in crypto
          ? crypto.randomUUID()
          : `${Date.now()}-${Math.random().toString(36).slice(2)}`;

      await settlementService.recordSettlement(
        selectedGroupId,
        {
          paidToUserId,
          amount,
          note: note.trim() || undefined,
        },
        idempotencyKey
      );
      toast.success(`Recorded repayment of ${formatINR(amount)} to ${recipientName}`);
      setAmountStr('');
      setNote('');
      setConfirmOpen(false);
      await loadGroupSettlementData(selectedGroupId);
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to record settlement'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <PageContainer>
      <PageHeading
        title="Settlements"
        subtitle="Record full or partial repayments and review completed settlement history."
      />

      {loading ? (
        <ListSkeleton rows={4} />
      ) : error ? (
        <ErrorState message={error} onRetry={loadInitial} />
      ) : groups.length === 0 ? (
        <EmptyState
          icon={ArrowLeftRight}
          title="No groups available"
          description="Create a group and add expenses before recording settlements."
        />
      ) : (
        <div className="grid gap-6 lg:grid-cols-5">
          <div className="lg:col-span-2">
            <form
              onSubmit={handleFormSubmit}
              className="space-y-4 rounded-xl border border-[#E2E8F0] bg-white p-5"
            >
              <h3 className="text-base font-semibold text-[#0F172A]">Record a repayment</h3>
              <p className="text-xs text-[#64748B]">
                Payer is automatically set to you ({user?.name}).
              </p>

              <FormField label="Group" htmlFor="settle-group" required>
                <select
                  id="settle-group"
                  value={selectedGroupId}
                  onChange={(e) => void handleGroupChange(Number(e.target.value))}
                  className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
                >
                  {groups.map((g) => (
                    <option key={g.id} value={g.id}>
                      {g.name}
                    </option>
                  ))}
                </select>
              </FormField>

              <FormField label="Recipient (Paid to)" htmlFor="settle-to" required>
                <select
                  id="settle-to"
                  value={paidToUserId}
                  onChange={(e) => setPaidToUserId(Number(e.target.value))}
                  className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
                >
                  {recipientOptions.length === 0 ? (
                    <option value={0}>No other members in group</option>
                  ) : (
                    recipientOptions.map((m) => (
                      <option key={m.userId} value={m.userId}>
                        {m.name} ({m.email})
                      </option>
                    ))
                  )}
                </select>
              </FormField>

              <FormField
                label="Amount (₹)"
                htmlFor="settle-amount"
                hint={
                  maxSettleable > 0
                    ? `Max settleable now: ${formatINR(maxSettleable)}`
                    : 'Your current net balance must be negative and recipient positive.'
                }
                required
              >
                <div className="flex gap-2">
                  <input
                    id="settle-amount"
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="0.00"
                    value={amountStr}
                    onChange={(e) => setAmountStr(e.target.value)}
                    className="h-10 flex-1 rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm font-semibold text-[#0F172A] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
                  />
                  {maxSettleable > 0 && (
                    <button
                      type="button"
                      onClick={() => setAmountStr(String(maxSettleable.toFixed(2)))}
                      className="rounded-lg border border-emerald-200 bg-emerald-50 px-3 text-xs font-semibold text-[#059669] hover:bg-emerald-100"
                    >
                      Full
                    </button>
                  )}
                </div>
              </FormField>

              <FormField label="Note" htmlFor="settle-note" hint="Optional reference or UPI note">
                <input
                  id="settle-note"
                  type="text"
                  maxLength={255}
                  placeholder="e.g., Dinner repayment via UPI"
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] placeholder:text-[#64748B] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
                />
              </FormField>

              <button
                type="submit"
                disabled={submitting || recipientOptions.length === 0}
                className="flex h-10 w-full items-center justify-center gap-2 rounded-lg bg-[#059669] text-sm font-semibold text-white hover:bg-[#047857] disabled:opacity-60"
              >
                {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
                Record Settlement
              </button>
            </form>
          </div>

          <div className="space-y-3 lg:col-span-3">
            <h3 className="text-base font-semibold text-[#0F172A]">
              Settlement history ({history.length})
            </h3>
            {history.length === 0 ? (
              <EmptyState
                icon={ArrowLeftRight}
                title="No settlements recorded yet"
                description="Completed repayments in this group will appear here."
              />
            ) : (
              <div className="space-y-3">
                {history.map((s) => (
                  <div
                    key={s.id}
                    className="flex flex-col gap-3 rounded-xl border border-[#E2E8F0] bg-white p-4 sm:flex-row sm:items-center sm:justify-between"
                  >
                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-2 text-sm">
                        <MemberAvatar name={s.paidByUserName} seed={s.paidByUserId} size="sm" />
                        <span className="font-semibold text-[#0F172A]">{s.paidByUserName}</span>
                        <ArrowRight className="h-3.5 w-3.5 text-[#059669]" />
                        <MemberAvatar name={s.paidToUserName} seed={s.paidToUserId} size="sm" />
                        <span className="font-semibold text-[#0F172A]">{s.paidToUserName}</span>
                      </div>
                      <p className="text-xs text-[#64748B]">
                        {formatDateTime(s.createdAt)}
                        {s.note && ` • ${s.note}`}
                      </p>
                    </div>
                    <div className="flex items-center justify-between gap-3 sm:flex-col sm:items-end sm:gap-1">
                      <span className="text-base font-bold text-emerald-600">
                        {formatINR(s.amount)}
                      </span>
                      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2 py-0.5 text-[11px] font-semibold text-emerald-700">
                        <CheckCircle2 className="h-3 w-3" />
                        {s.status}
                      </span>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      <ConfirmDialog
        open={confirmOpen}
        title="Confirm settlement"
        description={`Record a repayment of ${formatINR(amountStr)} to ${recipientName}? This will immediately update group balances.`}
        confirmLabel="Confirm & Record"
        isLoading={submitting}
        onConfirm={() => void confirmSettlement()}
        onCancel={() => setConfirmOpen(false)}
      />
    </PageContainer>
  );
}
