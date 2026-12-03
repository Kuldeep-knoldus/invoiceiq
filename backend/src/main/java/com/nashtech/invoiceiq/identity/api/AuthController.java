package com.nashtech.invoiceiq.identity.api;

import com.nashtech.invoiceiq.identity.application.AuthService;
import com.nashtech.invoiceiq.identity.application.AuthSessionResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshCookieHelper cookieHelper;

    public AuthController(AuthService authService, RefreshCookieHelper cookieHelper) {
        this.authService = authService;
        this.cookieHelper = cookieHelper;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletResponse response
    ) {
        AuthSessionResult result = authService.register(request);
        cookieHelper.writeRefreshCookie(response, result.refreshToken());
        return ResponseEntity.status(HttpStatus.CREATED).body(toAuthResponse(result));
    }

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response
    ) {
        AuthSessionResult result = authService.login(request);
        cookieHelper.writeRefreshCookie(response, result.refreshToken());
        return toAuthResponse(result);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(
            @RequestParam(required = false) UUID organizationId,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        String rawRefreshToken = cookieHelper.readRefreshCookie(request).orElse(null);
        AuthSessionResult result = authService.refresh(rawRefreshToken, organizationId);
        cookieHelper.writeRefreshCookie(response, result.refreshToken());
        return toAuthResponse(result);
    }

    @PostMapping("/switch-organization")
    public AuthResponse switchOrganization(@Valid @RequestBody SwitchOrganizationRequest request) {
        AuthSessionResult result = authService.switchOrganization(request.organizationId());
        return toAuthResponse(result);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        cookieHelper.readRefreshCookie(request).ifPresent(authService::logout);
        cookieHelper.clearRefreshCookie(response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserProfileResponse me() {
        return authService.getCurrentUser();
    }

    private static AuthResponse toAuthResponse(AuthSessionResult result) {
        return new AuthResponse(
                result.accessToken(),
                "Bearer",
                result.accessTokenExpiresAt(),
                result.userId(),
                result.email(),
                result.displayName(),
                result.organizationId(),
                result.organizationName(),
                result.role()
        );
    }
}
