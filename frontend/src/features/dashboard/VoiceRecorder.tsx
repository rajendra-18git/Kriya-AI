import { useEffect, useRef, useState } from 'react';
import { Mic, Square, RotateCcw, Send, X } from 'lucide-react';
import { phase4Api } from '../../services/phase4Api';
import { SearchableLanguageSelect } from '../../components/SearchableLanguageSelect';
import { AUTO_LANG_CODE, getStoredLang, setStoredLang } from '../../utils/languages';

const MAX_SECONDS = 30;

function pickSupportedMimeType(): string {
  if (typeof MediaRecorder === 'undefined') return '';
  const candidates = ['audio/webm;codecs=opus', 'audio/webm', 'audio/ogg;codecs=opus', 'audio/mp4'];
  for (const type of candidates) {
    if (MediaRecorder.isTypeSupported(type)) return type;
  }
  return '';
}

export function VoiceRecorder({
  onTranscribed,
  onError,
}: {
  onTranscribed: (transcript: string, detectedLanguage: string) => void;
  onError: (message: string) => void;
}) {
  const [recording, setRecording] = useState(false);
  const [seconds, setSeconds] = useState(0);
  const [audioBlob, setAudioBlob] = useState<Blob | null>(null);
  const [audioUrl, setAudioUrl] = useState<string | null>(null);
  const [transcribing, setTranscribing] = useState(false);
  const [inputLanguage, setInputLanguage] = useState<string>(() =>
    getStoredLang('kriya_input_lang', AUTO_LANG_CODE)
  );
  const [supported] = useState(
    () => typeof window !== 'undefined' && typeof navigator?.mediaDevices?.getUserMedia === 'function' && typeof MediaRecorder !== 'undefined'
  );

  const recorderRef = useRef<MediaRecorder | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const chunksRef = useRef<Blob[]>([]);
  const timerRef = useRef<number | null>(null);
  const startTimeRef = useRef<number>(0);

  useEffect(() => {
    return () => {
      cleanupStream();
      if (timerRef.current) window.clearInterval(timerRef.current);
      if (audioUrl) URL.revokeObjectURL(audioUrl);
    };
  }, [audioUrl]);

  function cleanupStream() {
    streamRef.current?.getTracks().forEach((track) => track.stop());
    streamRef.current = null;
  }

  function discardRecording() {
    if (audioUrl) URL.revokeObjectURL(audioUrl);
    setAudioBlob(null);
    setAudioUrl(null);
    setSeconds(0);
  }

  async function startRecording() {
    if (!supported) {
      onError('Your browser does not support audio recording. Please enter tasks as text.');
      return;
    }
    discardRecording();
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      const mimeType = pickSupportedMimeType();
      const recorder = mimeType ? new MediaRecorder(stream, { mimeType }) : new MediaRecorder(stream);
      recorderRef.current = recorder;
      chunksRef.current = [];

      recorder.ondataavailable = (ev) => {
        if (ev.data.size > 0) chunksRef.current.push(ev.data);
      };
      recorder.onstop = () => {
        const elapsed = Math.min(MAX_SECONDS, (Date.now() - startTimeRef.current) / 1000);
        setSeconds(elapsed);
        const type = recorder.mimeType || 'audio/webm';
        const blob = new Blob(chunksRef.current, { type });
        if (blob.size > 0) {
          setAudioBlob(blob);
          setAudioUrl(URL.createObjectURL(blob));
        }
        cleanupStream();
      };

      startTimeRef.current = Date.now();
      recorder.start();
      setRecording(true);
      setSeconds(0);

      timerRef.current = window.setInterval(() => {
        const elapsed = (Date.now() - startTimeRef.current) / 1000;
        setSeconds(Math.min(MAX_SECONDS, elapsed));
        if (elapsed >= MAX_SECONDS) {
          stopRecording();
        }
      }, 200);
    } catch (err) {
      cleanupStream();
      const name = (err as DOMException)?.name;
      if (name === 'NotAllowedError' || name === 'PermissionDeniedError') {
        onError('Microphone permission denied. Allow microphone access or type tasks manually.');
      } else {
        onError('Could not access microphone. Please type tasks manually.');
      }
    }
  }

  function stopRecording() {
    if (timerRef.current) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
    if (recorderRef.current && recorderRef.current.state !== 'inactive') {
      recorderRef.current.stop();
    }
    setRecording(false);
  }

  function cancelRecording() {
    if (timerRef.current) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
    if (recorderRef.current && recorderRef.current.state !== 'inactive') {
      recorderRef.current.onstop = () => cleanupStream();
      recorderRef.current.stop();
    } else {
      cleanupStream();
    }
    chunksRef.current = [];
    setRecording(false);
    discardRecording();
  }

  async function handleTranscribe() {
    if (!audioBlob || transcribing) return;
    setTranscribing(true);
    try {
      const ext = audioBlob.type.includes('ogg') ? 'ogg' : audioBlob.type.includes('mp4') ? 'mp4' : 'webm';
      const res = await phase4Api.transcribeAudio(audioBlob, seconds || 5, `voice-note.${ext}`, inputLanguage);
      onTranscribed(res.transcript, res.detectedLanguage);
      discardRecording();
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Transcription failed. You can type tasks manually.');
    } finally {
      setTranscribing(false);
    }
  }

  if (recording) {
    return (
      <div className="flex flex-wrap items-center gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 dark:border-rose-900 dark:bg-rose-950/40">
        <span className="inline-flex h-2.5 w-2.5 animate-pulse rounded-full bg-rose-600" />
        <span className="text-xs font-semibold tabular-nums text-rose-700 dark:text-rose-300">
          Recording {seconds.toFixed(0)}s / {MAX_SECONDS}s
        </span>
        <button
          type="button"
          onClick={stopRecording}
          className="inline-flex items-center gap-1 rounded-lg bg-rose-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-rose-700"
        >
          <Square className="h-3 w-3" />
          Stop
        </button>
        <button
          type="button"
          onClick={cancelRecording}
          className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-white px-2 py-1 text-xs text-rose-700 hover:bg-rose-100 dark:border-rose-800 dark:bg-rose-950 dark:text-rose-200"
        >
          <X className="h-3 w-3" />
          Cancel
        </button>
      </div>
    );
  }

  if (audioUrl && audioBlob) {
    return (
      <div className="flex flex-wrap items-center gap-2 rounded-xl border border-indigo-200 bg-indigo-50/50 px-3 py-2 dark:border-indigo-900 dark:bg-indigo-950/30">
        <audio src={audioUrl} controls className="h-8 max-w-[200px]" aria-label="Recorded audio preview" />
        <button
          type="button"
          onClick={handleTranscribe}
          disabled={transcribing}
          className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          <Send className="h-3 w-3" />
          {transcribing ? 'Transcribing…' : 'Transcribe'}
        </button>
        <button
          type="button"
          onClick={discardRecording}
          disabled={transcribing}
          className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2 py-1.5 text-xs text-slate-600 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
        >
          <RotateCcw className="h-3 w-3" />
          Discard
        </button>
      </div>
    );
  }

  return (
    <div className="flex flex-wrap items-center gap-2">
      <div className="w-44">
        <SearchableLanguageSelect
          value={inputLanguage}
          onChange={(code) => {
            setInputLanguage(code);
            setStoredLang('kriya_input_lang', code);
          }}
          mode="stt"
          includeAuto
          compact
        />
      </div>
      <button
        type="button"
        onClick={startRecording}
        disabled={!supported}
        aria-label="Record voice note"
        className="inline-flex items-center gap-2 rounded-lg border border-indigo-200 bg-indigo-50 px-3.5 py-2 text-sm font-medium text-indigo-700 transition hover:bg-indigo-100 disabled:cursor-not-allowed disabled:opacity-50 dark:border-indigo-800 dark:bg-indigo-950/50 dark:text-indigo-300 dark:hover:bg-indigo-900/60"
      >
        <Mic className="h-4 w-4" />
        <span>Record voice ({MAX_SECONDS}s max)</span>
      </button>
    </div>
  );
}
