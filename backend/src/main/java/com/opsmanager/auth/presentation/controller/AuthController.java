package com.opsmanager.auth.presentation.controller;

import com.opsmanager.auth.application.command.LoginCommand;
import com.opsmanager.auth.application.command.RegisterOrganizationCommand;
import com.opsmanager.auth.application.port.in.AuthQueryUseCase;
import com.opsmanager.auth.application.port.in.LoginUseCase;
import com.opsmanager.auth.application.port.in.LogoutUseCase;
import com.opsmanager.auth.application.port.in.RefreshTokenUseCase;
import com.opsmanager.auth.application.port.in.RegisterOrganizationUseCase;
import com.opsmanager.auth.application.port.in.SwitchOrganizationUseCase;
import com.opsmanager.auth.presentation.dto.AuthResponse;
import com.opsmanager.auth.presentation.dto.LoginRequest;
import com.opsmanager.auth.presentation.dto.LogoutRequest;
import com.opsmanager.auth.presentation.dto.MeResponse;
import com.opsmanager.auth.presentation.dto.RefreshRequest;
import com.opsmanager.auth.presentation.dto.RefreshResponse;
import com.opsmanager.auth.presentation.dto.RegisterRequest;
import com.opsmanager.auth.presentation.dto.SwitchOrganizationRequest;
import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.shared.application.web.ClientIpResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints de autenticação (docs/04-api.md, seção 4). */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação")
public class AuthController {

    private final RegisterOrganizationUseCase registerOrganizationUseCase;
    private final LoginUseCase loginUseCase;
    private final RefreshTokenUseCase refreshTokenUseCase;
    private final LogoutUseCase logoutUseCase;
    private final SwitchOrganizationUseCase switchOrganizationUseCase;
    private final AuthQueryUseCase authQueryUseCase;

    public AuthController(
            RegisterOrganizationUseCase registerOrganizationUseCase,
            LoginUseCase loginUseCase,
            RefreshTokenUseCase refreshTokenUseCase,
            LogoutUseCase logoutUseCase,
            SwitchOrganizationUseCase switchOrganizationUseCase,
            AuthQueryUseCase authQueryUseCase) {
        this.registerOrganizationUseCase = registerOrganizationUseCase;
        this.loginUseCase = loginUseCase;
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.logoutUseCase = logoutUseCase;
        this.switchOrganizationUseCase = switchOrganizationUseCase;
        this.authQueryUseCase = authQueryUseCase;
    }

    @PostMapping("/register")
    @Operation(
            summary =
                    "Cria a organização, o primeiro ORG_ADMIN e as políticas de SLA padrão; retorna"
                            + " tokens")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response =
                AuthResponse.from(
                        registerOrganizationUseCase.register(
                                new RegisterOrganizationCommand(
                                        request.organizationName(),
                                        request.document(),
                                        request.adminName(),
                                        request.adminEmail(),
                                        request.password())));
        return ResponseEntity.created(URI.create("/api/v1/auth/me")).body(response);
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica por e-mail e senha e emite access e refresh tokens")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        String clientIp =
                ClientIpResolver.resolve(
                        httpRequest.getHeader(ClientIpResolver.FORWARDED_FOR_HEADER),
                        httpRequest.getRemoteAddr());
        return AuthResponse.from(
                loginUseCase.login(
                        new LoginCommand(request.email(), request.password()), clientIp));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotaciona o refresh token e emite um novo access token")
    public RefreshResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return RefreshResponse.from(refreshTokenUseCase.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoga a família de refresh tokens do token informado")
    public void logout(
            @AuthenticationPrincipal Actor actor, @Valid @RequestBody LogoutRequest request) {
        logoutUseCase.logout(actor, request.refreshToken());
    }

    @PostMapping("/switch-organization")
    @Operation(summary = "Emite novos tokens para outra organização do usuário")
    public AuthResponse switchOrganization(
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody SwitchOrganizationRequest request) {
        return AuthResponse.from(
                switchOrganizationUseCase.switchOrganization(actor, request.organizationId()));
    }

    @GetMapping("/me")
    @Operation(summary = "Usuário atual, organizações e papel na organização ativa")
    public MeResponse me(@AuthenticationPrincipal Actor actor) {
        return MeResponse.from(authQueryUseCase.me(actor));
    }
}
