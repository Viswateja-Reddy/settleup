export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresIn: number;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface UserResponse {
  id: number;
  name: string;
  email: string;
}

export type GroupRole = 'ADMIN' | 'MEMBER';

export interface GroupResponse {
  id: number;
  name: string;
  description: string | null;
  createdBy: number;
  createdAt: string;
}

export interface GroupMemberResponse {
  userId: number;
  name: string;
  email: string;
  role: GroupRole;
  joinedAt: string;
}

export interface GroupDetailsResponse {
  id: number;
  name: string;
  description: string | null;
  createdBy: number;
  createdAt: string;
  members: GroupMemberResponse[];
}

export interface CreateGroupRequest {
  name: string;
  description?: string;
}

export interface AddMemberRequest {
  email: string;
}

export type SplitType = 'EQUAL' | 'EXACT' | 'PERCENTAGE';

export interface ExpenseParticipantRequest {
  userId: number;
  shareAmount?: number;
  percentage?: number;
}

export interface ExpenseRequest {
  description: string;
  amount: number;
  paidByUserId: number;
  category?: string;
  splitType: SplitType;
  participants: ExpenseParticipantRequest[];
  currency?: string;
  exchangeRate?: number;
}

export interface CategoryItem {
  code: string;
  name: string;
}

export interface ExpenseSplitResponse {
  userId: number;
  userName: string;
  userEmail: string;
  shareAmount: number;
  percentage: number | null;
}

export interface ExpenseResponse {
  id: number;
  groupId: number;
  description: string;
  amount: number;
  paidByUserId: number;
  paidByUserName: string;
  createdByUserId: number;
  createdByUserName: string;
  category: string | null;
  splitType: SplitType;
  currency: string | null;
  originalAmount: number | null;
  exchangeRate: number | null;
  splits: ExpenseSplitResponse[];
  createdAt: string;
  updatedAt: string;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export type BalanceStatus = 'OWES' | 'GETS_BACK' | 'SETTLED';

export interface MemberBalanceResponse {
  userId: number;
  userName: string;
  userEmail: string;
  totalPaid: number;
  totalShare: number;
  settlementsPaid: number;
  settlementsReceived: number;
  netBalance: number;
  status: BalanceStatus;
}

export interface GroupBalancesResponse {
  groupId: number;
  groupName: string;
  totalGroupExpenses: number;
  balances: MemberBalanceResponse[];
}

export interface PersonalGroupBalanceResponse {
  groupId: number;
  groupName: string;
  totalPaid: number;
  totalShare: number;
  settlementsPaid: number;
  settlementsReceived: number;
  netBalance: number;
  status: BalanceStatus;
}

export interface PersonalBalancesResponse {
  userId: number;
  totalNetBalance: number;
  totalOwed: number;
  totalReceivable: number;
  groupBalances: PersonalGroupBalanceResponse[];
}

export interface SuggestedPaymentResponse {
  fromUserId: number;
  fromUserName: string;
  toUserId: number;
  toUserName: string;
  amount: number;
}

export interface SimplifiedDebtsResponse {
  groupId: number;
  groupName: string;
  suggestedPayments: SuggestedPaymentResponse[];
}

export type SettlementStatus = 'COMPLETED';

export interface SettlementRequest {
  paidToUserId: number;
  amount: number;
  note?: string;
  idempotencyKey?: string;
}

export interface SettlementResponse {
  id: number;
  groupId: number;
  paidByUserId: number;
  paidByUserName: string;
  paidToUserId: number;
  paidToUserName: string;
  amount: number;
  status: SettlementStatus;
  note: string | null;
  createdAt: string;
}

export interface CategorySpend {
  category: string;
  totalAmount: number;
  expenseCount: number;
}

export interface MonthlySpend {
  month: string;
  totalAmount: number;
  expenseCount: number;
}

export interface UserSpend {
  userId: number;
  userName: string;
  totalPaid: number;
  expenseCount: number;
}

export interface GroupAnalyticsResponse {
  groupId: number;
  groupName: string;
  totalSpending: number;
  expenseCount: number;
  highestCategory: CategorySpend | null;
  categoryBreakdown: CategorySpend[];
  monthlyTrends: MonthlySpend[];
  userBreakdown: UserSpend[];
}
