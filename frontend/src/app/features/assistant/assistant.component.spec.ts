import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AssistantComponent, formatAssistantAnswer } from './assistant.component';

describe('formatAssistantAnswer', () => {
  it('converts markdown bold, inline code, and bullet lists into safe HTML', () => {
    const input = 'Summary for **Test**:\n- Total: **1** (`INR 100.00`)\n- Unsafe: <script>alert(1)</script>';
    const html = formatAssistantAnswer(input);

    expect(html).toContain('<strong>Test</strong>');
    expect(html).toContain('<ul');
    expect(html).toContain('<li>Total: <strong>1</strong> (<code');
    expect(html).toContain('&lt;script&gt;alert(1)&lt;/script&gt;');
    expect(html).not.toContain('<script>');
  });
});

describe('AssistantComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AssistantComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('executes an agentic query and renders tool trace and status breakdown', () => {
    const fixture = TestBed.createComponent(AssistantComponent);
    fixture.detectChanges();

    const component = fixture.componentInstance;
    component.askPrompt('Summarize invoice counts and totals by status');
    fixture.detectChanges();

    expect(component.loading()).toBe(true);
    expect(component.avatarState()).toBe('thinking');

    const req = httpMock.expectOne('/api/v1/assistant/query');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.question).toBe('Summarize invoice counts and totals by status');

    req.flush({
      organizationId: 'org-1',
      question: 'Summarize invoice counts and totals by status',
      answer: 'You have **2** approved invoices.',
      appliedFromDate: '2026-11-07',
      appliedToDate: '2026-12-07',
      data: [{ status: 'APPROVED', currencyCode: 'INR', count: 2, totalAmount: 1500 }],
      toolsUsed: ['analytics.getDashboard'],
    });

    fixture.detectChanges();

    expect(component.loading()).toBe(false);
    expect(component.turns().length).toBe(1);
    expect(component.turns()[0].status).toBe('completed');

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('analytics.getDashboard');
    expect(text).toContain('2026-11-07');
    expect(text).toContain('You have 2 approved invoices.');
    expect(text).toContain('INR');

    // Toggle table view and collapse/expand turn
    component.setTurnViewMode(component.turns()[0].id, 'table');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('table.iq-table')).not.toBeNull();

    component.toggleTurnCollapsed(component.turns()[0].id);
    fixture.detectChanges();
    expect(component.turns()[0].collapsed).toBe(true);
    expect(fixture.nativeElement.querySelector('table.iq-table')).toBeNull();

    // Expand chat full width
    component.chatExpanded.set(true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('app-agent-avatar')).toBeNull();
  });

  it('tracks error state on avatar when backend query fails', () => {
    const fixture = TestBed.createComponent(AssistantComponent);
    fixture.detectChanges();

    const component = fixture.componentInstance;
    component.question = 'Show totals';
    component.ask(true);
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/v1/assistant/query');
    req.flush({ message: 'Tenant context missing' }, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();

    expect(component.loading()).toBe(false);
    expect(component.avatarState()).toBe('error');
    expect(component.turns()[0].viaVoice).toBe(true);
    expect(component.turns()[0].errorMessage).toContain('Tenant context missing');
  });

  it('opens the Agent Guide modal listing supported cases and edge cases', () => {
    const fixture = TestBed.createComponent(AssistantComponent);
    fixture.detectChanges();

    const guideBtn = fixture.nativeElement.querySelector(
      'button[aria-label="Open agent guide and edge cases"]',
    ) as HTMLButtonElement;
    guideBtn.click();
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(fixture.componentInstance.infoModalOpen()).toBe(true);
    expect(text).toContain('IQ AI Agent Guide');
    expect(text).toContain('Edge Cases, Invalid Inputs & Guardrails');
    expect(text).toContain('last 3 months');
  });

  it('sends useLlm flag when AI Mode is toggled on', () => {
    const fixture = TestBed.createComponent(AssistantComponent);
    fixture.detectChanges();

    const component = fixture.componentInstance;
    component.useAiLlm.set(true);
    component.askPrompt('Why did spending increase?');

    const req = httpMock.expectOne('/api/v1/assistant/query');
    expect(req.request.body.useLlm).toBe(true);
    req.flush({
      organizationId: 'org-1',
      question: 'Why did spending increase?',
      answer: 'AI response',
      appliedFromDate: '2026-11-08',
      appliedToDate: '2026-12-08',
      data: [],
      toolsUsed: ['analytics.getDashboard', 'llm.assistant'],
    });
  });
});
