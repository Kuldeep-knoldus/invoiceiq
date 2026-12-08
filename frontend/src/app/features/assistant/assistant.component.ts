import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { AssistantResponse } from '../../core/api/api.models';
import { MoneyDisplayComponent } from '../../shared/components/money-display/money-display.component';
import { ModalComponent } from '../../shared/components/modal/modal.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';
import { AgentAvatarComponent, AgentAvatarState } from './agent-avatar.component';
import { AgentChartComponent } from './agent-chart.component';
import { VoiceAgentService } from './voice-agent.service';

export interface AgentTurn {
  id: number;
  question: string;
  viaVoice: boolean;
  status: 'running' | 'completed' | 'error';
  collapsed: boolean;
  viewMode: 'chart' | 'table';
  response: AssistantResponse | null;
  formattedHtml: string;
  errorMessage: string | null;
}

const SUGGESTED_PROMPTS = [
  'Summarize invoice counts and totals by status',
  'How many invoices are pending approval right now?',
  'Are there any failed or needs-review invoices?',
  'Show approved vs rejected invoices for last 7 days',
];

@Component({
  selector: 'app-assistant',
  standalone: true,
  imports: [
    FormsModule,
    StatusBadgeComponent,
    MoneyDisplayComponent,
    ModalComponent,
    AgentAvatarComponent,
    AgentChartComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-5 max-w-[1400px] mx-auto">
      <!-- Elevated Agent Studio Header -->
      <header
        class="iq-card flex flex-wrap items-center justify-between gap-4 bg-gradient-to-r from-surface-lowest via-surface-lowest to-emerald-500/[0.04] border-outline-variant/80">
        <div class="flex items-center gap-3.5">
          <div
            class="w-11 h-11 rounded-xl bg-gradient-to-br from-emerald-500 to-teal-600 text-white flex items-center justify-center shadow-sm shrink-0">
            <span class="material-symbols-outlined text-[24px]" aria-hidden="true">smart_toy</span>
          </div>
          <div>
            <div class="flex items-center gap-2.5 flex-wrap">
              <h1 class="m-0 font-display text-[22px] sm:text-[25px] font-semibold tracking-tight">
                InvoiceIQ AI Agent
              </h1>
              <span
                class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-500/12 text-emerald-700 dark:text-emerald-300 border border-emerald-500/25">
                <span class="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse"></span>
                Voice + Agentic Flow
              </span>
            </div>
            <p class="m-0 mt-0.5 text-xs text-on-surface-variant">
              Ask naturally by voice or text - including date ranges like &ldquo;last 7 days&rdquo; or &ldquo;from Dec 1
              to Dec 5&rdquo;.
            </p>
          </div>
        </div>

        <!-- Studio Toolbar Controls -->
        <div class="flex items-center gap-2 flex-wrap">
          @if (voice.ttsSupported()) {
            <button
              type="button"
              class="iq-btn iq-btn-secondary text-xs py-1.5 px-3 rounded-full"
              [attr.aria-pressed]="voice.ttsEnabled()"
              (click)="voice.toggleTts()">
              <span class="material-symbols-outlined text-[16px]" aria-hidden="true">
                {{ voice.ttsEnabled() ? 'volume_up' : 'volume_off' }}
              </span>
              {{ voice.ttsEnabled() ? 'Voice Reply: On' : 'Voice Reply: Off' }}
            </button>
          }
          <label
            class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full border border-outline-variant bg-surface-low/60 text-xs text-on-surface cursor-pointer select-none">
            <input
              type="checkbox"
              class="accent-emerald-600 cursor-pointer"
              [ngModel]="autoSendVoice()"
              (ngModelChange)="autoSendVoice.set($event)" />
            Auto-send voice
          </label>
          <button
            type="button"
            class="iq-btn text-xs py-1.5 px-3 rounded-full"
            [class.iq-btn-secondary]="!useAiLlm()"
            [class.bg-sky-500/15]="useAiLlm()"
            [class.text-sky-700]="useAiLlm()"
            [class.dark:text-sky-300]="useAiLlm()"
            [class.border-sky-500/40]="useAiLlm()"
            [attr.aria-pressed]="useAiLlm()"
            title="Toggle between 0-token local Fast Mode and Gemini AI phrasing"
            (click)="useAiLlm.set(!useAiLlm())">
            <span class="material-symbols-outlined text-[16px]" aria-hidden="true">
              {{ useAiLlm() ? 'auto_awesome' : 'bolt' }}
            </span>
            {{ useAiLlm() ? 'AI Mode: Gemini' : 'Fast Mode: 0 AI Calls' }}
          </button>
          <button
            type="button"
            class="iq-btn iq-btn-secondary text-xs py-1.5 px-3 rounded-full"
            [attr.aria-pressed]="chatExpanded()"
            (click)="chatExpanded.set(!chatExpanded())">
            <span class="material-symbols-outlined text-[16px]" aria-hidden="true">
              {{ chatExpanded() ? 'close_fullscreen' : 'open_in_full' }}
            </span>
            {{ chatExpanded() ? 'Split View' : 'Expand Chat' }}
          </button>
          @if (turns().length > 0) {
            <button
              type="button"
              class="iq-btn iq-btn-secondary text-xs py-1.5 px-3 rounded-full"
              (click)="clearConversation()">
              <span class="material-symbols-outlined text-[16px]" aria-hidden="true">refresh</span>
              New Session
            </button>
          }
          <button
            type="button"
            class="iq-btn iq-btn-secondary text-xs py-1.5 px-3 rounded-full"
            aria-label="Open agent guide and edge cases"
            (click)="infoModalOpen.set(true)">
            <span class="material-symbols-outlined text-[16px]" aria-hidden="true">info</span>
            Agent Guide
          </button>
        </div>
      </header>

      <!-- Main Agent Stage + Conversation Grid -->
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        <!-- Left Stage: Dark Glassmorphic AI Robot Stage -->
        @if (!chatExpanded()) {
          <aside class="lg:col-span-4 flex flex-col gap-4 lg:sticky lg:top-4">
            <section
              class="relative overflow-hidden rounded-2xl p-5 flex flex-col items-center text-center gap-4 bg-gradient-to-b from-[#0b1320] via-[#0f172a] to-[#06281e] text-slate-100 border border-slate-800/90 shadow-lg">
              <!-- Subtle radial glow behind robot -->
              <div
                class="pointer-events-none absolute -top-10 left-1/2 -translate-x-1/2 w-56 h-56 rounded-full bg-emerald-500/15 blur-2xl"></div>

              <div class="relative z-10 w-full flex items-center justify-between text-[11px] font-mono text-slate-400">
                <span class="flex items-center gap-1.5">
                  <span class="w-2 h-2 rounded-full bg-emerald-400"></span>
                  IQ-AGENT v1
                </span>
                <span class="px-2 py-0.5 rounded-full bg-white/5 border border-white/10 text-emerald-300">
                  {{ avatarState().toUpperCase() }}
                </span>
              </div>

              <div class="relative z-10">
                <app-agent-avatar [state]="avatarState()" (avatarClick)="onAvatarClick()" />
              </div>

              @if (voice.listening()) {
                <div
                  class="relative z-10 w-full rounded-xl px-3.5 py-2.5 bg-emerald-500/15 border border-emerald-400/35 text-left flex flex-col gap-1 backdrop-blur-xs">
                  <div class="flex items-center justify-between text-[11px] font-semibold text-emerald-300">
                    <span class="flex items-center gap-1.5">
                      <span class="w-2 h-2 rounded-full bg-emerald-400 animate-ping"></span>
                      Live Voice Transcription
                    </span>
                    <button
                      type="button"
                      class="text-[11px] underline bg-transparent border-0 text-emerald-200 cursor-pointer p-0"
                      (click)="voice.stopListening()">
                      Stop
                    </button>
                  </div>
                  <p class="m-0 text-xs text-white italic min-h-[18px]">
                    {{ voice.interimTranscript() || 'Listening for your question...' }}
                  </p>
                </div>
              }

              @if (voice.voiceError()) {
                <div
                  class="relative z-10 w-full rounded-xl px-3 py-2 bg-red-500/15 border border-red-400/30 text-red-200 text-left text-xs">
                  {{ voice.voiceError() }}
                </div>
              }

              <div class="relative z-10 w-full flex gap-2">
                <button
                  type="button"
                  class="iq-btn flex-1 py-2.5 rounded-xl font-semibold shadow-sm"
                  [class.bg-emerald-500]="!voice.listening()"
                  [class.hover:bg-emerald-400]="!voice.listening()"
                  [class.text-slate-950]="!voice.listening()"
                  [class.bg-red-500]="voice.listening()"
                  [class.text-white]="voice.listening()"
                  [disabled]="loading()"
                  (click)="toggleVoiceInput()">
                  <span class="material-symbols-outlined text-[18px]" aria-hidden="true">
                    {{ voice.listening() ? 'mic_off' : 'mic' }}
                  </span>
                  {{ voice.listening() ? 'Stop Listening' : 'Ask by Voice' }}
                </button>

                @if (voice.speaking()) {
                  <button
                    type="button"
                    class="iq-btn rounded-xl bg-white/10 hover:bg-white/15 text-white border border-white/15"
                    title="Stop speaking"
                    (click)="voice.stopSpeaking()">
                    <span class="material-symbols-outlined text-[18px]" aria-hidden="true">stop_circle</span>
                  </button>
                }
              </div>

              <div class="relative z-10 w-full pt-3 border-t border-white/10 text-left flex flex-col gap-2">
                <span class="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                  Verified Agent Guardrails
                </span>
                <div class="flex flex-wrap gap-1.5 text-[11px]">
                  <span class="px-2 py-0.5 rounded-md bg-white/6 border border-white/10 text-slate-300">
                    Tenant-Scoped
                  </span>
                  <span class="px-2 py-0.5 rounded-md bg-white/6 border border-white/10 text-slate-300">
                    Allowlisted Tools
                  </span>
                  <span class="px-2 py-0.5 rounded-md bg-white/6 border border-white/10 text-slate-300">
                    Voice Date Parsing
                  </span>
                </div>
              </div>
            </section>
          </aside>
        }

        <!-- Conversation Thread & Input -->
        <div
          class="flex flex-col gap-4"
          [class.lg:col-span-12]="chatExpanded()"
          [class.lg:col-span-8]="!chatExpanded()">
          <!-- Compact Voice Bar when Chat is Expanded -->
          @if (chatExpanded() && (voice.listening() || voice.speaking() || voice.voiceError())) {
            <section class="iq-card flex items-center justify-between gap-3 py-2.5">
              <div class="flex items-center gap-2 text-xs">
                @if (voice.listening()) {
                  <span class="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-ping"></span>
                  <span class="font-medium text-emerald-700 dark:text-emerald-300">
                    {{ voice.interimTranscript() || 'Listening for your question...' }}
                  </span>
                } @else if (voice.speaking()) {
                  <span class="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse"></span>
                  <span class="text-on-surface-variant">Agent is speaking...</span>
                } @else if (voice.voiceError()) {
                  <span class="text-error">{{ voice.voiceError() }}</span>
                }
              </div>
              <div class="flex gap-2">
                @if (voice.listening()) {
                  <button
                    type="button"
                    class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs"
                    (click)="voice.stopListening()">
                    Stop Mic
                  </button>
                }
                @if (voice.speaking()) {
                  <button
                    type="button"
                    class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs"
                    (click)="voice.stopSpeaking()">
                    Stop Voice
                  </button>
                }
              </div>
            </section>
          }

          <!-- Suggested Prompts (compact chip bar when chatting, rich grid when empty) -->
          @if (turns().length > 0) {
            <section class="flex items-center gap-2 flex-wrap">
              <span class="text-[11px] font-semibold uppercase tracking-wider text-on-surface-variant mr-1">
                Quick Ask:
              </span>
              @for (prompt of suggestedPrompts; track prompt) {
                <button
                  type="button"
                  class="px-3 py-1 rounded-full text-xs font-medium bg-surface-lowest hover:bg-surface-low text-on-surface border border-outline-variant transition-colors cursor-pointer text-left shadow-2xs"
                  [disabled]="loading()"
                  (click)="askPrompt(prompt)">
                  {{ prompt }}
                </button>
              }
            </section>
          }

          <!-- Conversation Stream -->
          @if (turns().length === 0) {
            <section
              class="iq-card flex flex-col items-center justify-center text-center py-10 px-6 gap-5 bg-gradient-to-b from-surface-lowest to-surface-low/40">
              <div
                class="w-12 h-12 rounded-2xl bg-emerald-500/12 text-emerald-600 dark:text-emerald-400 border border-emerald-500/25 flex items-center justify-center">
                <span class="material-symbols-outlined text-[26px]" aria-hidden="true">graphic_eq</span>
              </div>
              <div class="flex flex-col gap-1.5 max-w-md">
                <h2 class="m-0 font-display text-lg font-semibold">Start a Voice or Text Investigation</h2>
                <p class="m-0 text-xs text-on-surface-variant leading-5">
                  Click the robot or <strong>Ask by Voice</strong> to speak naturally, or pick a prompt below. The agent
                  filters to exactly what you ask and visualizes the breakdown.
                </p>
              </div>
              <div class="w-full grid grid-cols-1 sm:grid-cols-2 gap-2.5 max-w-2xl text-left">
                @for (prompt of suggestedPrompts; track prompt) {
                  <button
                    type="button"
                    class="group flex items-start gap-2.5 p-3 rounded-xl border border-outline-variant bg-surface-lowest hover:border-secondary/60 hover:bg-emerald-500/[0.04] transition-all cursor-pointer text-left"
                    [disabled]="loading()"
                    (click)="askPrompt(prompt)">
                    <span
                      class="material-symbols-outlined text-[18px] text-secondary mt-0.5 shrink-0"
                      aria-hidden="true">
                      bolt
                    </span>
                    <span class="text-xs font-medium text-on-surface group-hover:text-secondary transition-colors">
                      {{ prompt }}
                    </span>
                  </button>
                }
              </div>
            </section>
          } @else {
            <div class="flex flex-col gap-4">
              @for (turn of turns(); track turn.id) {
                <article class="flex flex-col gap-2.5">
                  <!-- User Prompt Bubble -->
                  <div class="flex justify-end">
                    <div
                      class="max-w-[85%] rounded-2xl rounded-tr-sm px-4 py-2.5 bg-primary text-on-primary text-sm shadow-xs flex items-center gap-2">
                      @if (turn.viaVoice) {
                        <span
                          class="material-symbols-outlined text-[16px] text-emerald-300 shrink-0"
                          title="Asked via voice"
                          aria-hidden="true">
                          mic
                        </span>
                      }
                      <span>{{ turn.question }}</span>
                    </div>
                  </div>

                  <!-- Agent Response Bubble -->
                  <div class="iq-card flex flex-col gap-3 border-l-4 border-l-secondary">
                    @if (turn.status === 'running') {
                      <div class="flex flex-col gap-2">
                        <div class="flex items-center gap-2 text-xs font-semibold text-sky-600 dark:text-sky-400">
                          <span class="w-2 h-2 rounded-full bg-sky-500 animate-ping"></span>
                          Agentic Workflow Running...
                        </div>
                        <div class="grid grid-cols-1 sm:grid-cols-3 gap-2 text-[11px] font-mono">
                          <div
                            class="px-2.5 py-1.5 rounded-lg bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 border border-emerald-500/20">
                            1. Scope &amp; Date Intent ✓
                          </div>
                          <div
                            class="px-2.5 py-1.5 rounded-lg bg-sky-500/10 text-sky-700 dark:text-sky-300 border border-sky-500/30 animate-pulse">
                            2. Querying Tenant Tools...
                          </div>
                          <div
                            class="px-2.5 py-1.5 rounded-lg bg-surface-low text-on-surface-variant border border-outline-variant">
                            3. Grounded Synthesis
                          </div>
                        </div>
                      </div>
                    } @else if (turn.status === 'error') {
                      <div class="iq-alert-error text-xs">{{ turn.errorMessage }}</div>
                    } @else if (turn.response; as res) {
                      <!-- Header Row: Tool Trace + Collapse/Expand + Chart/Table Toggle + Speak -->
                      <div
                        class="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-outline-variant/60">
                        <div class="flex flex-wrap items-center gap-1.5 font-mono text-[11px] text-on-surface-variant">
                          <span
                            class="px-2 py-0.5 rounded bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 font-semibold">
                            Tools: {{ res.toolsUsed.join(', ') }}
                          </span>
                          <span class="px-2 py-0.5 rounded bg-surface-low">
                            Range: {{ res.appliedFromDate }} → {{ res.appliedToDate }}
                          </span>
                        </div>
                        <div class="flex items-center gap-1.5">
                          @if (res.data.length > 0 && !turn.collapsed) {
                            <div
                              class="inline-flex rounded-lg border border-outline-variant bg-surface-low p-0.5 text-[11px]">
                              <button
                                type="button"
                                class="px-2 py-0.5 rounded-md border-0 cursor-pointer transition-colors"
                                [class.bg-surface-lowest]="turn.viewMode === 'chart'"
                                [class.font-semibold]="turn.viewMode === 'chart'"
                                [class.text-on-surface]="turn.viewMode === 'chart'"
                                [class.bg-transparent]="turn.viewMode !== 'chart'"
                                [class.text-on-surface-variant]="turn.viewMode !== 'chart'"
                                (click)="setTurnViewMode(turn.id, 'chart')">
                                Chart
                              </button>
                              <button
                                type="button"
                                class="px-2 py-0.5 rounded-md border-0 cursor-pointer transition-colors"
                                [class.bg-surface-lowest]="turn.viewMode === 'table'"
                                [class.font-semibold]="turn.viewMode === 'table'"
                                [class.text-on-surface]="turn.viewMode === 'table'"
                                [class.bg-transparent]="turn.viewMode !== 'table'"
                                [class.text-on-surface-variant]="turn.viewMode !== 'table'"
                                (click)="setTurnViewMode(turn.id, 'table')">
                                Table
                              </button>
                            </div>
                          }
                          @if (voice.ttsSupported()) {
                            <button
                              type="button"
                              class="iq-btn iq-btn-secondary py-1 px-2 text-[11px]"
                              title="Read response aloud"
                              (click)="voice.speak(res.answer)">
                              <span class="material-symbols-outlined text-[14px]" aria-hidden="true">volume_up</span>
                              Speak
                            </button>
                          }
                          <button
                            type="button"
                            class="iq-btn iq-btn-secondary py-1 px-2 text-[11px]"
                            [attr.aria-expanded]="!turn.collapsed"
                            (click)="toggleTurnCollapsed(turn.id)">
                            <span class="material-symbols-outlined text-[15px]" aria-hidden="true">
                              {{ turn.collapsed ? 'expand_more' : 'expand_less' }}
                            </span>
                            {{ turn.collapsed ? 'Expand' : 'Collapse' }}
                          </button>
                        </div>
                      </div>

                      @if (!turn.collapsed) {
                        <!-- Grounded Answer -->
                        <div
                          class="text-sm leading-6 text-on-surface flex flex-col gap-2"
                          [innerHTML]="turn.formattedHtml"></div>

                        <!-- Chart or Table Visualization -->
                        @if (res.data.length > 0) {
                          @if (turn.viewMode === 'chart') {
                            <app-agent-chart [data]="res.data" />
                          } @else {
                            <div class="iq-table-wrap">
                              <table class="iq-table">
                                <thead>
                                  <tr>
                                    <th>Status</th>
                                    <th>Currency</th>
                                    <th>Count</th>
                                    <th>Total Amount</th>
                                  </tr>
                                </thead>
                                <tbody>
                                  @for (row of res.data; track row.status + row.currencyCode) {
                                    <tr>
                                      <td><app-status-badge [status]="row.status" /></td>
                                      <td class="font-mono">{{ row.currencyCode }}</td>
                                      <td class="font-mono tabular-nums">{{ row.count }}</td>
                                      <td>
                                        <app-money-display
                                          [amount]="row.totalAmount"
                                          [currencyCode]="row.currencyCode" />
                                      </td>
                                    </tr>
                                  }
                                </tbody>
                              </table>
                            </div>
                          }
                        }
                      }
                    }
                  </div>
                </article>
              }
            </div>
          }

          <!-- Composer Bar -->
          <section class="iq-card flex flex-col gap-3">
            <div class="flex flex-col sm:flex-row gap-2.5 items-stretch sm:items-end">
              <div class="flex-1">
                <label class="iq-label" for="qa-question">Ask your Accounts Payable agent</label>
                <input
                  id="qa-question"
                  type="text"
                  class="iq-input"
                  [(ngModel)]="question"
                  placeholder="Ask by voice or text (e.g., &ldquo;Pending approvals this week&rdquo; or &ldquo;From Dec 1 to Dec 5&rdquo;)"
                  (keyup.enter)="ask(false)" />
              </div>
              <div class="flex gap-2">
                <button
                  type="button"
                  class="iq-btn iq-btn-secondary"
                  [class.border-secondary]="showDateFilter() || fromDate || toDate"
                  title="Optional date filter"
                  (click)="showDateFilter.set(!showDateFilter())">
                  <span class="material-symbols-outlined text-[18px]" aria-hidden="true">date_range</span>
                </button>
                <button
                  type="button"
                  class="iq-btn iq-btn-secondary"
                  [class.border-emerald-500]="voice.listening()"
                  [class.text-emerald-600]="voice.listening()"
                  [disabled]="loading()"
                  [attr.aria-label]="voice.listening() ? 'Stop voice input' : 'Start voice input'"
                  (click)="toggleVoiceInput()">
                  <span class="material-symbols-outlined text-[18px]" aria-hidden="true">
                    {{ voice.listening() ? 'mic_off' : 'mic' }}
                  </span>
                </button>
                <button
                  type="button"
                  class="iq-btn iq-btn-primary"
                  [disabled]="!question.trim() || loading()"
                  (click)="ask(false)">
                  <span class="material-symbols-outlined text-[18px]" aria-hidden="true">send</span>
                  {{ loading() ? 'Thinking...' : 'Ask' }}
                </button>
              </div>
            </div>

            <!-- Optional Date Range Filters (hidden unless toggled) -->
            @if (showDateFilter()) {
              <div class="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-2 border-t border-outline-variant/60 items-end">
                <div>
                  <label class="iq-label" for="qa-from">From Date (optional)</label>
                  <input id="qa-from" type="date" class="iq-input" [(ngModel)]="fromDate" />
                </div>
                <div>
                  <label class="iq-label" for="qa-to">To Date (optional)</label>
                  <input id="qa-to" type="date" class="iq-input" [(ngModel)]="toDate" />
                </div>
                <div>
                  <button
                    type="button"
                    class="iq-btn iq-btn-secondary w-full text-xs"
                    (click)="fromDate = ''; toDate = ''">
                    Clear Dates (Use Voice/Default)
                  </button>
                </div>
              </div>
            }
          </section>
        </div>
      </div>

      <!-- Agent Guide, Supported Queries & Edge Cases Modal -->
      @if (infoModalOpen()) {
        <app-modal
          title="IQ AI Agent Guide"
          subtitle="Supported queries, date shortcuts, AI mode toggle, and edge-case handling."
          maxWidthClass="max-w-3xl"
          (closed)="infoModalOpen.set(false)">
          <div class="flex flex-col gap-4 text-xs">
            <!-- Mode Comparison Banner -->
            <div
              class="rounded-xl border border-outline-variant bg-surface-low/60 p-3 flex flex-wrap items-center justify-between gap-2">
              <div class="flex items-center gap-2 text-on-surface">
                <span class="material-symbols-outlined text-[18px] text-secondary" aria-hidden="true">tune</span>
                <span>
                  <strong>Fast Mode (0 AI Calls)</strong> answers deterministically from tenant DB. Toggle
                  <strong>AI Mode: Gemini</strong> in the header to use LLM phrasing when configured.
                </span>
              </div>
            </div>

            <div class="grid grid-cols-1 md:grid-cols-2 gap-3.5">
              <!-- Supported Analytics -->
              <section class="rounded-xl border border-outline-variant bg-surface p-4 flex flex-col gap-2.5">
                <div class="flex items-center gap-2">
                  <span class="w-2 h-2 rounded-full bg-emerald-500"></span>
                  <h3 class="m-0 font-display text-xs font-semibold text-on-surface">Supported AP Analytics</h3>
                </div>
                <ul class="m-0 pl-4 flex flex-col gap-2 text-on-surface-variant leading-5">
                  <li>
                    <strong class="text-on-surface">Status filtering:</strong> Shows only the status asked
                    (<code>approved</code>, <code>pending</code>, <code>needs review</code>, <code>failed</code> /
                    <code>invalid</code>, <code>rejected</code>, <code>cancelled</code>).
                  </li>
                  <li>
                    <strong class="text-on-surface">Grouped by currency:</strong> Separates <code>INR</code> and
                    <code>USD</code> into clean sections with per-currency totals.
                  </li>
                  <li>
                    <strong class="text-on-surface">Impact &amp; ratio:</strong> Calculates exact <code>%</code> of
                    cancelled/invalid invoices vs. approved spend.
                  </li>
                  <li>
                    <strong class="text-on-surface">Spend run-rate:</strong> Computes monthly AP spend average and
                    clarifies payables vs. sales revenue.
                  </li>
                </ul>
              </section>

              <!-- Voice & Date Parsing -->
              <section class="rounded-xl border border-outline-variant bg-surface p-4 flex flex-col gap-2.5">
                <div class="flex items-center gap-2">
                  <span class="w-2 h-2 rounded-full bg-sky-500"></span>
                  <h3 class="m-0 font-display text-xs font-semibold text-on-surface">Voice &amp; Text Date Parsing</h3>
                </div>
                <ul class="m-0 pl-4 flex flex-col gap-2 text-on-surface-variant leading-5">
                  <li>
                    <strong class="text-on-surface">Shortcuts:</strong> <code>today</code>, <code>yesterday</code>,
                    <code>this week</code>, <code>last week</code>, <code>this month</code>, <code>last month</code>.
                  </li>
                  <li>
                    <strong class="text-on-surface">Rolling windows:</strong> <code>last 7 days</code>,
                    <code>last 2 weeks</code>, <code>last 3 months</code>, <code>last 1 year</code>.
                  </li>
                  <li>
                    <strong class="text-on-surface">Explicit dates:</strong> <code>from Dec 1 to Dec 5</code>,
                    <code>1st Dec to 5th Dec</code>, or <code>2026-12-01 to 2026-12-05</code>.
                  </li>
                  <li>
                    <strong class="text-on-surface">Default fallback:</strong> Automatically uses the
                    <strong>last 30 days</strong> if no date is spoken or selected.
                  </li>
                </ul>
              </section>
            </div>

            <!-- Edge Cases & Guardrails -->
            <section class="rounded-xl border border-outline-variant bg-surface p-4 flex flex-col gap-2.5">
              <div class="flex items-center gap-2">
                <span class="w-2 h-2 rounded-full bg-amber-500"></span>
                <h3 class="m-0 font-display text-xs font-semibold text-on-surface">
                  Edge Cases, Invalid Inputs &amp; Guardrails
                </h3>
              </div>
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5 gap-y-2 text-on-surface-variant leading-5">
                <div>
                  <strong class="text-on-surface">Small talk:</strong> <em>&ldquo;Hello&rdquo;</em>,
                  <em>&ldquo;How are you?&rdquo;</em>, <em>&ldquo;Thanks&rdquo;</em> &rarr; natural reply, no table.
                </div>
                <div>
                  <strong class="text-on-surface">Uncertain / noise:</strong> <em>&ldquo;I don&apos;t know&rdquo;</em>,
                  <em>&ldquo;um&rdquo;</em>, &lt; 3 chars &rarr; guided suggestions.
                </div>
                <div>
                  <strong class="text-on-surface">Zero matches:</strong> Empty periods or unmatched statuses clearly
                  state no invoices were found (no empty tables).
                </div>
                <div>
                  <strong class="text-on-surface">Off-topic / mic blocked:</strong> Polite AP guardrail in Fast Mode;
                  inline alert if browser mic is unavailable.
                </div>
              </div>
            </section>

            <!-- Clickable Test Cases -->
            <div class="flex flex-col gap-2 pt-1">
              <span class="text-[11px] font-semibold uppercase tracking-wider text-on-surface-variant">
                Try an Example or Edge Case
              </span>
              <div class="flex flex-wrap gap-1.5">
                @for (sample of guideExamples; track sample) {
                  <button
                    type="button"
                    class="px-2.5 py-1 rounded-full text-[11px] font-medium bg-surface-low hover:bg-surface-container text-on-surface border border-outline-variant cursor-pointer transition-colors"
                    (click)="infoModalOpen.set(false); askPrompt(sample)">
                    {{ sample }}
                  </button>
                }
              </div>
            </div>
          </div>
        </app-modal>
      }
    </div>
  `,
})
export class AssistantComponent {
  private readonly http = inject(HttpClient);
  readonly voice = inject(VoiceAgentService);

  readonly suggestedPrompts = SUGGESTED_PROMPTS;
  readonly guideExamples = [
    'Last 3 months investment summary',
    'Cancelled or invalid invoice impact last 1 year',
    'How are you?',
    "I don't know",
  ];

  question = '';
  fromDate = '';
  toDate = '';

  readonly autoSendVoice = signal(true);
  readonly useAiLlm = signal(false);
  readonly chatExpanded = signal(false);
  readonly showDateFilter = signal(false);
  readonly infoModalOpen = signal(false);
  readonly loading = signal(false);
  readonly turns = signal<AgentTurn[]>([]);
  private nextTurnId = 1;

  readonly avatarState = computed<AgentAvatarState>(() => {
    if (this.voice.listening()) {
      return 'listening';
    }
    if (this.loading()) {
      return 'thinking';
    }
    if (this.voice.speaking()) {
      return 'speaking';
    }
    const lastTurn = this.turns().at(-1);
    if (this.voice.voiceError() || lastTurn?.status === 'error') {
      return 'error';
    }
    return 'idle';
  });

  onAvatarClick(): void {
    if (this.voice.speaking()) {
      this.voice.stopSpeaking();
      return;
    }
    this.toggleVoiceInput();
  }

  toggleVoiceInput(): void {
    if (this.voice.listening()) {
      this.voice.stopListening();
      return;
    }
    this.voice.startListening((transcript) => {
      this.question = transcript;
      if (this.autoSendVoice()) {
        this.ask(true);
      }
    });
  }

  askPrompt(prompt: string): void {
    this.question = prompt;
    this.ask(false);
  }

  clearConversation(): void {
    this.voice.stopSpeaking();
    this.turns.set([]);
  }

  toggleTurnCollapsed(turnId: number): void {
    this.turns.update((list) => list.map((t) => (t.id === turnId ? { ...t, collapsed: !t.collapsed } : t)));
  }

  setTurnViewMode(turnId: number, viewMode: 'chart' | 'table'): void {
    this.turns.update((list) => list.map((t) => (t.id === turnId ? { ...t, viewMode } : t)));
  }

  ask(viaVoice = false): void {
    const trimmed = this.question.trim();
    if (!trimmed || this.loading()) {
      return;
    }

    const turnId = this.nextTurnId++;
    this.question = '';
    this.loading.set(true);
    this.voice.stopSpeaking();

    const pendingTurn: AgentTurn = {
      id: turnId,
      question: trimmed,
      viaVoice,
      status: 'running',
      collapsed: false,
      viewMode: 'chart',
      response: null,
      formattedHtml: '',
      errorMessage: null,
    };
    this.turns.update((list) => [...list, pendingTurn]);

    this.http
      .post<AssistantResponse>('/api/v1/assistant/query', {
        question: trimmed,
        fromDate: this.fromDate || null,
        toDate: this.toDate || null,
        useLlm: this.useAiLlm(),
      })
      .subscribe({
        next: (res) => {
          this.loading.set(false);
          this.turns.update((list) =>
            list.map((t) =>
              t.id === turnId
                ? {
                    ...t,
                    status: 'completed',
                    response: res,
                    formattedHtml: formatAssistantAnswer(res.answer),
                  }
                : t,
            ),
          );
          if (this.voice.ttsEnabled()) {
            this.voice.speak(res.answer);
          }
        },
        error: (err) => {
          this.loading.set(false);
          const message = extractApiErrorMessage(err, 'Assistant query failed');
          this.turns.update((list) =>
            list.map((t) =>
              t.id === turnId
                ? {
                    ...t,
                    status: 'error',
                    errorMessage: message,
                  }
                : t,
            ),
          );
        },
      });
  }
}

export function formatAssistantAnswer(raw: string): string {
  if (!raw) {
    return '';
  }
  const escaped = raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');

  const formatInline = (text: string): string =>
    text
      .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
      .replace(/`([^`]+)`/g, '<code class="px-1 py-0.5 rounded bg-surface-container font-mono text-xs">$1</code>');

  const lines = escaped.split(/\r?\n/);
  const blocks: string[] = [];
  let listItems: string[] = [];

  const flushList = (): void => {
    if (listItems.length > 0) {
      blocks.push(`<ul class="m-0 pl-5 list-disc flex flex-col gap-1">${listItems.join('')}</ul>`);
      listItems = [];
    }
  };

  for (const line of lines) {
    const trimmed = line.trim();
    const bulletMatch = /^[-*]\s+(.+)$/.exec(trimmed);
    if (bulletMatch) {
      listItems.push(`<li>${formatInline(bulletMatch[1])}</li>`);
    } else {
      flushList();
      if (trimmed.length > 0) {
        blocks.push(`<p class="m-0">${formatInline(trimmed)}</p>`);
      }
    }
  }
  flushList();
  return blocks.join('');
}
