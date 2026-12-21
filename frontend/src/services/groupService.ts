import api from './api';
import type {
  AddMemberRequest,
  ApiResponse,
  CreateGroupRequest,
  GroupDetailsResponse,
  GroupMemberResponse,
  GroupResponse,
} from '../types';

export const groupService = {
  async getMyGroups(): Promise<GroupResponse[]> {
    const { data } = await api.get<ApiResponse<GroupResponse[]>>('/api/groups');
    return data.data;
  },

  async getGroupDetails(groupId: number): Promise<GroupDetailsResponse> {
    const { data } = await api.get<ApiResponse<GroupDetailsResponse>>(`/api/groups/${groupId}`);
    return data.data;
  },

  async createGroup(payload: CreateGroupRequest): Promise<GroupResponse> {
    const { data } = await api.post<ApiResponse<GroupResponse>>('/api/groups', payload);
    return data.data;
  },

  async addMember(groupId: number, payload: AddMemberRequest): Promise<GroupMemberResponse> {
    const { data } = await api.post<ApiResponse<GroupMemberResponse>>(
      `/api/groups/${groupId}/members`,
      payload
    );
    return data.data;
  },

  async removeMember(groupId: number, userId: number): Promise<void> {
    await api.delete<ApiResponse<null>>(`/api/groups/${groupId}/members/${userId}`);
  },
};
