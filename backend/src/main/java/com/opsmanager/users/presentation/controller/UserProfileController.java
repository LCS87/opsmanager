package com.opsmanager.users.presentation.controller;

import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.users.application.command.ChangePasswordCommand;
import com.opsmanager.users.application.command.UpdateProfileCommand;
import com.opsmanager.users.application.port.in.UserProfileUseCase;
import com.opsmanager.users.application.query.UserProfileView;
import com.opsmanager.users.presentation.dto.ChangePasswordRequest;
import com.opsmanager.users.presentation.dto.UpdateProfileRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints do próprio usuário (/api/v1/users/me). */
@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "Usuário atual")
public class UserProfileController {

    private final UserProfileUseCase userProfileUseCase;

    public UserProfileController(UserProfileUseCase userProfileUseCase) {
        this.userProfileUseCase = userProfileUseCase;
    }

    @GetMapping
    @Operation(summary = "Perfil do usuário autenticado")
    public UserProfileView getProfile(@AuthenticationPrincipal Actor actor) {
        return userProfileUseCase.getProfile(actor);
    }

    @PatchMapping
    @Operation(summary = "Atualiza o nome do usuário autenticado")
    public UserProfileView updateProfile(
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody UpdateProfileRequest request) {
        return userProfileUseCase.updateProfile(actor, new UpdateProfileCommand(request.name()));
    }

    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Troca a senha e revoga as sessões do usuário")
    public void changePassword(
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody ChangePasswordRequest request) {
        userProfileUseCase.changePassword(
                actor, new ChangePasswordCommand(request.currentPassword(), request.newPassword()));
    }
}
