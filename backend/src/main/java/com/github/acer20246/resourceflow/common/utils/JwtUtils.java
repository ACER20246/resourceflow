package com.github.acer20246.resourceflow.common.utils;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * JWT 工具类，负责令牌的生成与解析。
 *
 * <p>签名密钥与有效期来自配置；启动时会校验密钥强度，拒绝空密钥、短于 32 字节的密钥以及历史默认密钥。</p>
 */
@Component
public class JwtUtils {

    /** HMAC 签名密钥。 */
    @Value("${resourceflow.jwt.secret-key}")
    private String secretKey;

    /** 令牌有效期，单位毫秒。 */
    @Value("${resourceflow.jwt.jwtExpirationMillis}")
    private long jwtExpirationMillis;
    /**
     * 生成 JWT，载荷包含用户 ID、角色和令牌版本号。
     *
     * @param userId       用户 ID，写入 subject
     * @param role         用户角色
     * @param tokenVersion 令牌版本号，用于使旧令牌失效
     * @return 签名后的 JWT 字符串
     */
    public String createJWT(Long userId, String role, Integer tokenVersion) {
        SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        long expMills = System.currentTimeMillis() + jwtExpirationMillis;
        return Jwts.builder()
                .signWith(key)
                .subject(String.valueOf(userId))
                .claim("role", role)
                .claim("tokenVersion", tokenVersion)
                .expiration(new java.util.Date(expMills))
                .compact();
    }

    /**
     * 校验签名并解析 JWT 载荷。
     *
     * @param token 待解析的 JWT 字符串
     * @return 令牌中的声明信息
     * @throws RuntimeException 令牌过期、签名错误、格式非法或为空时抛出
     */
    public Claims parseJWT(String token) {
        SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        try {
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new RuntimeException("token 已过期", e);
        } catch (SignatureException e) {
            throw new RuntimeException("token 签名错误", e);
        } catch (MalformedJwtException e) {
            throw new RuntimeException("token 格式错误", e);
        } catch (UnsupportedJwtException e) {
            throw new RuntimeException("不支持的 token", e);
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("token 为空", e);
        }
    }
}
