package com.hundun.server.auth;

import com.hundun.server.common.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * JWT 签发与验签（HS256）。载荷含 id、用户名和独立 jti（IMPLEMENTATION §5）。
 * 会话是否有效由 Redis 决定，JWT 只证明「这张票是谁的、有没有被篡改」。
 */
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expirationMillis;

    public JwtUtil(AppProperties properties) {
        AppProperties.Jwt jwt = properties.getJwt();
        this.key = Keys.hmacShaKeyFor(jwt.getSecret().getBytes(StandardCharsets.UTF_8));
        this.expirationMillis = TimeUnit.HOURS.toMillis(jwt.getExpirationHours());
    }

    public String issue(long userId, String username) {
        Date now = new Date();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(username)
                .claim("id", userId)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMillis))
                .signWith(key)
                .compact();
    }

    /**
     * 验签并取出用户 id。
     *
     * @throws JwtException 签名无效或已过期
     */
    public long verifyId(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        Object id = claims.get("id");
        if (!(id instanceof Number number)) {
            throw new JwtException("token 载荷缺少 id");
        }
        return number.longValue();
    }
}
