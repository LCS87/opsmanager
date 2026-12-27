package com.opsmanager.auth.presentation.dto;

import com.opsmanager.auth.application.query.AuthResult;
import java.util.List;

/** Resposta de registro, login e troca de organização. */
public record AuthResponse(
        String accessToken,
        String refreshToken,
        long expiresIn,
        UserResponse user,
        OrganizationResponse activeOrganization,
        List<OrganizationResponse> organizations) {

    public static AuthResponse from(AuthResult result) {
        return new AuthResponse(
                result.accessToken(),
                result.refreshToken(),
                result.expiresIn(),
                UserResponse.from(result.user()),
                OrganizationResponse.from(result.activeOrganization()),
                result.organizations().stream().map(OrganizationResponse::from).toList());
    }
}
