import { apiRequest } from './apiClient';
import type { DashboardResponse, GeneratePlanResponse, PlannerResponse, User } from '../types';

export const plannerApi = {
  getDashboard: () => apiRequest<DashboardResponse>('/dashboard'),

  getPlan: (date: string) => apiRequest<PlannerResponse>(`/planner?date=${encodeURIComponent(date)}`),

  generate: (date: string, replaceExisting = false) =>
    apiRequest<GeneratePlanResponse>('/planner/generate', {
      method: 'POST',
      body: JSON.stringify({ date, replaceExisting }),
    }),

  confirm: (
    date: string,
    blocks: { taskId: string; startTime: string; endTime: string }[],
    replaceExisting = false
  ) =>
    apiRequest<PlannerResponse>('/planner/confirm', {
      method: 'POST',
      body: JSON.stringify({ date, blocks, replaceExisting }),
    }),
};

export const settingsApi = {
  get: () => apiRequest<User>('/settings'),

  update: (payload: {
    name: string;
    timezone: string;
    preferredLanguage: 'en-IN' | 'te-IN';
    workingHoursStart: string;
    workingHoursEnd: string;
    breakMinutes: number;
  }) =>
    apiRequest<User>('/settings', {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
};
