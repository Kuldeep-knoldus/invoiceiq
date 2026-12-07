package com.nashtech.invoiceiq.identity.api;

import com.nashtech.invoiceiq.common.infrastructure.JwtProperties;
import com.nashtech.invoiceiq.identity.infrastructure.CookieProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

@Component
public class RefreshCookieHelper {

    private static final String COOKIE_PATH = "/api/v1/auth";

    private final CookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public RefreshCookieHelper(CookieProperties cookieProperties, JwtProperties jwtProperties) {
        this.cookieProperties = cookieProperties;
        this.jwtProperties = jwtProperties;
    }

    public void writeRefreshCookie(HttpServletResponse response, String rawRefreshToken) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(rawRefreshToken, jwtProperties.refreshTokenTtl()).toString());
    }

    public void clearRefreshCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("", Duration.ZERO).toString());
    }

    private ResponseCookie buildCookie(String value, Duration maxAge) {
        return ResponseCookie.from(cookieProperties.refreshTokenName(), value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }

    public Optional<String> readRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(c -> cookieProperties.refreshTokenName().equals(c.getName()))
                .map(Cookie::getValue)
                .filter(v -> v != null && !v.isBlank())
                .findFirst();
    }
}
