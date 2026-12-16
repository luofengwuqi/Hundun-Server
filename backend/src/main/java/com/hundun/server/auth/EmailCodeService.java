package com.hundun.server.auth;

import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.RateLimiter;
import com.hundun.server.common.RedisKeys;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.user.User;
import com.hundun.server.user.UserMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * 邮箱验证码：Redis 存 6 位码，TTL 5 分钟（IMPLEMENTATION §3）。
 * 发码限流 3 次/60 秒（IP + 邮箱双维度）；SMTP 未开返回 503「暂未开启」。
 */
@Service
public class EmailCodeService {

    static final Duration CODE_TTL = Duration.ofMinutes(5);
    static final int SEND_LIMIT = 3;
    static final int SEND_WINDOW_SECONDS = 60;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DefaultRedisScript<Long> VERIFY_AND_CONSUME_SCRIPT = new DefaultRedisScript<>(
            "local stored = redis.call('GET', KEYS[1]); "
                    + "if not stored or stored ~= ARGV[1] then return 0 end; "
                    + "redis.call('DEL', KEYS[1]); "
                    + "return 1;",
            Long.class);

    private final StringRedisTemplate redis;
    private final MailService mailService;
    private final RateLimiter rateLimiter;
    private final UserMapper userMapper;

    public EmailCodeService(StringRedisTemplate redis,
                            MailService mailService,
                            RateLimiter rateLimiter,
                            UserMapper userMapper) {
        this.redis = redis;
        this.mailService = mailService;
        this.rateLimiter = rateLimiter;
        this.userMapper = userMapper;
    }

    public void sendCode(String email, String clientIp) {
        if (!mailService.isEnabled()) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "验证码登录暂未开启");
        }
        String normalizedEmail = normalize(email);

        if (!rateLimiter.tryAcquire(RedisKeys.rateLimit("email-code", "ip", clientIp), SEND_LIMIT, SEND_WINDOW_SECONDS)
                || !rateLimiter.tryAcquire(RedisKeys.rateLimit("email-code", "email", normalizedEmail), SEND_LIMIT, SEND_WINDOW_SECONDS)) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "发送太频繁，请稍后再试");
        }

        if (userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getEmail, normalizedEmail)) == 0) {
            return;
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        redis.opsForValue().set(RedisKeys.emailCode(normalizedEmail), code, CODE_TTL);
        mailService.send(normalizedEmail, "Hundun Server 登录验证码",
                "你的登录验证码是 " + code + "，5 分钟内有效。请勿转发给他人。");
    }

    /** 校验并消费验证码；错误或过期都拒绝（401）。 */
    public void verifyCode(String email, String code) {
        String normalizedEmail = normalize(email);
        String key = RedisKeys.emailCode(normalizedEmail);
        String provided = code == null ? "" : code.trim();
        String stored = redis.opsForValue().get(key);
        if (stored == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "验证码已过期，请重新获取");
        }
        if (!MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "验证码错误");
        }
        Long result = redis.execute(VERIFY_AND_CONSUME_SCRIPT, List.of(key), stored);
        if (!Long.valueOf(1).equals(result)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "验证码已过期，请重新获取");
        }
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
