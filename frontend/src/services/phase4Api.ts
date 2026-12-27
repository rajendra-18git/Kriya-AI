import { apiRequest } from './apiClient';
import type { ScheduleBlock, TaskPriority } from '../types';

export interface TranscribeResponse {
  transcript: string;
  detectedLanguage: string;
  detectedLanguageName?: string;
  detectedLanguageNativeName?: string;
  inputLanguageRequested?: string;
  llmSupported?: boolean;
  ttsSupported?: boolean;
  durationSeconds: number;
  model: string;
}

export interface AiUsageSummary {
  sttRequests: number;
  extractionRequests: number;
  ttsRequests: number;
  requestsLast24Hours: number;
  dailyRequestLimit: number;
  estimatedSpendInr: number;
  maxEstimatedSpendInr: number;
  costIsEstimate: boolean;
  note: string;
}

export interface RescheduleSuggestion {
  blockId: string;
  taskId: string;
  taskTitle: string;
  priority: TaskPriority;
  remainingDurationMinutes: number;
  previousStart: string;
  previousEnd: string;
  proposedStart: string;
  proposedEnd: string;
  deadline: string | null;
  deadlineConflict: boolean;
  deadlineWarning: string | null;
  reason: string;
}

export interface FocusRecommendation {
  taskId: string;
  title: string;
  description: string | null;
  priority: TaskPriority;
  deadline: string | null;
  remainingDurationMinutes: number;
  firstIncompleteSubtask: string | null;
  reason: string;
}

export interface FocusSession {
  id: string;
  taskId: string;
  taskTitle: string;
  priority: TaskPriority;
  firstIncompleteSubtask: string | null;
  plannedDurationMinutes: number;
  remainingTaskDurationMinutes: number;
  actualFocusSeconds: number;
  status: 'ACTIVE' | 'PAUSED' | 'COMPLETED';
  startedAt: string;
  lastResumedAt: string | null;
  endedAt: string | null;
  serverNow: string;
}

export interface BriefingResponse {
  date: string;
  language: string;
  scriptText: string;
  audioBase64: string | null;
  mimeType: string | null;
  cached: boolean;
  audioAvailable: boolean;
  ttsSupported?: boolean;
  fallbackSpokenLanguage?: string | null;
  fallbackSpokenLanguageName?: string | null;
  model: string;
  fallbackMessage: string | null;
}

export const phase4Api = {
  transcribeAudio: (
    blob: Blob,
    durationSeconds: number,
    filename = 'recording.webm',
    languageCode = 'unknown'
  ) => {
    const form = new FormData();
    form.append('file', blob, filename);
    form.append('durationSeconds', String(durationSeconds.toFixed(1)));
    form.append('languageCode', languageCode || 'unknown');
    form.append('mode', 'codemix');
    return apiRequest<TranscribeResponse>('/ai/transcribe', {
      method: 'POST',
      body: form,
    });
  },

  getAiUsage: () => apiRequest<AiUsageSummary>('/ai/usage'),

  getRescheduleSuggestions: () =>
    apiRequest<RescheduleSuggestion[]>('/planner/reschedule-suggestions'),

  applyReschedule: (payload: {
    blockId: string;
    action: 'ACCEPT' | 'EDIT' | 'REJECT';
    newStartTime?: string;
    newEndTime?: string;
    reason?: string;
  }) =>
    apiRequest<ScheduleBlock>('/planner/reschedule', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getFocusRecommendation: () =>
    apiRequest<FocusRecommendation | undefined>('/focus/recommendation'),

  getActiveFocusSession: () =>
    apiRequest<FocusSession | undefined>('/focus/active'),

  startFocus: (taskId: string, plannedDurationMinutes: number) =>
    apiRequest<FocusSession>('/focus/start', {
      method: 'POST',
      body: JSON.stringify({ taskId, plannedDurationMinutes }),
    }),

  pauseFocus: (sessionId: string) =>
    apiRequest<FocusSession>(`/focus/${sessionId}/pause`, { method: 'POST' }),

  resumeFocus: (sessionId: string) =>
    apiRequest<FocusSession>(`/focus/${sessionId}/resume`, { method: 'POST' }),

  finishFocus: (sessionId: string, markTaskCompleted: boolean) =>
    apiRequest<FocusSession>(`/focus/${sessionId}/finish`, {
      method: 'POST',
      body: JSON.stringify({ markTaskCompleted }),
    }),

  getWrittenBriefing: (language: string, date?: string) =>
    apiRequest<BriefingResponse>('/briefing/text', {
      method: 'POST',
      body: JSON.stringify({ language, date }),
    }),

  getAudioBriefing: (language: string, date?: string) =>
    apiRequest<BriefingResponse>('/briefing/audio', {
      method: 'POST',
      body: JSON.stringify({ language, date }),
    }),
};
