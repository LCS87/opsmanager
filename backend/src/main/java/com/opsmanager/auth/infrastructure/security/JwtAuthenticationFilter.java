package com.opsmanager.auth.infrastructure.security;

import com.opsmanager.auth.application.port.out.MembershipDirectoryPort;
import com.opsmanager.auth.application.port.out.MembershipSnapshot;
import com.opsmanager.auth.application.port.out.UserAccount;
import com.opsmanager.auth.application.port.out.UserAccountPort;
import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.shared.application.tenant.TenantContext;
import com.opsmanager.shared.domain.security.Permission;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Filtro JWT: valida o access token, recarrega usuário ativo e membership ativa na organização do
 * token e confirma que o papel do token continua igual ao atual (mudança de papel ou desativação
 * invalida o token imediatamente). Popula SecurityContext, TenantContext e MDC, e limpa tudo ao
 * final da requisição. Tokens inválidos seguem sem autenticação (a cadeia responde 401 nos
 * endpoints protegidos).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String MDC_USER_ID = "userId";
    public static final String MDC_ORGANIZATION_ID = "organizationId";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenService tokenService;
    private final UserAccountPort userAccountPort;
    private final MembershipDirectoryPort membershipDirectoryPort;

    public JwtAuthenticationFilter(
            JwtTokenService tokenService,
            UserAccountPort userAccountPort,
            MembershipDirectoryPort membershipDirectoryPort) {
        this.tokenService = tokenService;
        this.userAccountPort = userAccountPort;
        this.membershipDirectoryPort = membershipDirectoryPort;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        boolean contextPopulated = false;
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            Optional<JwtClaims> claims = tokenService.parse(token);
            if (claims.isPresent()) {
                JwtClaims jwtClaims = claims.get();
                Optional<UserAccount> account =
                        userAccountPort.findById(jwtClaims.userId()).filter(UserAccount::isActive);
                Optional<MembershipSnapshot> membership =
                        membershipDirectoryPort
                                .findActive(jwtClaims.userId(), jwtClaims.organizationId())
                                .filter(current -> current.role() == jwtClaims.role());
                if (account.isPresent() && membership.isPresent()) {
                    UserAccount user = account.get();
                    Actor actor =
                            new Actor(
                                    user.id(),
                                    jwtClaims.organizationId(),
                                    jwtClaims.role(),
                                    user.name(),
                                    user.email());
                    List<GrantedAuthority> authorities = new ArrayList<>();
                    authorities.add(new SimpleGrantedAuthority(actor.role().authority()));
                    for (Permission permission : actor.role().permissions()) {
                        authorities.add(new SimpleGrantedAuthority(permission.authority()));
                    }
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(actor, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    TenantContext.set(actor);
                    MDC.put(MDC_USER_ID, actor.userId().toString());
                    MDC.put(MDC_ORGANIZATION_ID, actor.organizationId().toString());
                    contextPopulated = true;
                }
            }
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (contextPopulated) {
                TenantContext.clear();
                MDC.remove(MDC_USER_ID);
                MDC.remove(MDC_ORGANIZATION_ID);
            }
        }
    }
}
