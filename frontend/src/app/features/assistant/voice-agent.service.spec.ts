import { TestBed } from '@angular/core/testing';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { VoiceAgentService, stripMarkdownForSpeech } from './voice-agent.service';

describe('VoiceAgentService', () => {
  const win = window as unknown as Record<string, unknown>;
  const originalSpeechRecognition = win['SpeechRecognition'];
  const originalWebkitSpeechRecognition = win['webkitSpeechRecognition'];

  afterEach(() => {
    win['SpeechRecognition'] = originalSpeechRecognition;
    win['webkitSpeechRecognition'] = originalWebkitSpeechRecognition;
  });

  it('strips markdown formatting and humanizes statuses, dates, and currencies for speech', () => {
    const cleaned = stripMarkdownForSpeech(
      'Between 2026-12-01 and 2026-12-05: **NEEDS_REVIEW** has 2 invoice(s) totaling `INR 1,820.0000` and `USD 100.5000`.',
    );
    expect(cleaned).not.toContain('invoice(s)');
    expect(cleaned).not.toContain('NEEDS_REVIEW');
    expect(cleaned).toContain('needs review');
    expect(cleaned).toContain('2 invoices');
    expect(cleaned).toContain('1,820 rupees');
    expect(cleaned).toContain('100.50 dollars');
    expect(cleaned).toContain('Dec 1, 2026');
  });

  it('reports an error when SpeechRecognition is unavailable', () => {
    delete win['SpeechRecognition'];
    delete win['webkitSpeechRecognition'];

    TestBed.configureTestingModule({});
    const service = TestBed.inject(VoiceAgentService);

    expect(service.sttSupported()).toBe(false);
    service.startListening(() => undefined);
    expect(service.voiceError()).toContain('not supported');
  });

  it('transcribes interim and final speech results and invokes callback on end', () => {
    let instance: {
      onstart: (() => void) | null;
      onresult: ((e: unknown) => void) | null;
      onend: (() => void) | null;
      start: () => void;
      stop: () => void;
    } | null = null;

    class MockSpeechRecognition {
      continuous = false;
      interimResults = false;
      lang = 'en-US';
      onstart: (() => void) | null = null;
      onresult: ((e: unknown) => void) | null = null;
      onerror: ((e: unknown) => void) | null = null;
      onend: (() => void) | null = null;
      start = vi.fn(() => {
        this.onstart?.();
      });
      stop = vi.fn();
      abort = vi.fn();

      constructor() {
        instance = this;
      }
    }

    win['SpeechRecognition'] = MockSpeechRecognition;

    TestBed.configureTestingModule({});
    const service = TestBed.inject(VoiceAgentService);
    const onFinal = vi.fn();

    expect(service.sttSupported()).toBe(true);
    service.startListening(onFinal);
    expect(service.listening()).toBe(true);

    instance!.onresult?.({
      resultIndex: 0,
      results: {
        length: 1,
        0: {
          isFinal: true,
          length: 1,
          0: { transcript: 'Summarize pending invoices', confidence: 0.98 },
        },
      },
    });
    expect(service.interimTranscript()).toBe('Summarize pending invoices');

    instance!.onend?.();
    expect(service.listening()).toBe(false);
    expect(onFinal).toHaveBeenCalledWith('Summarize pending invoices');
  });
});
