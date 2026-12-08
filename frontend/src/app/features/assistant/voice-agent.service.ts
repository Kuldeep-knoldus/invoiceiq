import { DestroyRef, Injectable, inject, signal } from '@angular/core';

interface SpeechRecognitionAlternativeLike {
  transcript: string;
  confidence: number;
}

interface SpeechRecognitionResultLike {
  isFinal: boolean;
  length: number;
  [index: number]: SpeechRecognitionAlternativeLike;
}

interface SpeechRecognitionEventLike {
  resultIndex: number;
  results: {
    length: number;
    [index: number]: SpeechRecognitionResultLike;
  };
}

interface SpeechRecognitionErrorEventLike {
  error: string;
  message?: string;
}

interface SpeechRecognitionLike {
  continuous: boolean;
  interimResults: boolean;
  lang: string;
  onstart: (() => void) | null;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onerror: ((event: SpeechRecognitionErrorEventLike) => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
  abort(): void;
}

type SpeechRecognitionConstructor = new () => SpeechRecognitionLike;

interface WindowWithSpeech extends Window {
  SpeechRecognition?: SpeechRecognitionConstructor;
  webkitSpeechRecognition?: SpeechRecognitionConstructor;
}

@Injectable({ providedIn: 'root' })
export class VoiceAgentService {
  private readonly destroyRef = inject(DestroyRef);

  private recognition: SpeechRecognitionLike | null = null;
  private onFinalTranscriptCallback: ((transcript: string) => void) | null = null;

  readonly sttSupported = signal(this.detectSttSupport());
  readonly ttsSupported = signal(this.detectTtsSupport());
  readonly listening = signal(false);
  readonly speaking = signal(false);
  readonly ttsEnabled = signal(true);
  readonly interimTranscript = signal('');
  readonly voiceError = signal<string | null>(null);

  constructor() {
    this.destroyRef.onDestroy(() => {
      this.stopListening();
      this.stopSpeaking();
    });
  }

  startListening(onFinalTranscript: (transcript: string) => void, lang = 'en-US'): void {
    this.voiceError.set(null);
    const ctor = this.getSpeechRecognitionCtor();
    if (!ctor) {
      this.voiceError.set(
        'Voice input is not supported in this browser. Try Chrome or Edge, or type your question below.',
      );
      return;
    }

    if (this.listening()) {
      this.stopListening();
      return;
    }

    this.stopSpeaking();
    this.onFinalTranscriptCallback = onFinalTranscript;
    this.interimTranscript.set('');

    const recognition = new ctor();
    recognition.continuous = false;
    recognition.interimResults = true;
    recognition.lang = lang;

    let accumulatedFinal = '';

    recognition.onstart = () => {
      this.listening.set(true);
      this.voiceError.set(null);
    };

    recognition.onresult = (event: SpeechRecognitionEventLike) => {
      let interim = '';
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const result = event.results[i];
        const text = result[0]?.transcript ?? '';
        if (result.isFinal) {
          accumulatedFinal += text;
        } else {
          interim += text;
        }
      }
      this.interimTranscript.set((accumulatedFinal + ' ' + interim).trim());
    };

    recognition.onerror = (event: SpeechRecognitionErrorEventLike) => {
      this.listening.set(false);
      this.voiceError.set(this.mapRecognitionError(event.error));
    };

    recognition.onend = () => {
      this.listening.set(false);
      const finalText = (accumulatedFinal || this.interimTranscript()).trim();
      this.interimTranscript.set('');
      if (finalText && this.onFinalTranscriptCallback) {
        const cb = this.onFinalTranscriptCallback;
        this.onFinalTranscriptCallback = null;
        cb(finalText);
      } else {
        this.onFinalTranscriptCallback = null;
      }
    };

    this.recognition = recognition;
    try {
      recognition.start();
    } catch {
      this.listening.set(false);
      this.voiceError.set('Unable to access microphone. Please check browser permissions.');
    }
  }

