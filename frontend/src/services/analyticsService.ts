import api from './api';
import type { ApiResponse, GroupAnalyticsResponse } from '../types';

export const analyticsService = {
  async getGroupAnalytics(groupId: number): Promise<GroupAnalyticsResponse> {
    const { data } = await api.get<ApiResponse<GroupAnalyticsResponse>>(
      `/api/groups/${groupId}/analytics`
    );
    return data.data;
  },
};
