import api from './api';
import type { ApiResponse, PagedResponse, SettlementRequest, SettlementResponse } from '../types';

export const settlementService = {
  async getGroupSettlements(groupId: number): Promise<SettlementResponse[]> {
    const { data } = await api.get<ApiResponse<SettlementResponse[]>>(
      `/api/groups/${groupId}/settlements`
    );
    return data.data;
  },

  async getGroupSettlementsPaged(
    groupId: number,
    page = 0,
    size = 10,
    sortBy = 'createdAt',
    sortDir: 'asc' | 'desc' = 'desc'
  ): Promise<PagedResponse<SettlementResponse>> {
    const { data } = await api.get<ApiResponse<PagedResponse<SettlementResponse>>>(
      `/api/groups/${groupId}/settlements/paged`,
      { params: { page, size, sortBy, sortDir } }
    );
    return data.data;
  },

  async recordSettlement(
    groupId: number,
    payload: SettlementRequest,
    idempotencyKey?: string
  ): Promise<SettlementResponse> {
    const headers = idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined;
    const { data } = await api.post<ApiResponse<SettlementResponse>>(
      `/api/groups/${groupId}/settlements`,
      payload,
      { headers }
    );
    return data.data;
  },
};
