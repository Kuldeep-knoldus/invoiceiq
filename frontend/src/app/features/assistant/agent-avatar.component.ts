import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

export type AgentAvatarState = 'idle' | 'listening' | 'thinking' | 'speaking' | 'error';

@Component({
  selector: 'app-agent-avatar',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button
      type="button"
      class="group relative flex flex-col items-center justify-center p-3 rounded-2xl border-0 bg-transparent cursor-pointer focus-visible:outline-2 focus-visible:outline-secondary focus-visible:outline-offset-4"
      [attr.aria-label]="ariaLabel()"
      (click)="avatarClick.emit()">
      <!-- Ambient state aura / sonar rings -->
      <div class="relative flex items-center justify-center w-40 h-40">
        @if (state() === 'listening') {
          <span
            class="absolute inset-1 rounded-full bg-emerald-500/20 animate-ping"
            style="animation-duration: 1.8s"></span>
          <span class="absolute inset-4 rounded-full border-2 border-emerald-400/50 animate-pulse"></span>
        } @else if (state() === 'thinking') {
          <span
            class="absolute inset-2 rounded-full border-2 border-dashed border-sky-400/60 animate-spin"
            style="animation-duration: 6s"></span>
          <span class="absolute inset-5 rounded-full bg-sky-500/10 animate-pulse"></span>
        } @else if (state() === 'speaking') {
          <span class="absolute inset-2 rounded-full bg-emerald-400/15 animate-pulse"></span>
          <span
            class="absolute inset-0 rounded-full border border-emerald-400/40 animate-ping"
            style="animation-duration: 2.2s"></span>
        } @else if (state() === 'error') {
          <span class="absolute inset-3 rounded-full bg-red-500/15 animate-pulse"></span>
        } @else {
          <span
            class="absolute inset-4 rounded-full bg-emerald-500/10 group-hover:bg-emerald-500/20 transition-colors"></span>
        }

        <!-- Expressive SVG Robot Mascot -->
        <svg
          viewBox="0 0 160 160"
          class="relative z-10 w-36 h-36 drop-shadow-[0_10px_20px_rgba(5,150,105,0.2)] transition-transform duration-300 group-hover:scale-105"
          [class.iq-robot-float]="state() === 'idle' || state() === 'speaking'"
          [class.iq-robot-listen]="state() === 'listening'"
          aria-hidden="true">
          <defs>
            <linearGradient id="iqBodyGrad" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stop-color="#1e293b" />
              <stop offset="100%" stop-color="#0f172a" />
            </linearGradient>
            <linearGradient id="iqVisorGrad" x1="0" y1="0" x2="1" y2="0">
              <stop offset="0%" stop-color="#022c22" />
              <stop offset="50%" stop-color="#064e3b" />
              <stop offset="100%" stop-color="#022c22" />
            </linearGradient>
          </defs>

          <!-- Antenna -->
          <line x1="80" y1="16" x2="80" y2="32" stroke="#64748b" stroke-width="4" stroke-linecap="round" />
          <circle cx="80" cy="13" r="6" [attr.fill]="accentColor()" [class.animate-pulse]="state() !== 'idle'" />

          <!-- Side Ear Pods / Audio Sensors -->
          <rect x="20" y="58" width="12" height="30" rx="6" fill="#334155" stroke="#475569" stroke-width="2" />
          <rect x="128" y="58" width="12" height="30" rx="6" fill="#334155" stroke="#475569" stroke-width="2" />
          <circle cx="26" cy="73" r="3" [attr.fill]="accentColor()" />
          <circle cx="134" cy="73" r="3" [attr.fill]="accentColor()" />

          <!-- Robot Head -->
          <rect
            x="32"
            y="32"
            width="96"
            height="72"
            rx="24"
            fill="url(#iqBodyGrad)"
            [attr.stroke]="accentColor()"
            stroke-width="2.5" />

          <!-- Inner Face Visor -->
          <rect
            x="43"
            y="45"
            width="74"
            height="44"
            rx="14"
            fill="url(#iqVisorGrad)"
            stroke="#0f766e"
            stroke-width="1.5" />

          <!-- Eyes / State Expression -->
          @if (state() === 'thinking') {
            <!-- Scanning neural bar -->
            <rect x="52" y="61" width="56" height="6" rx="3" fill="#0ea5e9" opacity="0.3" />
            <rect class="iq-scan-bar" x="52" y="61" width="20" height="6" rx="3" fill="#38bdf8" />
            <circle cx="62" cy="78" r="2.2" fill="#38bdf8" class="animate-bounce" />
            <circle cx="80" cy="78" r="2.2" fill="#38bdf8" class="animate-bounce" style="animation-delay: 120ms" />
            <circle cx="98" cy="78" r="2.2" fill="#38bdf8" class="animate-bounce" style="animation-delay: 240ms" />
          } @else if (state() === 'error') {
            <path d="M56 58 L66 68 M66 58 L56 68" stroke="#f87171" stroke-width="3.2" stroke-linecap="round" />
            <path d="M94 58 L104 68 M104 58 L94 68" stroke="#f87171" stroke-width="3.2" stroke-linecap="round" />
            <path d="M68 79 Q80 73 92 79" fill="none" stroke="#f87171" stroke-width="2.5" stroke-linecap="round" />
          } @else {
            <!-- Left & Right glowing LED eyes -->
            <ellipse
              cx="62"
              cy="62"
              rx="6.5"
              [attr.ry]="state() === 'listening' ? 8 : 6.5"
              [attr.fill]="accentColor()"
              class="iq-eye-blink" />
            <ellipse
              cx="98"
              cy="62"
              rx="6.5"
              [attr.ry]="state() === 'listening' ? 8 : 6.5"
              [attr.fill]="accentColor()"
              class="iq-eye-blink" />
            <!-- Eye glints -->
            <circle cx="60" cy="59.5" r="2" fill="#ecfdf5" opacity="0.9" />
            <circle cx="96" cy="59.5" r="2" fill="#ecfdf5" opacity="0.9" />

            <!-- Mouth / Voice Equalizer -->
            @if (state() === 'speaking' || state() === 'listening') {
              <rect class="iq-eq-bar-1" x="63" y="75" width="4" height="8" rx="2" [attr.fill]="accentColor()" />
              <rect class="iq-eq-bar-2" x="71" y="73" width="4" height="12" rx="2" [attr.fill]="accentColor()" />
              <rect class="iq-eq-bar-3" x="78" y="71" width="4" height="14" rx="2" [attr.fill]="accentColor()" />
              <rect class="iq-eq-bar-2" x="85" y="73" width="4" height="12" rx="2" [attr.fill]="accentColor()" />
              <rect class="iq-eq-bar-1" x="93" y="75" width="4" height="8" rx="2" [attr.fill]="accentColor()" />
            } @else {
              <path
                d="M67 76 Q80 83 93 76"
                fill="none"
                [attr.stroke]="accentColor()"
                stroke-width="2.8"
                stroke-linecap="round" />
            }
          }

          <!-- Neck & Torso Base -->
          <rect x="68" y="104" width="24" height="8" rx="3" fill="#475569" />
          <path
            d="M44 114 Q80 108 116 114 L122 142 Q80 148 38 142 Z"
            fill="url(#iqBodyGrad)"
            stroke="#334155"
            stroke-width="2" />

          <!-- Chest Core Badge -->
          <circle cx="80" cy="128" r="9" fill="#022c22" [attr.stroke]="accentColor()" stroke-width="2" />
          <text
            x="80"
            y="131.5"
            text-anchor="middle"
            font-size="8.5"
            font-weight="700"
            font-family="monospace"
            [attr.fill]="accentColor()">
            IQ
          </text>
        </svg>
      </div>

      <!-- Status Pill -->
      <span
        class="mt-1 inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium border transition-colors"
        [class]="pillClasses()">
        <span class="w-2 h-2 rounded-full" [class]="dotClasses()"></span>
        {{ statusLabel() }}
      </span>
    </button>
  `,
  styles: `
    @keyframes iqFloat {
      0%,
      100% {
        transform: translateY(0px);
      }
      50% {
        transform: translateY(-5px);
      }
    }
    @keyframes iqBlink {
      0%,
      92%,
      100% {
        transform: scaleY(1);
      }
      96% {
        transform: scaleY(0.12);
      }
    }
    @keyframes iqEq {
      0%,
      100% {
        transform: scaleY(0.45);
      }
      50% {
        transform: scaleY(1.15);
      }
    }
    @keyframes iqScan {
      0%,
      100% {
        transform: translateX(0px);
      }
      50% {
        transform: translateX(36px);
      }
    }
    .iq-robot-float {
      animation: iqFloat 3.4s ease-in-out infinite;
    }
    .iq-robot-listen {
      transform: scale(1.04);
    }
    .iq-eye-blink {
      transform-box: fill-box;
      transform-origin: center;
      animation: iqBlink 4.2s infinite;
    }
    .iq-eq-bar-1,
    .iq-eq-bar-2,
    .iq-eq-bar-3 {
      transform-box: fill-box;
      transform-origin: center;
    }
    .iq-eq-bar-1 {
      animation: iqEq 0.55s ease-in-out infinite;
    }
    .iq-eq-bar-2 {
      animation: iqEq 0.45s ease-in-out infinite 0.12s;
    }
    .iq-eq-bar-3 {
      animation: iqEq 0.4s ease-in-out infinite 0.24s;
    }
    .iq-scan-bar {
      animation: iqScan 1.4s ease-in-out infinite;
    }
  `,
})
export class AgentAvatarComponent {
  readonly state = input.required<AgentAvatarState>();
  readonly avatarClick = output<void>();

  readonly accentColor = computed(() => {
    switch (this.state()) {
      case 'listening':
        return '#10b981';
      case 'thinking':
        return '#38bdf8';
      case 'speaking':
        return '#34d399';
      case 'error':
        return '#f87171';
      default:
        return '#10b981';
    }
  });

  readonly statusLabel = computed(() => {
    switch (this.state()) {
      case 'listening':
        return 'Listening - speak now...';
      case 'thinking':
        return 'Executing agent tools...';
      case 'speaking':
        return 'Speaking response (click to stop)';
      case 'error':
        return 'Needs attention';
      default:
        return 'Ready - click robot or mic to talk';
    }
  });

  readonly ariaLabel = computed(() => {
    switch (this.state()) {
      case 'listening':
        return 'Stop listening';
      case 'speaking':
        return 'Stop agent voice';
      default:
        return 'Activate voice command for InvoiceIQ AI Agent';
    }
  });

  readonly pillClasses = computed(() => {
    switch (this.state()) {
      case 'listening':
        return 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/40';
      case 'thinking':
        return 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/40';
      case 'speaking':
        return 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/40';
      case 'error':
        return 'bg-error-container text-on-error-container border-error/30';
      default:
        return 'bg-surface-low text-on-surface-variant border-outline-variant';
    }
  });

  readonly dotClasses = computed(() => {
    switch (this.state()) {
      case 'listening':
        return 'bg-emerald-500 animate-ping';
      case 'thinking':
        return 'bg-sky-500 animate-pulse';
      case 'speaking':
        return 'bg-emerald-500 animate-pulse';
      case 'error':
        return 'bg-error';
      default:
        return 'bg-emerald-500';
    }
  });
}
