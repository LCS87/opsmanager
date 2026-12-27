import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { UserProfile } from '../../core/models/api.models';

interface UpdateProfilePayload {
  name: string;
}

interface ChangePasswordPayload {
  currentPassword: string;
  newPassword: string;
}

/** Endpoints do próprio usuário (USR-01): perfil e troca de senha. */
@Injectable({ providedIn: 'root' })
export class ProfileService {
  private readonly http = inject(HttpClient);
  private readonly api = '/api/v1';

  getProfile(): Observable<UserProfile> {
    return this.http.get<UserProfile>(`${this.api}/users/me`);
  }

  updateProfile(name: string): Observable<UserProfile> {
    const payload: UpdateProfilePayload = { name: name.trim() };
    return this.http.patch<UserProfile>(`${this.api}/users/me`, payload);
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    const payload: ChangePasswordPayload = { currentPassword, newPassword };
    return this.http.post<void>(`${this.api}/users/me/change-password`, payload);
  }
}