  stopListening(): void {
    if (this.recognition) {
      try {
        this.recognition.stop();
      } catch {
        // Ignore errors when recognition is already stopped
      }
      this.recognition = null;
    }
    this.listening.set(false);
  }

  speak(rawText: string): void {
    if (!this.ttsSupported() || !this.ttsEnabled() || !rawText.trim()) {
      return;
    }
    const cleanText = stripMarkdownForSpeech(rawText);
    if (!cleanText) {
      return;
    }

    const synth = window.speechSynthesis;
    synth.cancel();

    const utterance = new SpeechSynthesisUtterance(cleanText);
    utterance.rate = 1.03;
    utterance.pitch = 1.0;
    utterance.onstart = () => this.speaking.set(true);
    utterance.onend = () => this.speaking.set(false);
    utterance.onerror = () => this.speaking.set(false);

    synth.speak(utterance);
  }

  stopSpeaking(): void {
    if (this.ttsSupported()) {
      window.speechSynthesis.cancel();
    }
    this.speaking.set(false);
  }

  toggleTts(): void {
    const next = !this.ttsEnabled();
    this.ttsEnabled.set(next);
    if (!next) {
      this.stopSpeaking();
    }
  }

  private getSpeechRecognitionCtor(): SpeechRecognitionConstructor | null {
    if (typeof window === 'undefined') {
      return null;
    }
    const win = window as WindowWithSpeech;
    return win.SpeechRecognition ?? win.webkitSpeechRecognition ?? null;
  }

  private detectSttSupport(): boolean {
    return this.getSpeechRecognitionCtor() !== null;
  }

  private detectTtsSupport(): boolean {
    return (
      typeof window !== 'undefined' && 'speechSynthesis' in window && typeof SpeechSynthesisUtterance !== 'undefined'
    );
  }

  private mapRecognitionError(errorCode: string): string {
    switch (errorCode) {
      case 'not-allowed':
      case 'service-not-allowed':
        return 'Microphone permission was denied. Please allow microphone access to use voice commands.';
      case 'no-speech':
        return 'No speech was detected. Click the mic and try speaking again.';
      case 'audio-capture':
        return 'No microphone was found on this device.';
      case 'network':
        return 'Speech recognition network error. Please check your connection.';
      default:
        return `Voice capture interrupted (${errorCode}). Please try again.`;
    }
  }
}

export function stripMarkdownForSpeech(raw: string): string {
  return raw
    .replace(/`([^`]+)`/g, '$1')
    .replace(/\*\*(.+?)\*\*/g, '$1')
    .replace(/\*(.+?)\*/g, '$1')
    .replace(/^[-*]\s+/gm, '')
    .replace(/\binvoice\(s\)/gi, 'invoices')
    .replace(/([A-Z]+)_([A-Z_]+)/g, (_, first: string, rest: string) =>
      `${first} ${rest.replace(/_/g, ' ')}`.toLowerCase(),
    )
    .replace(/(\d{4})-(\d{2})-(\d{2})/g, (_, year: string, month: string, day: string) => {
      const date = new Date(Number(year), Number(month) - 1, Number(day));
      return Number.isNaN(date.getTime())
        ? `${year}-${month}-${day}`
        : date.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    })
    .replace(/([\d,]+)\.0{2,4}\b/g, '$1')
    .replace(/([\d,]+\.\d{2})0+\b/g, '$1')
    .replace(/\bINR\s+([\d,]+(?:\.\d+)?)/g, '$1 rupees')
    .replace(/\bUSD\s+([\d,]+(?:\.\d+)?)/g, '$1 dollars')
    .replace(/\bINR\b/g, 'rupees')
    .replace(/\bUSD\b/g, 'dollars')
    .replace(/→|·/g, ', ')
    .replace(/;/g, ',')
    .replace(/\s+/g, ' ')
    .trim();
}
