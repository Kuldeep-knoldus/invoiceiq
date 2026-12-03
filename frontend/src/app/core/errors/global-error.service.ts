import { Injectable, signal } from '@angular/core';

export interface GlobalErrorItem {
  id: string;
  title: string;
  message: string;
}

@Injectable({ providedIn: 'root' })
export class GlobalErrorService {
  readonly errors = signal<GlobalErrorItem[]>([]);
  private lastShown = new Map<string, number>();

  show(message: string, title = 'Error'): void {
    const key = `${title}:${message}`;
    const now = Date.now();
    const prev = this.lastShown.get(key) ?? 0;
    if (now - prev < 3000) {
      return;
    }
    this.lastShown.set(key, now);

    const id = `${now}-${Math.random().toString(36).slice(2, 8)}`;
    this.errors.update((list) => [...list.slice(-3), { id, title, message }]);

    setTimeout(() => this.dismiss(id), 7000);
  }

  dismiss(id: string): void {
    this.errors.update((list) => list.filter((e) => e.id !== id));
  }
}
