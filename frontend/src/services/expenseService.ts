import api from './api';
import type {
  ApiResponse,
  CategoryItem,
  ExpenseRequest,
  ExpenseResponse,
  PagedResponse,
  SplitType,
} from '../types';

export interface ExpenseSearchParams {
  description?: string;
  paidByUserId?: number;
  splitType?: SplitType;
  category?: string;
  minAmount?: number;
  maxAmount?: number;
  startDate?: string;
  endDate?: string;
  page?: number;
  size?: number;
  sortBy?: string;
  sortDir?: 'asc' | 'desc';
}

export const expenseService = {
  async getGroupExpenses(groupId: number): Promise<ExpenseResponse[]> {
    const { data } = await api.get<ApiResponse<ExpenseResponse[]>>(
      `/api/groups/${groupId}/expenses`
    );
    return data.data;
  },

  async searchGroupExpenses(
    groupId: number,
    params: ExpenseSearchParams = {}
  ): Promise<PagedResponse<ExpenseResponse>> {
    const { data } = await api.get<ApiResponse<PagedResponse<ExpenseResponse>>>(
      `/api/groups/${groupId}/expenses/paged`,
      { params }
    );
    return data.data;
  },

  async getExpenseById(groupId: number, expenseId: number): Promise<ExpenseResponse> {
    const { data } = await api.get<ApiResponse<ExpenseResponse>>(
      `/api/groups/${groupId}/expenses/${expenseId}`
    );
    return data.data;
  },

  async createExpense(groupId: number, payload: ExpenseRequest): Promise<ExpenseResponse> {
    const { data } = await api.post<ApiResponse<ExpenseResponse>>(
      `/api/groups/${groupId}/expenses`,
      payload
    );
    return data.data;
  },

  async updateExpense(
    groupId: number,
    expenseId: number,
    payload: ExpenseRequest
  ): Promise<ExpenseResponse> {
    const { data } = await api.put<ApiResponse<ExpenseResponse>>(
      `/api/groups/${groupId}/expenses/${expenseId}`,
      payload
    );
    return data.data;
  },

  async deleteExpense(groupId: number, expenseId: number): Promise<void> {
    await api.delete<ApiResponse<null>>(`/api/groups/${groupId}/expenses/${expenseId}`);
  },

  async getCategories(): Promise<string[]> {
    const { data } = await api.get<ApiResponse<Array<CategoryItem | string>>>('/api/categories');
    if (!Array.isArray(data.data)) return [];
    return data.data
      .map((item) => (typeof item === 'string' ? item : item?.name))
      .filter((name): name is string => Boolean(name && typeof name === 'string'));
  },
};
