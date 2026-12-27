import { FormEvent, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, Copy, Download, Globe, Sparkles, Timer } from 'lucide-react';
import {
  agentApi,
  type ActionType,
  type AgentExecution,
  type ToolDefinition,
} from '../services/agentApi';
import { taskApi } from '../services/taskApi';
import { useAuth } from '../context/AuthContext';
import { ErrorBanner } from '../components/Feedback';
import { SearchableLanguageSelect } from '../components/SearchableLanguageSelect';
import {
  AUTO_LANG_CODE,
  DEFAULT_LANGUAGES,
  formatLanguageLabel,
  getStoredLang,
  getTextDirection,
  setStoredLang,
  type LanguageCapability,
} from '../utils/languages';
import { VoiceRecorder } from '../features/dashboard/VoiceRecorder';

interface BreakdownSubtask {
  title: string;
  estimatedDurationMinutes: number;
  order: number;
}

interface FlashcardItem {
  front: string;
  back: string;
}

interface QuizItem {
  question: string;
  options: string[];
  correctIndex: number;
  explanation: string;
}

interface SummaryActionItem {
  title: string;
  deadline: string | null;
  estimatedDurationMinutes: number;
}

export function ActionAgentPage() {
  const { language, user } = useAuth();
  const [languages, setLanguages] = useState<LanguageCapability[]>(DEFAULT_LANGUAGES);
  const [tools, setTools] = useState<ToolDefinition[]>([]);
  const [executions, setExecutions] = useState<AgentExecution[]>([]);
  const [actionType, setActionType] = useState<ActionType>('BREAK_DOWN_TASK');
  const [inputLanguage, setInputLanguage] = useState<string>(() =>
    getStoredLang('kriya_input_lang', AUTO_LANG_CODE)
  );
  const [responseLanguage, setResponseLanguage] = useState<string>(() =>
    getStoredLang('kriya_response_lang', language || 'en-IN')
  );
  const [detectedLanguage, setDetectedLanguage] = useState<string | null>(null);

  // Shared & tool-specific form fields
  const [requestText, setRequestText] = useState('');
  const [details, setDetails] = useState('');
  const [recipient, setRecipient] = useState('');
  const [purpose, setPurpose] = useState('');
  const [topic, setTopic] = useState('');
  const [documentType, setDocumentType] = useState('report_outline');
  const [taskTitle, setTaskTitle] = useState('');
  const [studyMode, setStudyMode] = useState('explain_and_practice');
  const [studyLevel, setStudyLevel] = useState('beginner');
  const [studyMaterial, setStudyMaterial] = useState('');
  const [summaryMode, setSummaryMode] = useState('quick_summary');
  const [sourceText, setSourceText] = useState('');
  const [eventDate, setEventDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [eventStart, setEventStart] = useState('09:00');
  const [eventDuration, setEventDuration] = useState('45');
  const [eventReminder, setEventReminder] = useState('10');

  const [running, setRunning] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [active, setActive] = useState<AgentExecution | null>(null);
  const [copied, setCopied] = useState(false);

  // Interactive output states
  const [selectedSubtasks, setSelectedSubtasks] = useState<Record<number, boolean>>({});
  const [editedSubtasks, setEditedSubtasks] = useState<Record<number, string>>({});
  const [selectedActions, setSelectedActions] = useState<Record<number, boolean>>({});
  const [flippedCards, setFlippedCards] = useState<Record<number, boolean>>({});
  const [quizAnswers, setQuizAnswers] = useState<Record<number, number>>({});
  const [quizSubmitted, setQuizSubmitted] = useState(false);

  useEffect(() => {
    agentApi.listLanguages().then(setLanguages).catch(() => {});
    agentApi.listTools().then(setTools).catch(() => {});
    agentApi
      .listExecutions()
      .then((res) => setExecutions(res.content || []))
      .catch(() => {});
  }, []);

  useEffect(() => {
    setSelectedSubtasks({});
    setEditedSubtasks({});
    setSelectedActions({});
    setFlippedCards({});
    setQuizAnswers({});
    setQuizSubmitted(false);
  }, [active?.id]);

  async function handleRun(e: FormEvent) {
    e.preventDefault();
    if (running) return;
    setError(null);
    setNotice(null);
    setRunning(true);

    const parameters: Record<string, unknown> = { language: responseLanguage };
    if (actionType === 'DRAFT_EMAIL') {
      if (recipient.trim()) parameters.recipient = recipient.trim();
      if (purpose.trim()) parameters.purpose = purpose.trim();
      if (details.trim()) parameters.details = details.trim();
    } else if (actionType === 'DRAFT_DOCUMENT') {
      if (topic.trim()) parameters.topic = topic.trim();
      if (documentType.trim()) parameters.documentType = documentType.trim();
      if (details.trim()) parameters.details = details.trim();
    } else if (actionType === 'BREAK_DOWN_TASK') {
      if (taskTitle.trim()) parameters.taskTitle = taskTitle.trim();
      if (details.trim()) parameters.description = details.trim();
    } else if (actionType === 'CREATE_STUDY_GUIDE') {
      if (topic.trim()) parameters.topic = topic.trim();
      parameters.mode = studyMode;
      parameters.level = studyLevel;
      if (studyMaterial.trim()) parameters.studyMaterial = studyMaterial.trim();
    } else if (actionType === 'SUMMARIZE_TEXT') {
      if (sourceText.trim()) parameters.sourceText = sourceText.trim();
      parameters.mode = summaryMode;
    } else if (actionType === 'CREATE_CALENDAR_EVENT') {
      if (taskTitle.trim()) parameters.title = taskTitle.trim();
      parameters.date = eventDate;
      parameters.startTime = eventStart;
      parameters.durationMinutes = eventDuration;
      parameters.timezone = user?.timezone || 'Asia/Kolkata';
      parameters.reminderMinutes = eventReminder;
      if (details.trim()) parameters.description = details.trim();
    }

    try {
      const res = await agentApi.createExecution({
        actionType,
        requestText: requestText.trim() || undefined,
        parameters,
        responseLanguage,
      });
      setActive(res);
      setExecutions((prev) => [res, ...prev.filter((item) => item.id !== res.id)]);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to execute action');
    } finally {
      setRunning(false);
    }
  }

  async function handleApprove(exec: AgentExecution, approved: boolean) {
    try {
      const updated = await agentApi.approveExecution(exec.id, approved);
      setActive(updated);
      setExecutions((prev) => prev.map((e) => (e.id === updated.id ? updated : e)));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to update execution approval');
    }
  }

  async function handleSaveSummaryActionItems(items: SummaryActionItem[]) {
    const picked = items.filter((_, i) => selectedActions[i] !== false);
    if (picked.length === 0) return;
    try {
      await taskApi.createBulk(
        picked.map((a) => ({
          title: a.title,
          deadline: a.deadline,
          estimatedDurationMinutes: a.estimatedDurationMinutes,
          durationEstimated: true,
          source: 'AI_TEXT',
        }))
      );
      setNotice(`Saved ${picked.length} action item(s) to My Tasks.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save action items');
    }
  }

  const out = active?.outputContent || {};
  const outputMarkdown = typeof out.markdown === 'string' ? out.markdown : '';
  const breakdownSubtasks = (Array.isArray(out.subtasks) ? out.subtasks : []) as BreakdownSubtask[];
  const flashcards = (Array.isArray(out.flashcards) ? out.flashcards : []) as FlashcardItem[];
  const quiz = (Array.isArray(out.quiz) ? out.quiz : []) as QuizItem[];
  const summaryActions = (Array.isArray(out.actionItems) ? out.actionItems : []) as SummaryActionItem[];
  const keyPoints = (Array.isArray(out.keyPoints) ? out.keyPoints : []) as string[];

  const quizScore = quiz.reduce(
    (acc, q, i) => acc + (quizAnswers[i] === q.correctIndex ? 1 : 0),
    0
  );

  function copyOutput() {
    if (!outputMarkdown) return;
    navigator.clipboard.writeText(outputMarkdown).then(() => {
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    });
  }

  const downloadExt = active?.actionType === 'CREATE_CALENDAR_EVENT' ? 'ics' : 'md';

  return (
    <div className="space-y-6">
      <section className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="inline-flex items-center gap-1.5 rounded-full bg-indigo-50 px-2.5 py-1 text-xs font-medium text-indigo-700 dark:bg-indigo-950/60 dark:text-indigo-300">
              <Sparkles className="h-3.5 w-3.5" />
              <span>Kriya Action Agent · Phase B (6 Tools)</span>
            </div>
            <h2 className="mt-2 text-lg font-semibold text-slate-900 dark:text-slate-100">
              What would you like Kriya to do for you?
            </h2>
            <p className="text-sm text-slate-500 dark:text-slate-400">
              Break down tasks, generate study guides & quizzes, summarize notes, export .ics events, or draft emails & documents.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {detectedLanguage && (
              <span className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-xs font-medium text-indigo-700 dark:border-indigo-800 dark:bg-indigo-950/60 dark:text-indigo-300">
                <Globe className="h-3.5 w-3.5" />
                Detected: {formatLanguageLabel(detectedLanguage)}
              </span>
            )}
            <button
              type="button"
              onClick={() => agentApi.exportDailyScheduleIcs(eventDate).catch((e) => setError(e.message))}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
            >
              <Download className="h-3.5 w-3.5" />
              Export Schedule .ics
            </button>
          </div>
        </div>

        <form onSubmit={handleRun} className="mt-5 space-y-4">
          <div className="grid gap-3 sm:grid-cols-3">
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Action tool
              <select
                value={actionType}
                onChange={(e) => setActionType(e.target.value as ActionType)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              >
                {tools.length > 0 ? (
                  tools.map((tool) => (
                    <option key={tool.actionType} value={tool.actionType}>
                      {tool.name || tool.actionType}
                    </option>
                  ))
                ) : (
                  <>
                    <option value="BREAK_DOWN_TASK">Task Breakdown Agent</option>
                    <option value="CREATE_STUDY_GUIDE">Study Assistance Agent</option>
                    <option value="SUMMARIZE_TEXT">Summarization Agent</option>
                    <option value="CREATE_CALENDAR_EVENT">Calendar Action Agent</option>
                    <option value="DRAFT_EMAIL">Email Draft Agent</option>
                    <option value="DRAFT_DOCUMENT">Document Draft Agent</option>
                  </>
                )}
              </select>
            </label>

            <SearchableLanguageSelect
              label="Input language (Auto or manual)"
              value={inputLanguage}
              onChange={(code) => {
                setInputLanguage(code);
                setStoredLang('kriya_input_lang', code);
              }}
              languages={languages}
              mode="stt"
              includeAuto
            />

            <SearchableLanguageSelect
              label="Response language (output)"
              value={responseLanguage}
              onChange={(code) => {
                setResponseLanguage(code);
                setStoredLang('kriya_response_lang', code);
              }}
              languages={languages}
              mode="llm"
            />
          </div>

          {actionType === 'BREAK_DOWN_TASK' && (
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Task to break down
              <input
                value={taskTitle}
                onChange={(e) => setTaskTitle(e.target.value)}
                placeholder="e.g., Complete my Java project"
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </label>
          )}

          {actionType === 'CREATE_STUDY_GUIDE' && (
            <div className="space-y-3">
              <div className="grid gap-3 sm:grid-cols-3">
                <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Topic
                  <input
                    value={topic}
                    onChange={(e) => setTopic(e.target.value)}
                    placeholder="e.g., DBMS Normalization"
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </label>
                <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Mode
                  <select
                    value={studyMode}
                    onChange={(e) => setStudyMode(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  >
                    <option value="explain_and_practice">Explain + Practice + Quiz</option>
                    <option value="explain">Explain Topic</option>
                    <option value="notes">Revision Notes</option>
                    <option value="questions">Practice Questions</option>
                    <option value="flashcards">Flashcards</option>
                    <option value="checklist">Revision Checklist</option>
                    <option value="quiz">Interactive Quiz</option>
                  </select>
                </label>
                <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Level
                  <select
                    value={studyLevel}
                    onChange={(e) => setStudyLevel(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  >
                    <option value="beginner">Beginner</option>
                    <option value="intermediate">Intermediate</option>
                    <option value="exam_prep">Exam Prep</option>
                  </select>
                </label>
              </div>
              <textarea
                rows={2}
                value={studyMaterial}
                onChange={(e) => setStudyMaterial(e.target.value)}
                placeholder="Optional: paste syllabus or study notes for exact alignment"
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
          )}

          {actionType === 'SUMMARIZE_TEXT' && (
            <div className="space-y-3">
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Summarization mode
                <select
                  value={summaryMode}
                  onChange={(e) => setSummaryMode(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm sm:w-64 dark:border-slate-700 dark:bg-slate-950"
                >
                  <option value="quick_summary">Quick Summary</option>
                  <option value="detailed_summary">Detailed Summary</option>
                  <option value="key_points">Key Points</option>
                  <option value="action_items">Action Items</option>
                  <option value="meeting_summary">Meeting Summary</option>
                  <option value="study_revision">Study Revision</option>
                </select>
              </label>
              <textarea
                rows={4}
                value={sourceText}
                onChange={(e) => setSourceText(e.target.value)}
                placeholder="Paste meeting notes, emails, or study text to summarize (max 8,000 chars)…"
                className="w-full rounded-lg border border-slate-300 bg-white p-3 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
          )}

          {actionType === 'CREATE_CALENDAR_EVENT' && (
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400 sm:col-span-2">
                Event title
                <input
                  value={taskTitle}
                  onChange={(e) => setTaskTitle(e.target.value)}
                  placeholder="e.g., Java Practice Session"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Date
                <input
                  type="date"
                  value={eventDate}
                  onChange={(e) => setEventDate(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Start time
                <input
                  type="time"
                  value={eventStart}
                  onChange={(e) => setEventStart(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Duration (min)
                <input
                  type="number"
                  min={5}
                  max={480}
                  value={eventDuration}
                  onChange={(e) => setEventDuration(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Reminder (min before)
                <input
                  type="number"
                  min={0}
                  max={1440}
                  value={eventReminder}
                  onChange={(e) => setEventReminder(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
            </div>
          )}

          {actionType === 'DRAFT_EMAIL' && (
            <div className="grid gap-3 sm:grid-cols-2">
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Recipient
                <input
                  value={recipient}
                  onChange={(e) => setRecipient(e.target.value)}
                  placeholder="e.g., Professor / Manager"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Purpose
                <input
                  value={purpose}
                  onChange={(e) => setPurpose(e.target.value)}
                  placeholder="e.g., Leave request for tomorrow"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
            </div>
          )}

          {actionType === 'DRAFT_DOCUMENT' && (
            <div className="grid gap-3 sm:grid-cols-2">
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Topic
                <input
                  value={topic}
                  onChange={(e) => setTopic(e.target.value)}
                  placeholder="e.g., DBMS normalization report"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </label>
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Document type
                <select
                  value={documentType}
                  onChange={(e) => setDocumentType(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                >
                  <option value="report_outline">Project Report Outline</option>
                  <option value="meeting_agenda">Meeting Agenda</option>
                  <option value="assignment_structure">Assignment Structure</option>
                  <option value="proposal">Project Proposal</option>
                  <option value="letter">Professional Letter</option>
                </select>
              </label>
            </div>
          )}

          <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
            Instructions / context (native script, Romanized, or mixed)
            <textarea
              rows={2}
              dir={getTextDirection(detectedLanguage || inputLanguage)}
              value={requestText}
              onChange={(e) => setRequestText(e.target.value)}
              placeholder="e.g., Repu DBMS exam undi, normalization easy ga explain chey"
              className="mt-1 w-full rounded-xl border border-slate-300 bg-slate-50/50 p-3 text-sm text-slate-900 outline-none focus:border-indigo-500 focus:bg-white dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            />
          </label>

          <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
            Additional details (optional)
            <input
              value={details}
              onChange={(e) => setDetails(e.target.value)}
              placeholder="Extra context, tone, or description"
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </label>

          {error && <ErrorBanner message={error} />}
          {notice && (
            <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-sm text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/40 dark:text-emerald-200">
              {notice}
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-3">
            <VoiceRecorder
              onTranscribed={(transcript, detected) => {
                setRequestText(transcript);
                setDetectedLanguage(detected);
              }}
              onError={(msg) => setError(msg)}
            />
            <button
              type="submit"
              disabled={running}
              className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              <Sparkles className="h-4 w-4" />
              {running ? 'Running…' : 'Run Action Agent'}
            </button>
          </div>
        </form>
      </section>

      {active && (
        <section className="space-y-4 rounded-2xl border border-indigo-200 bg-white p-6 dark:border-indigo-900/60 dark:bg-slate-900">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
              Result · {active.actionType} ({active.status})
            </h3>
            <div className="flex flex-wrap gap-2">
              {outputMarkdown && (
                <>
                  <button
                    type="button"
                    onClick={copyOutput}
                    className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
                  >
                    {copied ? <Check className="h-3.5 w-3.5 text-emerald-600" /> : <Copy className="h-3.5 w-3.5" />}
                    {copied ? 'Copied' : 'Copy'}
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      agentApi
                        .downloadOutput(active.id, `kriya-${active.actionType.toLowerCase()}.${downloadExt}`)
                        .catch((e) => setError(e.message))
                    }
                    className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
                  >
                    <Download className="h-3.5 w-3.5" />
                    Download .{downloadExt}
                  </button>
                </>
              )}
            </div>
          </div>

          {active.status === 'NEEDS_INPUT' && active.missingFields.length > 0 && (
            <div className="rounded-xl bg-amber-50 p-3 text-xs text-amber-800 dark:bg-amber-950/40 dark:text-amber-200">
              <p className="font-semibold">Additional details required:</p>
              <ul className="mt-1 list-disc pl-4">
                {active.missingFields.map((m) => (
                  <li key={m}>{m}</li>
                ))}
              </ul>
            </div>
          )}

          {/* Task Breakdown interactive view */}
          {breakdownSubtasks.length > 0 && (
            <div className="space-y-2 rounded-xl bg-slate-50 p-4 dark:bg-slate-950">
              {typeof out.recommendedFirstAction === 'string' && out.recommendedFirstAction && (
                <p className="text-xs font-medium text-indigo-700 dark:text-indigo-300">
                  First step: {out.recommendedFirstAction}
                </p>
              )}
              {breakdownSubtasks.map((s, idx) => (
                <div key={idx} className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    checked={selectedSubtasks[idx] !== false}
                    onChange={(e) =>
                      setSelectedSubtasks((prev) => ({ ...prev, [idx]: e.target.checked }))
                    }
                  />
                  <input
                    value={editedSubtasks[idx] ?? s.title}
                    onChange={(e) =>
                      setEditedSubtasks((prev) => ({ ...prev, [idx]: e.target.value }))
                    }
                    className="flex-1 rounded border border-slate-200 bg-white px-2 py-1 text-xs dark:border-slate-700 dark:bg-slate-900"
                  />
                  <span className="text-[11px] text-slate-500">
                    ~{s.estimatedDurationMinutes}m
                  </span>
                </div>
              ))}
              <div className="flex flex-wrap gap-2 pt-2">
                <Link
                  to="/focus"
                  className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                >
                  <Timer className="h-3.5 w-3.5" />
                  Start Focus
                </Link>
              </div>
            </div>
          )}

          {/* Interactive Flashcards */}
          {flashcards.length > 0 && (
            <div className="space-y-2">
              <p className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                Flashcards (click to flip)
              </p>
              <div className="grid gap-2 sm:grid-cols-2">
                {flashcards.map((c, i) => (
                  <button
                    key={i}
                    type="button"
                    onClick={() => setFlippedCards((prev) => ({ ...prev, [i]: !prev[i] }))}
                    className="rounded-xl border border-indigo-200 bg-indigo-50/40 p-3 text-left text-xs transition hover:border-indigo-400 dark:border-indigo-900 dark:bg-indigo-950/30"
                  >
                    <p className="text-[10px] font-semibold uppercase text-indigo-600 dark:text-indigo-400">
                      {flippedCards[i] ? 'Answer' : 'Prompt'}
                    </p>
                    <p className="mt-1 text-slate-800 dark:text-slate-100">
                      {flippedCards[i] ? c.back : c.front}
                    </p>
                  </button>
                ))}
              </div>
            </div>
          )}

          {/* Interactive Quiz with real score */}
          {quiz.length > 0 && (
            <div className="space-y-3 rounded-xl border border-slate-200 p-4 dark:border-slate-800">
              <div className="flex items-center justify-between">
                <p className="text-xs font-semibold text-slate-900 dark:text-slate-100">
                  Interactive Quiz
                </p>
                {quizSubmitted && (
                  <span className="rounded-full bg-indigo-100 px-2.5 py-0.5 text-xs font-semibold text-indigo-800 dark:bg-indigo-950 dark:text-indigo-200">
                    Score: {quizScore} / {quiz.length}
                  </span>
                )}
              </div>
              {quiz.map((q, qi) => (
                <div key={qi} className="space-y-1.5">
                  <p className="text-xs font-medium text-slate-800 dark:text-slate-200">
                    {qi + 1}. {q.question}
                  </p>
                  <div className="grid gap-1.5 sm:grid-cols-2">
                    {q.options.map((opt, oi) => {
                      const chosen = quizAnswers[qi] === oi;
                      const correct = q.correctIndex === oi;
                      let cls = 'border-slate-200 bg-white dark:border-slate-700 dark:bg-slate-900';
                      if (quizSubmitted && correct) cls = 'border-emerald-500 bg-emerald-50 dark:bg-emerald-950/40';
                      else if (quizSubmitted && chosen && !correct) cls = 'border-rose-500 bg-rose-50 dark:bg-rose-950/40';
                      else if (chosen) cls = 'border-indigo-500 bg-indigo-50 dark:bg-indigo-950/40';
                      return (
                        <button
                          key={oi}
                          type="button"
                          onClick={() => setQuizAnswers((prev) => ({ ...prev, [qi]: oi }))}
                          className={`rounded-lg border px-2.5 py-1.5 text-left text-xs ${cls}`}
                        >
                          {opt}
                        </button>
                      );
                    })}
                  </div>
                  {quizSubmitted && q.explanation && (
                    <p className="text-[11px] text-slate-600 dark:text-slate-400">
                      {q.explanation}
                    </p>
                  )}
                </div>
              ))}
              <button
                type="button"
                onClick={() => setQuizSubmitted(true)}
                className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
              >
                Check Score
              </button>
            </div>
          )}

          {/* Summarization Key Points & Action Items */}
          {(keyPoints.length > 0 || summaryActions.length > 0) && (
            <div className="space-y-3 rounded-xl bg-slate-50 p-4 dark:bg-slate-950">
              {keyPoints.length > 0 && (
                <div>
                  <p className="text-xs font-semibold text-slate-700 dark:text-slate-300">Key Points</p>
                  <ul className="mt-1 list-disc pl-4 text-xs text-slate-700 dark:text-slate-300">
                    {keyPoints.map((kp, i) => <li key={i}>{kp}</li>)}
                  </ul>
                </div>
              )}
              {summaryActions.length > 0 && (
                <div className="space-y-1.5">
                  <p className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                    Action Items (review before saving)
                  </p>
                  {summaryActions.map((a, i) => (
                    <label key={i} className="flex items-center gap-2 text-xs">
                      <input
                        type="checkbox"
                        checked={selectedActions[i] !== false}
                        onChange={(e) =>
                          setSelectedActions((prev) => ({ ...prev, [i]: e.target.checked }))
                        }
                      />
                      <span>{a.title}</span>
                      <span className="text-slate-400">(~{a.estimatedDurationMinutes}m)</span>
                    </label>
                  ))}
                  <button
                    type="button"
                    onClick={() => handleSaveSummaryActionItems(summaryActions)}
                    className="mt-1 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                  >
                    Save Selected Action Items as Tasks
                  </button>
                </div>
              )}
            </div>
          )}

          {outputMarkdown && (
            <pre
              dir={getTextDirection(responseLanguage)}
              className="whitespace-pre-wrap rounded-xl bg-slate-50 p-4 font-sans text-sm leading-relaxed text-slate-800 dark:bg-slate-950 dark:text-slate-200"
            >
              {outputMarkdown}
            </pre>
          )}

          {active.status === 'AWAITING_APPROVAL' && (
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => handleApprove(active, true)}
                className="rounded-lg bg-emerald-600 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-700"
              >
                Approve Result
              </button>
              <button
                type="button"
                onClick={() => handleApprove(active, false)}
                className="rounded-lg border border-slate-300 px-4 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
              >
                Reject
              </button>
            </div>
          )}
        </section>
      )}

      {executions.length > 0 && (
        <section className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
            Execution History
          </h3>
          <div className="mt-3 divide-y divide-slate-100 dark:divide-slate-800">
            {executions.map((ex) => (
              <button
                key={ex.id}
                type="button"
                onClick={() => setActive(ex)}
                className="flex w-full items-center justify-between gap-4 py-2.5 text-left text-xs hover:bg-slate-50 dark:hover:bg-slate-800/40"
              >
                <div className="min-w-0">
                  <p className="truncate font-medium text-slate-800 dark:text-slate-200">
                    {ex.actionType} · {ex.requestText || ex.taskTitle || 'Untitled request'}
                  </p>
                  <p className="text-slate-500 dark:text-slate-400">
                    {new Date(ex.createdAt).toLocaleString()}
                  </p>
                </div>
                <span className="shrink-0 rounded-full bg-slate-100 px-2 py-0.5 font-medium text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                  {ex.status}
                </span>
              </button>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
