import { apiRequest } from './apiClient';
import type { AuthResponse, User } from '../types';

export const authApi = {
  login: (email: string, password: string) =>
    apiRequest<AuthResponse>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }, false),

  register: (payload: { name: string; email: string; password: string; timezone?: string; preferredLanguage?: string }) =>
    apiRequest<AuthResponse>('/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    }, false),

  guestLogin: () =>
    apiRequest<AuthResponse>('/auth/guest', {
      method: 'POST',
    }, false),

  me: () => apiRequest<User>('/auth/me'),
};
