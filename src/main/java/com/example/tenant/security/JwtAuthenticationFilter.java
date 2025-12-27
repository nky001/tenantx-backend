package com.example.tenant.security;

import com.example.tenant.common.TenantContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final TokenProvider tokenProvider;

    public JwtAuthenticationFilter(TokenProvider tokenProvider){
        this.tokenProvider = tokenProvider;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            String token = resolveToken(request);
            logger.debug("Processing request: {} with token present: {}", request.getRequestURI(), token != null);
            if (token != null) {
                logger.debug("Token preview: {}...", token.substring(0, Math.min(20, token.length())));
                Jws<Claims> claimsJws = tokenProvider.validateAndParse(token);
                Claims claims = claimsJws.getBody();

                UUID userId = UUID.fromString(claims.getSubject());
                String orgClaim = (String) claims.get("org");
                UUID orgId = orgClaim != null ? UUID.fromString(orgClaim) : null;
                String role = claims.get("role", String.class);

                logger.debug("Valid token for user: {} in organization: {}", userId, orgId);
                
                AuthUser principal = new AuthUser(userId, orgId, role);

                if (orgId != null) {
                    TenantContext.setTenantId(orgId);
                }

                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(principal, token, null);

                SecurityContextHolder.getContext().setAuthentication(auth);
            }
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            logger.error("JWT authentication failed for request {}: {}", request.getRequestURI(), ex.getMessage(), ex);
            TenantContext.clear();
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Unauthorized\",\"message\":\"Invalid or expired token\"}");
        } finally {
            TenantContext.clear();
        }
    }

    private String resolveToken(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (!StringUtils.hasText(bearer)) return null;
        if (!bearer.startsWith("Bearer ")) return null;
        return bearer.substring(7);
    }
}
