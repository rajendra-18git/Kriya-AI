import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import type { User } from '../types';
import { authApi } from '../services/authApi';
import { getStoredToken, setUnauthorizedHandler } from '../services/apiClient';
import type { LangCode } from '../utils/i18n';

interface AuthContextValue {
  user: User | null;
  token: string | null;
  loading: boolean;
  language: LangCode;
  setLanguage: (lang: LangCode) => void;
  login: (email: string, password: string) => Promise<void>;
  loginAsGuest: () => Promise<void>;
  register: (payload: { name: string; email: string; password: string; timezone?: string; preferredLanguage?: string }) => Promise<void>;
  logout: () => void;
  setUser: (user: User) => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [token, setToken] = useState<string | null>(() => getStoredToken());
  const [loading, setLoading] = useState<boolean>(Boolean(getStoredToken()));
  const [language, setLanguageState] = useState<LangCode>(() => {
    const saved = localStorage.getItem('taskpilot_lang');
    return saved || 'en-IN';
  });

  const logout = useCallback(() => {
    localStorage.removeItem('taskpilot_token');
    setToken(null);
    setUser(null);
  }, []);

  const setLanguage = useCallback((lang: LangCode) => {
    setLanguageState(lang);
    localStorage.setItem('taskpilot_lang', lang);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
  }, [logout]);

  useEffect(() => {
    if (!token) {
      setLoading(false);
      return;
    }
    let active = true;
    authApi
      .me()
      .then((profile) => {
        if (!active) return;
        setUser(profile);
        if (profile.preferredLanguage) {
          setLanguage(profile.preferredLanguage);
        }
      })
      .catch(() => {
        if (active) logout();
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [token, logout, setLanguage]);

  const login = useCallback(async (email: string, password: string) => {
    const res = await authApi.login(email, password);
    localStorage.setItem('taskpilot_token', res.accessToken);
    setToken(res.accessToken);
    setUser(res.user);
    setLanguage(res.user.preferredLanguage);
  }, [setLanguage]);

  const loginAsGuest = useCallback(async () => {
    const res = await authApi.guestLogin();
    localStorage.setItem('taskpilot_token', res.accessToken);
    setToken(res.accessToken);
    setUser(res.user);
    setLanguage(res.user.preferredLanguage);
  }, [setLanguage]);

  const register = useCallback(
    async (payload: { name: string; email: string; password: string; timezone?: string; preferredLanguage?: string }) => {
      const res = await authApi.register(payload);
      localStorage.setItem('taskpilot_token', res.accessToken);
      setToken(res.accessToken);
      setUser(res.user);
      setLanguage(res.user.preferredLanguage);
    },
    [setLanguage]
  );

  return (
    <AuthContext.Provider value={{ user, token, loading, language, setLanguage, login, loginAsGuest, register, logout, setUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
