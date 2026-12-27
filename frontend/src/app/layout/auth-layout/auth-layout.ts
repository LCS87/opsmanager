import { ChangeDetectionStrategy, Component } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink, RouterOutlet } from '@angular/router';

/** Layout das telas públicas de autenticação (login, cadastro e aceite de convite). */
@Component({
  selector: 'app-auth-layout',
  imports: [RouterOutlet, RouterLink, MatIconModule],
  templateUrl: './auth-layout.html',
  styleUrl: './auth-layout.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AuthLayout {
  protected readonly year = new Date().getFullYear();
}
