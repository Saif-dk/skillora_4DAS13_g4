import { Injectable, signal } from '@angular/core';

export type ToastKind = 'success' | 'error' | 'info';

export interface ToastMessage {
  id: number;
  kind: ToastKind;
  text: string;
}

@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly messages = signal<ToastMessage[]>([]);
  private nextId = 1;

  show(text: string, kind: ToastKind = 'info', durationMs = 4500): void {
    const id = this.nextId++;
    this.messages.update(list => [...list, { id, kind, text }]);
    if (durationMs > 0) {
      setTimeout(() => this.dismiss(id), durationMs);
    }
  }

  success(text: string): void {
    this.show(text, 'success', 4200);
  }

  error(text: string): void {
    this.show(text, 'error', 6000);
  }

  info(text: string): void {
    this.show(text, 'info', 4500);
  }

  dismiss(id: number): void {
    this.messages.update(list => list.filter(m => m.id !== id));
  }
}
