package com.cloudcostx.identity.controller;

import com.cloudcostx.identity.dto.AuthResponse;
import com.cloudcostx.identity.dto.LoginRequest;
import com.cloudcostx.identity.dto.LogoutRequest;
import com.cloudcostx.identity.dto.RefreshRequest;
import com.cloudcostx.identity.dto.RegisterOrganizationRequest;
import com.cloudcostx.identity.service.AuthService;
import com.cloudcostx.security.AuthenticatedUser;
import com.cloudcostx.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, http.getHeader("User-Agent"), http.getRemoteAddr());
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody(required = false) LogoutRequest request) {
        if (request != null) authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public Map<String, Object> me() {
        AuthenticatedUser user = CurrentUser.get();
        return Map.of(
                "userId", user.userId(),
                "email", user.email(),
                "organizationId", user.organizationId() == null ? "" : user.organizationId(),
                "roles", user.roles(),
                "superAdmin", user.superAdmin(),
                "permissions", user.authorities().stream().map(a -> a.getAuthority()).toList()
        );
    }

    @PostMapping("/register-organization")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public AuthResponse registerOrganization(@Valid @RequestBody RegisterOrganizationRequest request) {
        return authService.registerOrganization(request);
    }
}
