package ru.student.lab3.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtTokens {
    private final SecretKey key;
    private final JwtParser parser;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtTokens(@Value("${jwt.secret}") String secret,
                     @Value("${jwt.access-ttl}") Duration accessTtl,
                     @Value("${jwt.refresh-ttl}") Duration refreshTtl) {
        byte[] bytes = Base64.getDecoder().decode(secret);
        if (bytes.length < 32 || accessTtl.toSeconds() < 1 || refreshTtl.toSeconds() < 1) {
            throw new IllegalArgumentException("Для JWT нужен ключ от 32 байт и положительное время жизни");
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
        this.parser = Jwts.parser().verifyWith(key).build();
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
    }

    public IssuedToken access(String username) {
        return issue(username, "access", accessTtl);
    }

    public IssuedToken refresh(String username) {
        return issue(username, "refresh", refreshTtl);
    }

    public String accessSubject(String token) {
        return verify(token, "access");
    }

    public String refreshSubject(String token) {
        return verify(token, "refresh");
    }

    private IssuedToken issue(String username, String type, Duration ttl) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expires = now.plusSeconds(ttl.toSeconds());
        String token = Jwts.builder().subject(username).id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now)).expiration(Date.from(expires)).claim("type", type)
                .signWith(key, Jwts.SIG.HS256).compact();
        return new IssuedToken(token, expires);
    }

    private String verify(String token, String type) {
        var signed = parser.parseSignedClaims(token);
        if (!"HS256".equals(signed.getHeader().getAlgorithm())) {
            throw new JwtException("Недопустимый алгоритм JWT");
        }
        var claims = signed.getPayload();
        String subject = claims.getSubject();
        String id = claims.getId();
        Date expiry = claims.getExpiration();
        if (subject == null || subject.isBlank() || id == null || id.isBlank()
                || claims.getIssuedAt() == null || expiry == null
                || !expiry.toInstant().isAfter(Instant.now()) || !type.equals(claims.get("type"))) {
            throw new JwtException("Недопустимый JWT");
        }
        return subject;
    }

    public record IssuedToken(String value, Instant expiry) {}
}
