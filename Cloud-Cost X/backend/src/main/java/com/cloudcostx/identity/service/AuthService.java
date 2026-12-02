package com.cloudcostx.identity.service;

import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.organization.domain.OrganizationMembership;
import com.cloudcostx.identity.domain.PlatformRole;
import com.cloudcostx.identity.domain.RefreshToken;
import com.cloudcostx.identity.domain.User;
import com.cloudcostx.identity.dto.AuthResponse;
import com.cloudcostx.identity.dto.OrganizationSummary;
import com.cloudcostx.identity.dto.LoginRequest;
import com.cloudcostx.identity.dto.RefreshRequest;
import com.cloudcostx.identity.dto.RegisterOrganizationRequest;
import com.cloudcostx.identity.repository.RefreshTokenRepository;
import com.cloudcostx.identity.repository.UserRepository;
import com.cloudcostx.organization.domain.Organization;
import com.cloudcostx.organization.repository.OrganizationMembershipRepository;
import com.cloudcostx.organization.repository.OrganizationRepository;
import com.cloudcostx.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final int refreshDays;

    public AuthService(UserRepository userRepository, OrganizationRepository organizationRepository,
                       OrganizationMembershipRepository membershipRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, AuditService auditService,
                       @org.springframework.beans.factory.annotation.Value("${security.jwt.refresh-token-days}") int refreshDays) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.refreshDays = refreshDays;
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String userAgent, String ip) {
        User user = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new ApiException("Invalid email or password", HttpStatus.UNAUTHORIZED));
        if (!user.active) throw new ApiException("User account is disabled", HttpStatus.UNAUTHORIZED);
        if (user.lockedUntil != null && user.lockedUntil.isAfter(Instant.now())) {
            throw new ApiException("Account temporarily locked", HttpStatus.TOO_MANY_REQUESTS);
        }
        if (!passwordEncoder.matches(request.password(), user.passwordHash)) {
            user.failedLoginAttempts++;
            if (user.failedLoginAttempts >= 5) user.lockedUntil = Instant.now().plus(15, ChronoUnit.MINUTES);
            userRepository.save(user);
            throw new ApiException("Invalid email or password", HttpStatus.UNAUTHORIZED);
        }
        user.failedLoginAttempts = 0;
        user.lockedUntil = null;
        user.lastLoginAt = Instant.now();
        userRepository.save(user);

        List<OrganizationMembership> memberships = membershipRepository.findByUserIdAndActiveTrue(user.id);
        UUID activeOrg = memberships.isEmpty() ? null : memberships.get(0).organization.id;
        var summaries = memberships.stream()
                .map(m -> new OrganizationSummary(m.organization.id, m.organization.name, m.organization.slug, m.role))
                .toList();
        List<String> roles = memberships.stream().map(m -> m.role.name()).distinct().toList();
        String accessToken = jwtService.generateAccessToken(user.id, user.email, activeOrg, roles, user.superAdmin);
        String refreshToken = issueRefreshToken(user, userAgent, ip);
        auditService.log(activeOrg, user.id, user.email, "LOGIN", "USER", user.id.toString(), "Successful login", ip);
        return new AuthResponse(accessToken, refreshToken, "Bearer", jwtService.accessTokenSeconds(),
                new AuthResponse.UserInfo(user.id, user.email, user.fullName, user.superAdmin),
                summaries, activeOrg);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        String hash = sha256(request.refreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new ApiException("Invalid refresh token", HttpStatus.UNAUTHORIZED));
        if (stored.revokedAt != null || stored.expiresAt.isBefore(Instant.now())) {
            throw new ApiException("Refresh token expired or revoked", HttpStatus.UNAUTHORIZED);
        }
        User user = stored.user;
        if (!user.active) throw new ApiException("User account is disabled", HttpStatus.UNAUTHORIZED);
        List<OrganizationMembership> memberships = membershipRepository.findByUserIdAndActiveTrue(user.id);
        UUID activeOrg = memberships.isEmpty() ? null : memberships.get(0).organization.id;
        List<String> roles = memberships.stream().map(m -> m.role.name()).distinct().toList();

        String newRefresh = issueRefreshToken(user, stored.userAgent, stored.ipAddress);
        stored.revokedAt = Instant.now();
        stored.replacedByHash = sha256(newRefresh);
        refreshTokenRepository.save(stored);

        String accessToken = jwtService.generateAccessToken(user.id, user.email, activeOrg, roles, user.superAdmin);
        return new AuthResponse(accessToken, newRefresh, "Bearer", jwtService.accessTokenSeconds(),
                new AuthResponse.UserInfo(user.id, user.email, user.fullName, user.superAdmin),
                memberships.stream()
                        .map(m -> new OrganizationSummary(m.organization.id, m.organization.name,
                                m.organization.slug, m.role)).toList(), activeOrg);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenRepository.findByTokenHash(sha256(refreshToken)).ifPresent(token -> {
            token.revokedAt = Instant.now();
            refreshTokenRepository.save(token);
        });
    }

    @Transactional
    public AuthResponse registerOrganization(RegisterOrganizationRequest request) {
        if (organizationRepository.existsBySlug(request.slug())) {
            throw new ApiException("Organization slug already exists", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByEmailIgnoreCase(request.adminEmail())) {
            throw new ApiException("Admin email already registered", HttpStatus.CONFLICT);
        }
        Organization org = new Organization();
        org.name = request.organizationName();
        org.slug = request.slug();
        org.description = request.description();
        org.defaultCurrency = request.defaultCurrency() == null ? "USD" : request.defaultCurrency().toUpperCase();
        org = organizationRepository.save(org);

        User admin = new User();
        admin.email = request.adminEmail().toLowerCase();
        admin.passwordHash = passwordEncoder.encode(request.adminPassword());
        admin.fullName = request.adminFullName();
        admin = userRepository.save(admin);

        OrganizationMembership membership = new OrganizationMembership();
        membership.organization = org;
        membership.user = admin;
        membership.role = PlatformRole.ORG_ADMIN;
        membershipRepository.save(membership);

        auditService.log(org.id, admin.id, admin.email, "ORGANIZATION_REGISTERED", "ORGANIZATION",
                org.id.toString(), org.name, null);
        String accessToken = jwtService.generateAccessToken(admin.id, admin.email, org.id,
                List.of(PlatformRole.ORG_ADMIN.name()), false);
        String refreshToken = issueRefreshToken(admin, null, null);
        return new AuthResponse(accessToken, refreshToken, "Bearer", jwtService.accessTokenSeconds(),
                new AuthResponse.UserInfo(admin.id, admin.email, admin.fullName, false),
                List.of(new OrganizationSummary(org.id, org.name, org.slug, PlatformRole.ORG_ADMIN)), org.id);
    }

    public User findById(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));
    }

    private String issueRefreshToken(User user, String userAgent, String ip) {
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        RefreshToken refresh = new RefreshToken();
        refresh.user = user;
        refresh.tokenHash = sha256(token);
        refresh.expiresAt = Instant.now().plus(refreshDays, ChronoUnit.DAYS);
        refresh.userAgent = userAgent;
        refresh.ipAddress = ip;
        refreshTokenRepository.save(refresh);
        return token;
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
