import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { clearStoredToken, getStoredToken, setStoredToken } from '../services/api';
import { authService } from '../services/authService';
import type { LoginRequest, RegisterRequest, UserResponse } from '../types';

interface AuthContextValue {
  user: UserResponse | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (payload: LoginRequest, rememberMe?: boolean) => Promise<void>;
  register: (payload: RegisterRequest) => Promise<UserResponse>;
  logout: () => void;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserResponse | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const loadUser = useCallback(async () => {
    const token = getStoredToken();
    if (!token) {
      setUser(null);
      setIsLoading(false);
      return;
    }
    try {
      const me = await authService.getCurrentUser();
      setUser(me);
    } catch {
      clearStoredToken();
      setUser(null);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadUser();
  }, [loadUser]);

  useEffect(() => {
    const handleUnauthorized = () => {
      setUser(null);
      clearStoredToken();
    };
    window.addEventListener('settleup:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('settleup:unauthorized', handleUnauthorized);
  }, []);

  const login = useCallback(async (payload: LoginRequest, rememberMe = true) => {
    const res = await authService.login(payload);
    setStoredToken(res.token, rememberMe);
    const me = await authService.getCurrentUser();
    setUser(me);
  }, []);

  const register = useCallback(async (payload: RegisterRequest) => {
    return authService.register(payload);
  }, []);

  const logout = useCallback(() => {
    clearStoredToken();
    setUser(null);
  }, []);

  const refreshUser = useCallback(async () => {
    await loadUser();
  }, [loadUser]);

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: Boolean(user),
        isLoading,
        login,
        register,
        logout,
        refreshUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
