import api from './api';
import type { ApiResponse, LoginRequest, LoginResponse, RegisterRequest, UserResponse } from '../types';

export const authService = {
  async login(payload: LoginRequest): Promise<LoginResponse> {
    const { data } = await api.post<ApiResponse<LoginResponse>>('/api/auth/login', payload);
    return data.data;
  },

  async register(payload: RegisterRequest): Promise<UserResponse> {
    const { data } = await api.post<ApiResponse<UserResponse>>('/api/auth/register', payload);
    return data.data;
  },

  async getCurrentUser(): Promise<UserResponse> {
    const { data } = await api.get<ApiResponse<UserResponse>>('/api/users/me');
    return data.data;
  },
};
