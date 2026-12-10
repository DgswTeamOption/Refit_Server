package com.option.refit.global.jwt;

import com.option.refit.global.config.SecurityConfig;
import com.option.refit.global.error.CustomException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;

// Authorization: Bearer {token} 헤더(앱) 또는 accessToken 쿠키(웹)를 읽어 SecurityContext에 인증 정보를 저장
// - 토큰 없음 : 그냥 통과 (인가 여부는 SecurityConfig가 결정)
// - 토큰 오류 : 기존 ErrorResponse 형식으로 즉시 응답
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final JwtProvider jwtProvider;
    private final JwtErrorResponseWriter errorResponseWriter;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);

        if (token == null) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            SecurityContextHolder.getContext()
                    .setAuthentication(jwtProvider.getAuthentication(token));
        } catch (CustomException e) {
            SecurityContextHolder.clearContext();
            // 공개 경로(로그인·재발급 등)는 만료·손상된 쿠키가 남아 있어도 막지 않는다.
            // HttpOnly 쿠키는 프론트에서 지울 수 없어서, 여기서 401을 주면 다시 로그인할 방법이 없다.
            if (isPublicPath(request)) {
                filterChain.doFilter(request, response);
                return;
            }
            errorResponseWriter.write(response, e.getErrorCode());
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isPublicPath(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return Arrays.stream(SecurityConfig.PUBLIC_URLS).anyMatch(pattern -> PATH_MATCHER.match(pattern, path));
    }

    // Authorization 헤더가 우선, 없으면 웹용 accessToken 쿠키
    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER)) {
            return header.substring(BEARER.length()).trim();
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (AccessTokenCookie.NAME.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
