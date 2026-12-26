package com.utm.campushub.identity.security;

import com.utm.campushub.identity.user.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final StringRedisTemplate redisTemplate;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
        try {
            Claims claims = jwtService.parseClaims(token);
            String tokenType = claims.get("type", String.class);
            String jti = claims.getId();

            if (!"ACCESS".equals(tokenType) || Boolean.TRUE.equals(redisTemplate.hasKey("campushub:jwt:blacklist:" + jti))) {
                filterChain.doFilter(request, response);
                return;
            }

            String matricNo = claims.getSubject();
            if (matricNo != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                userRepository.findByMatricNo(matricNo)
                        .filter(user -> "ACTIVE".equalsIgnoreCase(user.getStatus()))
                        .ifPresent(user -> {
                            UserPrincipal principal = new UserPrincipal(user);
                            UsernamePasswordAuthenticationToken auth =
                                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                            auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext().setAuthentication(auth);
                        });
            }
        } catch (Exception ignored) {
            // Invalid or expired JWT falls through to Security entrypoint
        }

        filterChain.doFilter(request, response);
    }
}
