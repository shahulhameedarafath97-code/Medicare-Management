package com.mednexus.healthcare.security;

import com.mednexus.healthcare.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Service
public class JwtService {

    private final SecretKey key;
    private final long accessExpirationMs;

    public JwtService(AppProperties properties) {
        byte[] keyBytes = properties.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 64) {
            keyBytes = Arrays.copyOf(keyBytes, 64);
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.accessExpirationMs = properties.jwt().accessTokenExpirationMs();
    }

    public String generateAccessToken(UserPrincipal principal) {
        Instant now = Instant.now();
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", principal.getEmail());
        claims.put("fullName", principal.getFullName());
        if (principal.getHospitalId() != null) {
            claims.put("hospitalId", principal.getHospitalId().toString());
        }
        if (principal.getPatientId() != null) {
            claims.put("patientId", principal.getPatientId().toString());
        }
        claims.put("roles", principal.getRoles());
        claims.put("permissions", principal.getPermissions());

        return Jwts.builder()
                .subject(principal.getUserId().toString())
                .claims(claims)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(accessExpirationMs)))
                .signWith(key)
                .compact();
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
