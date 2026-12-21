import { Plus, Users } from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';
import { LoadingSkeleton } from '../../components/common/LoadingSkeleton';
import { SearchBar } from '../../components/common/SearchBar';
import { CreateGroupModal } from '../../components/groups/CreateGroupModal';
import { GroupCard } from '../../components/groups/GroupCard';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { balanceService } from '../../services/balanceService';
import { groupService } from '../../services/groupService';
import type { GroupDetailsResponse, PersonalBalancesResponse } from '../../types';
import { getErrorMessage } from '../../utils/format';

export function MyGroupsPage() {
  const [groups, setGroups] = useState<GroupDetailsResponse[]>([]);
  const [balances, setBalances] = useState<PersonalBalancesResponse | null>(null);
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [createOpen, setCreateOpen] = useState(false);

  const loadGroups = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [myGroups, myBalances] = await Promise.all([
        groupService.getMyGroups(),
        balanceService.getMyBalances(),
      ]);
      const details = await Promise.all(myGroups.map((g) => groupService.getGroupDetails(g.id)));
      setGroups(details);
      setBalances(myBalances);
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load groups'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadGroups();
  }, [loadGroups]);

  const balanceMap = useMemo(() => {
    const map = new Map<number, { netBalance: number; status: 'OWES' | 'GETS_BACK' | 'SETTLED' }>();
    balances?.groupBalances.forEach((gb) =>
      map.set(gb.groupId, { netBalance: gb.netBalance, status: gb.status })
    );
    return map;
  }, [balances]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return groups;
    return groups.filter(
      (g) =>
        g.name.toLowerCase().includes(q) || (g.description?.toLowerCase().includes(q) ?? false)
    );
  }, [groups, search]);

  return (
    <PageContainer>
      <PageHeading
        title="My Groups"
        subtitle="Manage your shared expense groups and members."
        action={
          <button
            type="button"
            onClick={() => setCreateOpen(true)}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857]"
          >
            <Plus className="h-4 w-4" />
            Create Group
          </button>
        }
      />

      <SearchBar
        value={search}
        onChange={setSearch}
        placeholder="Search groups by name or description..."
        className="max-w-md"
      />

      {loading ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 3 }).map((_, i) => (
            <div key={i} className="rounded-xl border border-[#E2E8F0] bg-white p-5">
              <LoadingSkeleton className="h-5 w-36" />
              <LoadingSkeleton className="mt-2 h-4 w-full" />
              <LoadingSkeleton className="mt-5 h-8 w-28" />
            </div>
          ))}
        </div>
      ) : error ? (
        <ErrorState message={error} onRetry={loadGroups} />
      ) : filtered.length === 0 ? (
        <EmptyState
          icon={Users}
          title={groups.length === 0 ? 'No groups yet' : 'No matching groups'}
          description={
            groups.length === 0
              ? 'Create your first group to start tracking shared expenses with friends.'
              : 'Try a different search term.'
          }
          action={
            groups.length === 0 ? (
              <button
                type="button"
                onClick={() => setCreateOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857]"
              >
                <Plus className="h-4 w-4" />
                Create Group
              </button>
            ) : undefined
          }
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {filtered.map((group) => {
            const bal = balanceMap.get(group.id);
            return (
              <GroupCard
                key={group.id}
                group={group}
                members={group.members}
                netBalance={bal?.netBalance}
                balanceStatus={bal?.status}
              />
            );
          })}
        </div>
      )}

      <CreateGroupModal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onCreated={() => void loadGroups()}
      />
    </PageContainer>
  );
}
