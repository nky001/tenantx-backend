package com.example.tenant.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Component
public class TokenProvider {

    private final Key key;
    private final long accessTokenSeconds;
    private final long refreshTokenSeconds;

    public TokenProvider(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-token-expiration-seconds}") long accessTokenSeconds,
            @Value("${app.jwt.refresh-token-expiration-seconds}") long refreshTokenSeconds
    ){
        this.key = Keys.hmacShaKeyFor(secret.getBytes());
        this.accessTokenSeconds = accessTokenSeconds;
        this.refreshTokenSeconds = refreshTokenSeconds;
    }

    public String createAccessToken(UUID userId, UUID organizationId, String role){
        Instant now = Instant.now();
        JwtBuilder builder = Jwts.builder()
                .setSubject(userId.toString())
                .claim("role", role)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(accessTokenSeconds)))
                .signWith(key, SignatureAlgorithm.HS256);
        
        if (organizationId != null) {
            builder.claim("org", organizationId.toString());
        }
        
        return builder.compact();
    }

    public String createRefreshToken(UUID userId){
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(userId.toString())
                .claim("typ", "refresh")
                .setId(UUID.randomUUID().toString())
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(refreshTokenSeconds)))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public Jws<Claims> validateAndParse(String token){
        try {
            return Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token);
        } catch (JwtException e){
            throw new RuntimeException("Invalid JWT token", e);
        }
    }
}
