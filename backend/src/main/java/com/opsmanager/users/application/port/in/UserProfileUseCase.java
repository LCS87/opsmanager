package com.opsmanager.users.application.port.in;

import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.users.application.command.ChangePasswordCommand;
import com.opsmanager.users.application.command.UpdateProfileCommand;
import com.opsmanager.users.application.query.UserProfileView;

/** Casos de uso do próprio perfil (/users/me). */
public interface UserProfileUseCase {

    UserProfileView getProfile(Actor actor);

    UserProfileView updateProfile(Actor actor, UpdateProfileCommand command);

    void changePassword(Actor actor, ChangePasswordCommand command);
}
