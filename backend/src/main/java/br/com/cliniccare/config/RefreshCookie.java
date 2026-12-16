package br.com.cliniccare.config;

import br.com.cliniccare.dto.AuthDtos.AuthResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.time.Duration;

/** Refresh token só em cookie HttpOnly (auditoria H12): nunca no corpo/localStorage. */
public final class RefreshCookie {
    public static final String NAME = "cliniccare_refresh";
    private RefreshCookie() {}

    public static AuthResponse set(HttpServletRequest request, HttpServletResponse response, AuthResponse auth) {
        if (auth == null || auth.refreshToken() == null) return auth;
        ResponseCookie cookie = ResponseCookie.from(NAME, auth.refreshToken())
            .httpOnly(true).secure(request.isSecure()).sameSite("Strict")
            .path("/api/auth").maxAge(Duration.ofDays(14)).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return strip(auth);
    }

    public static AuthResponse strip(AuthResponse auth) {
        return auth == null ? null : new AuthResponse(auth.accessToken(), null, auth.user(), auth.clinicName(), auth.mustChangePassword());
    }

    public static void clear(HttpServletRequest request, HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(NAME, "")
            .httpOnly(true).secure(request.isSecure()).sameSite("Strict")
            .path("/api/auth").maxAge(Duration.ZERO).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public static String read(HttpServletRequest request) {
        if (request.getCookies() == null) return null;
        for (Cookie c : request.getCookies()) if (NAME.equals(c.getName())) return c.getValue();
        return null;
    }
}
