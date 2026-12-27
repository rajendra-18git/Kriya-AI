import { apiRequest } from './apiClient';
import type {
  ExtractTasksResponse,
  PageResponse,
  Subtask,
  Task,
  TaskCreatePayload,
  TaskPriority,
  TaskSource,
  TaskStatus,
} from '../types';

export interface ListTasksParams {
  view?: string;
  priority?: TaskPriority | '';
  status?: TaskStatus | '';
  search?: string;
  page?: number;
  size?: number;
  sortBy?: string;
  sortDir?: 'asc' | 'desc';
}

export const taskApi = {
  list: (params: ListTasksParams = {}) => {
    const qs = new URLSearchParams();
    if (params.view) qs.set('view', params.view);
    if (params.priority) qs.set('priority', params.priority);
    if (params.status) qs.set('status', params.status);
    if (params.search) qs.set('search', params.search);
    if (params.page !== undefined) qs.set('page', String(params.page));
    if (params.size !== undefined) qs.set('size', String(params.size));
    if (params.sortBy) qs.set('sortBy', params.sortBy);
    if (params.sortDir) qs.set('sortDir', params.sortDir);
    const suffix = qs.toString() ? `?${qs.toString()}` : '';
    return apiRequest<PageResponse<Task>>(`/tasks${suffix}`);
  },

  create: (payload: TaskCreatePayload) =>
    apiRequest<Task>('/tasks', { method: 'POST', body: JSON.stringify(payload) }),

  createBulk: (tasks: TaskCreatePayload[]) =>
    apiRequest<{ createdCount: number; tasks: Task[] }>('/tasks/bulk', {
      method: 'POST',
      body: JSON.stringify({ tasks }),
    }),

  update: (id: string, payload: Partial<TaskCreatePayload>) =>
    apiRequest<Task>(`/tasks/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),

  delete: (id: string) => apiRequest<void>(`/tasks/${id}`, { method: 'DELETE' }),

  updateStatus: (id: string, status: TaskStatus) =>
    apiRequest<Task>(`/tasks/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    }),

  updateSubtaskStatus: (id: string, completed: boolean) =>
    apiRequest<Subtask>(`/subtasks/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ completed }),
    }),

  extractFromText: (
    text: string,
    source: TaskSource = 'AI_TEXT',
    inputLanguage?: string,
    responseLanguage?: string
  ) =>
    apiRequest<ExtractTasksResponse>('/ai/extract-tasks', {
      method: 'POST',
      body: JSON.stringify({ text, source, inputLanguage, responseLanguage }),
    }),
};
