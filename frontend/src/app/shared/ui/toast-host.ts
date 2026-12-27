import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { NotificationService } from '../../core/notifications/notification.service';

/** Host global de toasts (canto superior direito), acessível por leitores de tela. */
@Component({
  selector: 'app-toast-host',
  imports: [MatIconModule, MatButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="toasts" aria-live="polite" aria-atomic="false">
      @for (item of notifications(); track item.id) {
        <div
          class="toast"
          [class.toast--success]="item.kind === 'success'"
          [class.toast--error]="item.kind === 'error'"
          [attr.role]="item.kind === 'error' ? 'alert' : 'status'"
          data-testid="toast"
        >
          <mat-icon aria-hidden="true">
            @switch (item.kind) {
              @case ('success') {
                check_circle
              }
              @case ('error') {
                error
              }
              @default {
                info
              }
            }
          </mat-icon>
          <span class="toast__message">{{ item.message }}</span>
          <button
            matIconButton
            type="button"
            aria-label="Fechar notificação"
            (click)="dismiss(item.id)"
          >
            <mat-icon aria-hidden="true">close</mat-icon>
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .toasts {
      position: fixed;
      top: 1rem;
      right: 1rem;
      z-index: 1000;
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      width: min(24rem, calc(100vw - 2rem));
      pointer-events: none;
    }

    .toast {
      display: flex;
      align-items: flex-start;
      gap: 0.5rem;
      padding: 0.75rem 0.5rem 0.75rem 0.875rem;
      border-radius: 0.75rem;
      box-shadow: var(--mat-sys-level3);
      background: var(--mat-sys-inverse-surface);
      color: var(--mat-sys-inverse-on-surface);
      pointer-events: auto;
      font: var(--mat-sys-body-medium);
    }

    .toast--success {
      background: #1b5e20;
      color: #ffffff;
    }

    .toast--error {
      background: #b3261e;
      color: #ffffff;
    }

    .toast__message {
      flex: 1;
      padding-top: 0.125rem;
      overflow-wrap: anywhere;
    }
  `,
})
export class ToastHost {
  private readonly service = inject(NotificationService);
  protected readonly notifications = this.service.notifications;

  protected dismiss(id: number): void {
    this.service.dismiss(id);
  }
}
