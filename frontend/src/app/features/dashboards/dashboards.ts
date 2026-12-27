import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatButtonModule } from '@angular/material/button';
import { CommonModule } from '@angular/common';
import { take } from 'rxjs';
import { DashboardIndicator } from '../../../../core/models/api.models';
import { NotificationService } from '../../../../core/notifications/notification.service';
import { AdminApiService } from '../../../../core/api/admin-api.service';

@Component({
  selector: 'app-dashboards',
  standalone: true,
  imports: [
    CommonModule,
    MatCardModule,
    MatTableModule,
    MatProgressSpinnerModule,
    MatButtonModule,
  ],
  templateUrl: './dashboards.html',
  styleUrl: './dashboards.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Dashboards {
  private readonly api = inject(AdminApiService);
  private readonly notify = inject(NotificationService);
  dashboards = signal<DashboardIndicator[]>([]);
  loading = signal(false);
  error = signal<string | null>(null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .getDashboardIndicators()
      .pipe(take(1))
      .subscribe({
        next: (indicators) => {
          this.dashboards.set(indicators);
        },
        error: (err) => {
          this.error.set('Erro ao carregar dashboard. Tente novamente.');
          this.notify.error('Erro ao carregar dashboard.');
        },
        complete: () => this.loading.set(false),
      });
  }
}