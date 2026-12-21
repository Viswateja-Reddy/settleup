import api from './api';
import type {
  ApiResponse,
  GroupBalancesResponse,
  PersonalBalancesResponse,
  SimplifiedDebtsResponse,
} from '../types';

export const balanceService = {
  async getGroupBalances(groupId: number): Promise<GroupBalancesResponse> {
    const { data } = await api.get<ApiResponse<GroupBalancesResponse>>(
      `/api/groups/${groupId}/balances`
    );
    return data.data;
  },

  async getMyBalances(): Promise<PersonalBalancesResponse> {
    const { data } = await api.get<ApiResponse<PersonalBalancesResponse>>('/api/users/me/balances');
    return data.data;
  },

  async getSimplifiedDebts(groupId: number): Promise<SimplifiedDebtsResponse> {
    const { data } = await api.get<ApiResponse<SimplifiedDebtsResponse>>(
      `/api/groups/${groupId}/simplified-debts`
    );
    return data.data;
  },
};
