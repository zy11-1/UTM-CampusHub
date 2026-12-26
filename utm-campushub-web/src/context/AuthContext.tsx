import React, { createContext, useContext, useEffect, useState } from 'react';
import { authApi } from '../api/services';
import { RegisterRequest, UserProfile } from '../types/api';

interface AuthContextType {
  user: UserProfile | null;
  loading: boolean;
  login: (matricNo: string, password: string) => Promise<void>;
  register: (payload: RegisterRequest) => Promise<void>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [loading, setLoading] = useState(true);

  const refreshProfile = async () => {
    try {
      const profile = await authApi.me();
      setUser(profile);
    } catch {
      setUser(null);
      localStorage.removeItem('campushub_access_token');
      localStorage.removeItem('campushub_refresh_token');
    }
  };

  useEffect(() => {
    const token = localStorage.getItem('campushub_access_token');
    if (token) {
      refreshProfile().finally(() => setLoading(false));
    } else {
      setLoading(false);
    }
  }, []);

  const login = async (matricNo: string, password: string) => {
    const res = await authApi.login(matricNo, password);
    localStorage.setItem('campushub_access_token', res.accessToken);
    localStorage.setItem('campushub_refresh_token', res.refreshToken);
    setUser(res.user);
  };

  const register = async (payload: RegisterRequest) => {
    const res = await authApi.register(payload);
    localStorage.setItem('campushub_access_token', res.accessToken);
    localStorage.setItem('campushub_refresh_token', res.refreshToken);
    setUser(res.user);
  };

  const logout = async () => {
    try {
      const refreshToken = localStorage.getItem('campushub_refresh_token');
      await authApi.logout(refreshToken);
    } finally {
      localStorage.removeItem('campushub_access_token');
      localStorage.removeItem('campushub_refresh_token');
      setUser(null);
    }
  };

  return (
      <AuthContext.Provider value={{ user, loading, login, register, logout, refreshProfile }}>
        {children}
      </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
};