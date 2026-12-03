package com.nashtech.invoiceiq.identity.application;

import com.nashtech.invoiceiq.common.application.ConflictException;
import com.nashtech.invoiceiq.common.application.ForbiddenException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.application.UnauthorizedException;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.common.infrastructure.JwtProperties;
import com.nashtech.invoiceiq.identity.api.LoginRequest;
import com.nashtech.invoiceiq.identity.api.RegisterRequest;
import com.nashtech.invoiceiq.identity.api.UserProfileResponse;
import com.nashtech.invoiceiq.identity.domain.MembershipStatus;
import com.nashtech.invoiceiq.identity.domain.TokenHashUtil;
import com.nashtech.invoiceiq.identity.domain.UserStatus;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipEntity;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipJpaRepository;
import com.nashtech.invoiceiq.identity.infrastructure.RefreshTokenEntity;
import com.nashtech.invoiceiq.identity.infrastructure.RefreshTokenJpaRepository;
import com.nashtech.invoiceiq.identity.infrastructure.UserAccountEntity;
import com.nashtech.invoiceiq.identity.infrastructure.UserAccountJpaRepository;
import com.nashtech.invoiceiq.organization.application.CreateOrganizationCommand;
import com.nashtech.invoiceiq.organization.application.OrganizationFacade;
import com.nashtech.invoiceiq.organization.application.OrganizationInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserAccountJpaRepository userRepository;
    private final OrganizationMembershipJpaRepository membershipRepository;
    private final RefreshTokenJpaRepository refreshTokenRepository;
    private final OrganizationFacade organizationFacade;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final JwtProperties jwtProperties;

    @Transactional
    public AuthSessionResult register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailNormalized(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        OrganizationInfo organization = organizationFacade.createOrganization(new CreateOrganizationCommand(
                request.organizationName(),
                request.organizationSlug(),
                request.defaultCountryCode(),
                request.defaultCurrencyCode(),
                request.businessTimezone()
        ));

        Instant now = Instant.now();
        UserAccountEntity user = userRepository.save(new UserAccountEntity(
                UUID.randomUUID(),
                normalizedEmail,
                request.displayName().trim(),
                passwordEncoder.encode(request.password()),
                "LOCAL",
                UserStatus.ACTIVE,
                now
        ));

        OrganizationMembershipEntity membership = membershipRepository.save(new OrganizationMembershipEntity(
                UUID.randomUUID(),
                organization.id(),
                user.getId(),
                Role.ADMIN,
                MembershipStatus.ACTIVE,
                now
        ));

        return issueSessionTokens(user, membership, organization, null, now);
    }

    @Transactional
    public AuthSessionResult login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        UserAccountEntity user = userRepository.findByEmailNormalized(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("User account is not active");
        }
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        OrganizationMembershipEntity membership = resolveMembership(user.getId(), request.organizationId());
        OrganizationInfo organization = organizationFacade.requireActiveOrganization(membership.getOrganizationId());
        return issueSessionTokens(user, membership, organization, null, Instant.now());
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthSessionResult refresh(String rawRefreshToken, UUID targetOrganizationId) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Refresh token is required");
        }

        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        RefreshTokenEntity storedToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        Instant now = Instant.now();
        if (storedToken.getRevokedAt() != null) {
            // Replay of a rotated/revoked token: revoke the entire token family immediately.
            int revokedCount = refreshTokenRepository.revokeActiveByTokenFamilyId(storedToken.getTokenFamilyId(), now);
            log.warn("Refresh token reuse detected for user {} family {}; revoked {} active tokens",
                    storedToken.getUserId(), storedToken.getTokenFamilyId(), revokedCount);
            throw new UnauthorizedException("Refresh token reuse detected; session revoked");
        }

        if (storedToken.getExpiresAt().isBefore(now)) {
            storedToken.revoke(now);
            refreshTokenRepository.save(storedToken);
            throw new UnauthorizedException("Refresh token expired");
        }

        UserAccountEntity user = userRepository.findById(storedToken.getUserId())
                .orElseThrow(() -> new UnauthorizedException("User account not found"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            refreshTokenRepository.revokeActiveByTokenFamilyId(storedToken.getTokenFamilyId(), now);
            throw new ForbiddenException("User account is not active");
        }

        storedToken.revoke(now);
        refreshTokenRepository.save(storedToken);

        OrganizationMembershipEntity membership = resolveMembership(user.getId(), targetOrganizationId);
        OrganizationInfo organization = organizationFacade.requireActiveOrganization(membership.getOrganizationId());
        return issueSessionTokens(user, membership, organization, storedToken.getTokenFamilyId(), now);
    }

    @Transactional(readOnly = true)
    public AuthSessionResult switchOrganization(UUID targetOrganizationId) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UserAccountEntity user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new UnauthorizedException("User account not found"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("User account is not active");
        }

        OrganizationMembershipEntity membership = membershipRepository
                .findByUserIdAndOrganizationIdAndStatus(user.getId(), targetOrganizationId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ForbiddenException("No active membership for target organization"));

        OrganizationInfo organization = organizationFacade.requireActiveOrganization(targetOrganizationId);
        TokenService.IssuedAccessToken accessToken = tokenService.issueAccessToken(
                user.getId(),
                organization.id(),
                user.getEmailNormalized(),
                membership.getRoleCode()
        );

        return new AuthSessionResult(
                accessToken.token(),
                accessToken.expiresAt(),
                null,
                user.getId(),
                user.getEmailNormalized(),
                user.getDisplayName(),
                organization.id(),
                organization.name(),
                membership.getRoleCode()
        );
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash)
                .ifPresent(token -> refreshTokenRepository.revokeActiveByTokenFamilyId(
                        token.getTokenFamilyId(),
                        Instant.now()
                ));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser() {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UserAccountEntity user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new UnauthorizedException("User account not found"));

        List<OrganizationMembershipEntity> memberships = membershipRepository
                .findAllByUserIdAndStatusOrderByJoinedAtAsc(user.getId(), MembershipStatus.ACTIVE);
        Map<UUID, OrganizationInfo> orgsById = organizationFacade.findAllByIds(
                memberships.stream().map(OrganizationMembershipEntity::getOrganizationId).toList()
        );

        List<UserProfileResponse.OrganizationMembershipSummary> summaries = memberships.stream()
                .map(m -> {
                    OrganizationInfo org = orgsById.get(m.getOrganizationId());
                    return new UserProfileResponse.OrganizationMembershipSummary(
                            m.getOrganizationId(),
                            org != null ? org.name() : "",
                            org != null ? org.slug() : "",
                            m.getRoleCode()
                    );
                })
                .toList();

        return new UserProfileResponse(
                user.getId(),
                user.getEmailNormalized(),
                user.getDisplayName(),
                principal.organizationId(),
                principal.role(),
                summaries
        );
    }

    private OrganizationMembershipEntity resolveMembership(UUID userId, UUID requestedOrganizationId) {
        if (requestedOrganizationId != null) {
            return membershipRepository
                    .findByUserIdAndOrganizationIdAndStatus(userId, requestedOrganizationId, MembershipStatus.ACTIVE)
                    .orElseThrow(() -> new ForbiddenException("No active membership for requested organization"));
        }
        return membershipRepository
                .findAllByUserIdAndStatusOrderByJoinedAtAsc(userId, MembershipStatus.ACTIVE)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ForbiddenException("User has no active organization membership"));
    }

    private AuthSessionResult issueSessionTokens(
            UserAccountEntity user,
            OrganizationMembershipEntity membership,
            OrganizationInfo organization,
            UUID existingFamilyId,
            Instant now
    ) {
        UUID familyId = existingFamilyId != null ? existingFamilyId : UUID.randomUUID();
        String rawRefreshToken = TokenHashUtil.generateOpaqueToken();
        String refreshTokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);

        refreshTokenRepository.save(new RefreshTokenEntity(
                UUID.randomUUID(),
                user.getId(),
                familyId,
                refreshTokenHash,
                now.plus(jwtProperties.refreshTokenTtl()),
                now
        ));

        TokenService.IssuedAccessToken accessToken = tokenService.issueAccessToken(
                user.getId(),
                organization.id(),
                user.getEmailNormalized(),
                membership.getRoleCode()
        );

        return new AuthSessionResult(
                accessToken.token(),
                accessToken.expiresAt(),
                rawRefreshToken,
                user.getId(),
                user.getEmailNormalized(),
                user.getDisplayName(),
                organization.id(),
                organization.name(),
                membership.getRoleCode()
        );
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
