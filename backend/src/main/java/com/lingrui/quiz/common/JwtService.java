package com.lingrui.quiz.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;

/**
 * JWT 签发与解析。
 *
 * 令牌里只放三样东西：用户 id、用户名、角色（0 普通 / 1 管理员）。
 * 不放密码、不放邮箱——JWT 只是签名不是加密，谁都能解出载荷来看。
 *
 * 密钥从 application.yml 的 quiz.jwt.secret 读；生产环境应该换成环境变量。
 */
@Component
public class JwtService {

    private final SecretKey key;
    private final long expireMillis;

    public JwtService(@Value("${quiz.jwt.secret}") String secret,
                      @Value("${quiz.jwt.expire-hours:12}") long expireHours) {
        // HS256 要求密钥至少 256 位（32 字节），太短这里直接报错，别等到运行期
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("quiz.jwt.secret 至少要 32 个字节（256 位）");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.expireMillis = expireHours * 3600_000L;
    }

    /**
     * 签发令牌。
     *
     * 除了身份，还塞一个"密码指纹"（pv）：由当前密码摘要算出来的短标签。
     * 这样改密码之后，旧令牌里的指纹就和库里的对不上，立刻失效；
     * 用户被删除时，拦截器查库查不到人，同样失效。
     * 不需要额外字段，也不需要维护黑名单。
     */
    public String issue(Long userId, String username, int role, String passwordHash) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", role)
                .claim("pv", passwordTag(passwordHash))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                .signWith(key)
                .compact();
    }

    /** 密码摘要 → 12 位短指纹；只取摘要再哈希，不泄漏任何密码信息 */
    public static String passwordTag(String passwordHash) {
        if (passwordHash == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(passwordHash.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                sb.append(String.format("%02x", digest[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** 解析令牌；签名不对、过期、格式错都会抛 JwtException */
    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    /** 解析失败返回 null，调用方不用写 try/catch */
    public Claims parseQuietly(String token) {
        try {
            return parse(token);
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
