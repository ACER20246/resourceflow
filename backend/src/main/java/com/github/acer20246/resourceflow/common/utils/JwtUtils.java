package com.github.acer20246.resourceflow.common.utils;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/** JWT 工具类，负责令牌的生成、解析与启动密钥校验。 */
@Component
public class JwtUtils {

    /** HMAC 签名密钥。 */
    @Value("${resourceflow.jwt.secret-key}")
    private String secretKey;

    /** 令牌有效期，单位毫秒。 */
    @Value("${resourceflow.jwt.jwtExpirationMillis}")
    private long jwtExpirationMillis;

    private static final int MIN_SECRET_BYTES = 32;
    private static final String LEGACY_DEFAULT_SECRET = "default_32byte_key_1234567890123456";

    /**
     * 在应用启动时校验 JWT 签名密钥强度。
     *
     * <p>密钥必须已配置、UTF-8 编码后至少 32 字节，且不能沿用历史默认密钥。</p>
     *
     * @throws IllegalStateException 当密钥缺失、长度不足或使用历史默认密钥时抛出
     */
    @PostConstruct
    public void validateSecret() {
        if (secretKey == null || secretKey.isBlank()
                || secretKey.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES
                || LEGACY_DEFAULT_SECRET.equals(secretKey)) {
            throw new IllegalStateException("JWT 密钥未配置、长度不足 32 字节或使用了历史默认密钥");
        }
    }
    /**
     * 生成带 HMAC 签名的 JWT。
     *
     * <p>令牌主题为用户 ID，自定义载荷包含角色和令牌版本号，过期时间由当前时间加配置有效期计算。</p>
     *
     * @param userId 用户 ID，写入令牌主题
     * @param role 用户角色，写入 {@code role} 载荷
     * @param tokenVersion 当前令牌版本，写入 {@code tokenVersion} 载荷
     * @return 紧凑序列化格式的签名 JWT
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
     * 校验 JWT 签名、有效期和格式，并解析其载荷。
     *
     * @param token 紧凑序列化格式的 JWT
     * @return 通过校验的令牌载荷
     * @throws RuntimeException 当令牌过期、签名错误、格式错误、类型不受支持或为空时抛出；
     *         异常信息区分具体失败原因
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
