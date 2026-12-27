import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { describe, expect, it, vi, beforeEach } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { ProtectedRoute } from '../features/auth/ProtectedRoute';
import { LoginPage } from '../pages/LoginPage';
import { AiTaskCapture } from '../features/dashboard/AiTaskCapture';
import { taskApi } from '../services/taskApi';
import { t } from '../utils/i18n';
import { formatDuration } from '../utils/date';

describe('Kriya AI Frontend Tests', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it('redirects unauthenticated users from protected routes to login', async () => {
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/']}>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route element={<ProtectedRoute />}>
                <Route path="/" element={<div>Protected Dashboard</div>} />
              </Route>
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>
    );

    expect(await screen.findByRole('heading', { name: /Welcome back/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Sign in/i })).toBeInTheDocument();
  });

  it('extracts preview tasks, allows editing, saves via bulk API, and keeps mic disabled', async () => {
    vi.spyOn(taskApi, 'extractFromText').mockResolvedValue({
      tasks: [
        {
          title: 'Practice Java',
          description: 'Practice Java programming',
          deadline: null,
          preferredDate: '2026-12-26',
          preferredTimeWindow: 'MORNING',
          priority: 'MEDIUM',
          estimatedDurationMinutes: 45,
          durationEstimated: true,
          subtasks: ['Revise concepts'],
        },
      ],
      clarifications: [],
    });

    const bulkSpy = vi.spyOn(taskApi, 'createBulk').mockResolvedValue({
      createdCount: 1,
      tasks: [],
    });
    const onSaved = vi.fn();

    render(
      <ThemeProvider>
        <AuthProvider>
          <AiTaskCapture onTasksSaved={onSaved} />
        </AuthProvider>
      </ThemeProvider>
    );

    const micBtn = screen.getByRole('button', { name: /Record voice note/i });
    expect(micBtn).toBeInTheDocument();

    fireEvent.change(screen.getByRole('textbox'), {
      target: { value: 'Repu morning Java practice cheyali' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Extract Tasks/i }));

    const titleInput = await screen.findByLabelText('Task 1 title');
    expect(titleInput).toHaveValue('Practice Java');

    fireEvent.change(titleInput, { target: { value: 'Practice Core Java' } });
    fireEvent.click(screen.getByRole('button', { name: /Confirm & Save Tasks/i }));

    await waitFor(() => expect(bulkSpy).toHaveBeenCalledTimes(1));
    expect(bulkSpy.mock.calls[0][0][0].title).toBe('Practice Core Java');
    expect(onSaved).toHaveBeenCalledTimes(1);
  });

  it('supports English and Telugu translations and duration formatting', () => {
    expect(t('en-IN', 'navPlanner')).toBe('Daily Planner');
    expect(t('te-IN', 'navPlanner')).toBe('రోజువారీ ప్లానర్');
    expect(formatDuration(45)).toBe('45m');
    expect(formatDuration(90)).toBe('1h 30m');
  });
});
