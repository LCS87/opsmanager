import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';

type ApiStatus = 'checking' | 'online' | 'offline';

interface HealthResponse {
  status: string;
}

/**
 * Página inicial da Fase 0: confirma que o frontend está de pé e consegue
 * falar com a API (via proxy de desenvolvimento ou proxy reverso do nginx).
 */
@Component({
  selector: 'app-home',
  imports: [MatButtonModule, MatCardModule, MatIconModule],
  templateUrl: './home.html',
  styleUrl: './home.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Home {
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly apiStatus = signal<ApiStatus>('checking');
  protected readonly stack = signal([
    'Java 21',
    'Spring Boot 3.5',
    'Angular 22',
    'PostgreSQL 17',
    'Redis 7.4',
    'Docker',
  ]);

  constructor() {
    this.checkApi();
  }

  protected checkApi(): void {
    this.apiStatus.set('checking');
    this.http
      .get<HealthResponse>('/actuator/health')
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (health) => this.apiStatus.set(health.status === 'UP' ? 'online' : 'offline'),
        error: () => this.apiStatus.set('offline'),
      });
  }
}
