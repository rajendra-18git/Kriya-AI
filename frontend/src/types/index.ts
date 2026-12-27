export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'COMPLETED';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type TimeWindow = 'MORNING' | 'AFTERNOON' | 'EVENING' | 'ANY';
export type TaskSource = 'MANUAL' | 'AI_TEXT' | 'AI_VOICE';
export type ScheduleBlockStatus = 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED' | 'MISSED' | 'CANCELLED';

export interface User {
  id: string;
  name: string;
  email: string;
  timezone: string;
  preferredLanguage: string;
  workingHoursStart: string;
  workingHoursEnd: string;
  breakMinutes: number;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  user: User;
}

export interface Subtask {
  id: string;
  title: string;
  completed: boolean;
  displayOrder: number;
}

export interface Task {
  id: string;
  title: string;
  description: string | null;
  priority: TaskPriority;
  status: TaskStatus;
  deadline: string | null;
  preferredDate: string | null;
  preferredTimeWindow: TimeWindow;
  estimatedDurationMinutes: number;
  durationAiEstimated: boolean;
  priorityAiEstimated: boolean;
  source: TaskSource;
  overdue: boolean;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
  subtasks: Subtask[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface ExtractedTask {
  title: string;
  description: string | null;
  deadline: string | null;
  preferredDate: string | null;
  preferredTimeWindow: TimeWindow;
  priority: TaskPriority;
  estimatedDurationMinutes: number;
  durationEstimated: boolean;
  subtasks: string[];
}

export interface ExtractTasksResponse {
  tasks: ExtractedTask[];
  clarifications: string[];
  inputLanguage?: string;
  detectedLanguage?: string;
  responseLanguage?: string;
}

export interface TaskCreatePayload {
  title: string;
  description?: string | null;
  priority?: TaskPriority;
  deadline?: string | null;
  preferredDate?: string | null;
  preferredTimeWindow?: TimeWindow;
  estimatedDurationMinutes?: number;
  durationEstimated?: boolean;
  priorityEstimated?: boolean;
  source?: TaskSource;
  subtasks?: string[];
}

export interface ScheduleBlock {
  id: string;
  taskId: string;
  taskTitle: string;
  priority: TaskPriority;
  taskStatus: TaskStatus;
  preferredTimeWindow: TimeWindow;
  durationMinutes: number;
  startTime: string;
  endTime: string;
  status: ScheduleBlockStatus;
  version: number;
}

export interface ProposedBlock {
  taskId: string;
  taskTitle: string;
  priority: TaskPriority;
  preferredTimeWindow: TimeWindow;
  durationMinutes: number;
  startTime: string;
  endTime: string;
  deadline: string | null;
  existing: boolean;
}

export interface UnscheduledTask {
  taskId: string;
  taskTitle: string;
  priority: TaskPriority;
  estimatedDurationMinutes: number;
  reason: string;
}

export interface PlannerResponse {
  date: string;
  timezone: string;
  workingHoursStart: string;
  workingHoursEnd: string;
  breakMinutes: number;
  totalCapacityMinutes: number;
  plannedMinutes: number;
  remainingMinutes: number;
  scheduledBlocks: ScheduleBlock[];
  unscheduledTasks: UnscheduledTask[];
}

export interface GeneratePlanResponse {
  date: string;
  timezone: string;
  workingHoursStart: string;
  workingHoursEnd: string;
  breakMinutes: number;
  totalCapacityMinutes: number;
  totalPlannedMinutes: number;
  remainingMinutes: number;
  proposedBlocks: ProposedBlock[];
  unscheduledTasks: UnscheduledTask[];
}

export interface Suggestion {
  type: string;
  title: string;
  description: string;
  taskId: string | null;
}

export interface DashboardResponse {
  date: string;
  timezone: string;
  workingHoursStart: string;
  workingHoursEnd: string;
  breakMinutes: number;
  scheduledTasksToday: number;
  completedScheduledTasks: number;
  pendingScheduledTasks: number;
  completionPercentage: number;
  completedDurationMinutes: number;
  remainingDurationMinutes: number;
  totalCapacityMinutes: number;
  overdueCount: number;
  unscheduledCount: number;
  todayBlocks: ScheduleBlock[];
  upcomingDeadlines: Task[];
  suggestions: Suggestion[];
}

export interface ApiErrorPayload {
  status: number;
  error: string;
  message: string;
  fieldErrors?: Record<string, string>;
}
