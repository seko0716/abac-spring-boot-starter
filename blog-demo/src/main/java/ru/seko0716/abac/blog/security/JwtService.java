package ru.seko0716.abac.blog.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

/**
 * Issues and reads the bearer tokens of the blog. The token carries the username and the roles.
 */
@Service
public class JwtService {

    private static final String ISSUER = "blog-demo";
    private final SecretKey key;
    private final JwtParser parser;

    public JwtService(@Value("${jwt.sign-key}") String signKeyBase64) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(signKeyBase64));
        this.parser = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).build();
    }

    public String issue(String username, List<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder()
            .issuer(ISSUER)
            .subject(username)
            .claim("roles", roles)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(1, ChronoUnit.HOURS)))
            .signWith(key)
            .compact();
    }

    /**
     * @return the username and roles of a valid token
     * @throws io.jsonwebtoken.JwtException if the token is invalid or expired
     */
    public Authenticated parse(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();
        @SuppressWarnings("unchecked")
        List<String> roles = claims.get("roles", List.class);
        return new Authenticated(claims.getSubject(), roles);
    }

    public record Authenticated(String username, List<String> roles) {
    }
}
