package com.cloudcostx.security;

import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.identity.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final TenantService tenantService;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository, TenantService tenantService) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.tenantService = tenantService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims claims = jwtService.parse(header.substring(7));
                UUID userId = UUID.fromString(claims.get("userId", String.class));
                var user = userRepository.findById(userId)
                        .orElseThrow(() -> new ApiException("User not found", HttpStatus.UNAUTHORIZED));
                if (!user.active) throw new ApiException("User account is disabled", HttpStatus.UNAUTHORIZED);

                String orgHeader = request.getHeader("X-Organization-Id");
                UUID tokenOrg = claims.get("orgId", String.class) == null || claims.get("orgId", String.class).isBlank()
                        ? null : UUID.fromString(claims.get("orgId", String.class));
                UUID orgId = orgHeader != null && !orgHeader.isBlank() ? UUID.fromString(orgHeader) : tokenOrg;

                @SuppressWarnings("unchecked")
                List<String> roleNames = (List<String>) claims.get("roles", List.class);
                Set<com.cloudcostx.identity.domain.PlatformRole> roles = roleNames == null
                        ? Set.of()
                        : roleNames.stream().map(com.cloudcostx.identity.domain.PlatformRole::valueOf)
                        .collect(java.util.stream.Collectors.toSet());

                AuthenticatedUser principal = new AuthenticatedUser(user.id, user.email, orgId, roles,
                        Boolean.TRUE.equals(claims.get("superAdmin", Boolean.class)));
                principal = tenantService.refreshPrincipal(principal, orgId);
                var authentication = new UsernamePasswordAuthenticationToken(
                        principal, null, principal.authorities());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (ApiException ex) {
                response.setStatus(ex.status().value());
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"" + ex.getMessage().replace("\"", "") + "\"}");
                return;
            } catch (Exception ex) {
                response.setStatus(HttpStatus.UNAUTHORIZED.value());
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"Invalid or expired token\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
