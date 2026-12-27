import { Injectable, signal } from '@angular/core';

export type NotificationKind = 'success' | 'error' | 'info';

export interface AppNotification {
  id: number;
  kind: NotificationKind;
  message: string;
}

/** Toasts globais (sucesso, erro e informação) exibidos pelo host no App root. */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private nextId = 1;
  private readonly items = signal<AppNotification[]>([]);

  readonly notifications = this.items.asReadonly();

  success(message: string): void {
    this.push('success', message);
  }

  info(message: string): void {
    this.push('info', message, 6000);
  }

  error(message: string): void {
    this.push('error', message, 9000);
  }

  dismiss(id: number): void {
    this.items.update((list) => list.filter((item) => item.id !== id));
  }

  clear(): void {
    this.items.set([]);
  }

  private push(kind: NotificationKind, message: string, duration = 5000): void {
    const trimmed = message.trim();
    if (!trimmed) {
      return;
    }
    const id = this.nextId++;
    this.items.update((list) => {
      // Evita repetição idêntica consecutiva (ex.: várias requisições 401 simultâneas).
      if (
        list.length > 0 &&
        list[list.length - 1].message === trimmed &&
        list[list.length - 1].kind === kind
      ) {
        return list;
      }
      return [...list, { id, kind, message: trimmed }];
    });
    globalThis.setTimeout(() => this.dismiss(id), duration);
  }
}
