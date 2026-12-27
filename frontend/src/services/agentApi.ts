import { apiRequest } from './apiClient';
import type { LanguageCapability } from '../utils/languages';

export type ActionType =
  | 'NONE'
  | 'DRAFT_EMAIL'
  | 'DRAFT_DOCUMENT'
  | 'SUMMARIZE_TEXT'
  | 'BREAK_DOWN_TASK'
  | 'CREATE_CALENDAR_EVENT'
  | 'CREATE_STUDY_GUIDE';

export type ExecutionStatus =
  | 'PENDING'
  | 'NEEDS_INPUT'
  | 'RUNNING'
  | 'AWAITING_APPROVAL'
  | 'APPROVED'
  | 'FAILED'
  | 'CANCELLED';

export interface ToolDefinition {
  actionType: ActionType;
  name: string;
  description: string;
  deterministic: boolean;
  implemented: boolean;
  requiredParameters: string[];
  optionalParameters: string[];
  outputFormat: string;
}

export interface AgentExecution {
  id: string;
  taskId: string | null;
  taskTitle: string | null;
  actionType: ActionType;
  status: ExecutionStatus;
  requestText: string | null;
  inputParameters: Record<string, unknown>;
  outputContent: Record<string, unknown> | null;
  missingFields: string[];
  errorMessage: string | null;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
  approvedAt: string | null;
  version: number;
}

export interface AgentOverview {
  awaitingApproval: number;
  approved: number;
  needsInput: number;
  failed: number;
  running: number;
  total: number;
}

export interface NextActionRecommendation {
  recommendationType: string;
  title: string;
  reason: string;
  actionType: ActionType;
  taskId: string | null;
  executionId: string | null;
  estimatedDurationMinutes: number | null;
  ctaLabel: string;
  targetRoute: string;
}

export const agentApi = {
  listLanguages: () => apiRequest<LanguageCapability[]>('/languages'),
  getOverview: () => apiRequest<AgentOverview>('/agent/overview'),
  getNextAction: () => apiRequest<NextActionRecommendation>('/agent/next-action'),
  listTools: () => apiRequest<ToolDefinition[]>('/agent/tools'),
  createExecution: (payload: {
    actionType: ActionType;
    requestText?: string;
    parameters?: Record<string, unknown>;
    responseLanguage?: string;
  }) =>
    apiRequest<AgentExecution>('/agent/executions', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  listExecutions: () =>
    apiRequest<{ content: AgentExecution[] }>('/agent/executions?page=0&size=15'),
  approveExecution: (id: string, approved: boolean, editedOutput?: Record<string, unknown>) =>
    apiRequest<AgentExecution>(`/agent/executions/${id}/approve`, {
      method: 'POST',
      body: JSON.stringify({ approved, markTaskCompleted: false, editedOutput }),
    }),
  applySubtasks: (
    id: string,
    payload: { taskId?: string; subtaskTitles: string[]; replaceExisting?: boolean }
  ) =>
    apiRequest(`/agent/executions/${id}/apply-subtasks`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  downloadOutput: async (id: string, fallbackName: string) => {
    const token = localStorage.getItem('taskpilot_token');
    const res = await fetch(`/api/agent/executions/${id}/download`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    if (!res.ok) throw new Error('Unable to download output');
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fallbackName;
    a.click();
    URL.revokeObjectURL(url);
  },
  exportDailyScheduleIcs: async (date?: string) => {
    const token = localStorage.getItem('taskpilot_token');
    const qs = date ? `?date=${encodeURIComponent(date)}` : '';
    const res = await fetch(`/api/agent/calendar/export${qs}`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    if (!res.ok) throw new Error('Unable to export calendar schedule');
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `kriya-schedule-${date || 'today'}.ics`;
    a.click();
    URL.revokeObjectURL(url);
  },
};
