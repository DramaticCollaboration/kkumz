package com.empasy.sync.kkumz.system;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kkumz 로그인 CAPTCHA 발급·검증 및 5회 로그인 실패 잠금 관리 서비스.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkumzCaptchaService {

    private static final String CAPTCHA_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final String REDIS_CAPTCHA_PREFIX = "kkumz:auth:captcha:";
    private static final String REDIS_LOGIN_FAIL_PREFIX = "kkumz:auth:login_fail:";
    private static final Duration CAPTCHA_TTL = Duration.ofMinutes(5);
    private static final Duration LOCKOUT_TTL = Duration.ofMinutes(10);
    private static final int MAX_LOGIN_FAILURES = 5;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final Optional<StringRedisTemplate> stringRedisTemplate;

    private final ConcurrentHashMap<String, ExpiringEntry> fallbackCaptchaStore = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ExpiringCounter> fallbackFailStore = new ConcurrentHashMap<>();

    public String generateCaptchaImage(String checkKey) {
        if (checkKey == null || checkKey.isBlank()) {
            throw new IllegalArgumentException("보안문자 키가 비어 있습니다.");
        }
        String code = randomCode(4);
        storeCaptcha(checkKey.trim(), code.toLowerCase(Locale.ROOT));
        return renderBase64Png(code);
    }

    public boolean verifyAndConsumeCaptcha(String checkKey, String inputCode) {
        if (checkKey == null || checkKey.isBlank() || inputCode == null || inputCode.isBlank()) {
            return false;
        }
        String trimmedKey = checkKey.trim();
        String expected = readAndRemoveCaptcha(trimmedKey);
        return expected != null && expected.equalsIgnoreCase(inputCode.trim());
    }

    public boolean isLoginLocked(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        String key = REDIS_LOGIN_FAIL_PREFIX + username.trim().toLowerCase(Locale.ROOT);
        if (stringRedisTemplate.isPresent()) {
            try {
                String raw = stringRedisTemplate.get().opsForValue().get(key);
                return raw != null && Integer.parseInt(raw) >= MAX_LOGIN_FAILURES;
            } catch (Exception e) {
                log.debug("Redis lockout lookup fallback for user={}: {}", username, e.getMessage());
            }
        }
        ExpiringCounter counter = fallbackFailStore.get(key);
        if (counter == null || counter.expiresAtMillis() < System.currentTimeMillis()) {
            fallbackFailStore.remove(key);
            return false;
        }
        return counter.count() >= MAX_LOGIN_FAILURES;
    }

    public void recordLoginFailure(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        String key = REDIS_LOGIN_FAIL_PREFIX + username.trim().toLowerCase(Locale.ROOT);
        if (stringRedisTemplate.isPresent()) {
            try {
                Long val = stringRedisTemplate.get().opsForValue().increment(key);
                if (val != null && val == 1L) {
                    stringRedisTemplate.get().expire(key, LOCKOUT_TTL);
                }
                return;
            } catch (Exception e) {
                log.debug("Redis lockout increment fallback for user={}: {}", username, e.getMessage());
            }
        }
        long now = System.currentTimeMillis();
        fallbackFailStore.compute(key, (k, prev) -> {
            if (prev == null || prev.expiresAtMillis() < now) {
                return new ExpiringCounter(1, now + LOCKOUT_TTL.toMillis());
            }
            return new ExpiringCounter(prev.count() + 1, now + LOCKOUT_TTL.toMillis());
        });
    }

    public void clearLoginFailures(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        String key = REDIS_LOGIN_FAIL_PREFIX + username.trim().toLowerCase(Locale.ROOT);
        if (stringRedisTemplate.isPresent()) {
            try {
                stringRedisTemplate.get().delete(key);
            } catch (Exception e) {
                log.debug("Redis lockout clear fallback for user={}: {}", username, e.getMessage());
            }
        }
        fallbackFailStore.remove(key);
    }

    private void storeCaptcha(String checkKey, String normalizedCode) {
        String key = REDIS_CAPTCHA_PREFIX + checkKey;
        if (stringRedisTemplate.isPresent()) {
            try {
                stringRedisTemplate.get().opsForValue().set(key, normalizedCode, CAPTCHA_TTL);
                return;
            } catch (Exception e) {
                log.debug("Redis captcha store fallback for key={}: {}", checkKey, e.getMessage());
            }
        }
        fallbackCaptchaStore.put(key, new ExpiringEntry(normalizedCode, System.currentTimeMillis() + CAPTCHA_TTL.toMillis()));
    }

    private String readAndRemoveCaptcha(String checkKey) {
        String key = REDIS_CAPTCHA_PREFIX + checkKey;
        if (stringRedisTemplate.isPresent()) {
            try {
                String stored = stringRedisTemplate.get().opsForValue().get(key);
                if (stored != null) {
                    stringRedisTemplate.get().delete(key);
                    return stored;
                }
            } catch (Exception e) {
                log.debug("Redis captcha verify fallback for key={}: {}", checkKey, e.getMessage());
            }
        }
        ExpiringEntry entry = fallbackCaptchaStore.remove(key);
        if (entry == null || entry.expiresAtMillis() < System.currentTimeMillis()) {
            return null;
        }
        return entry.value();
    }

    private String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CAPTCHA_CHARS.charAt(SECURE_RANDOM.nextInt(CAPTCHA_CHARS.length())));
        }
        return sb.toString();
    }

    private String renderBase64Png(String code) {
        int width = 112;
        int height = 40;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(248, 250, 252));
            g.fillRect(0, 0, width, height);
            for (int i = 0; i < 6; i++) {
                g.setColor(new Color(180 + SECURE_RANDOM.nextInt(50), 190 + SECURE_RANDOM.nextInt(50), 205 + SECURE_RANDOM.nextInt(40)));
                g.drawLine(SECURE_RANDOM.nextInt(width), SECURE_RANDOM.nextInt(height),
                        SECURE_RANDOM.nextInt(width), SECURE_RANDOM.nextInt(height));
            }
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
            for (int i = 0; i < code.length(); i++) {
                g.setColor(new Color(30 + SECURE_RANDOM.nextInt(60), 41 + SECURE_RANDOM.nextInt(60), 59 + SECURE_RANDOM.nextInt(80)));
                int x = 14 + i * 22;
                int y = 27 + (SECURE_RANDOM.nextInt(7) - 3);
                g.drawString(String.valueOf(code.charAt(i)), x, y);
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", baos);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("보안문자 이미지 생성에 실패했습니다.", e);
        }
    }

    private record ExpiringEntry(String value, long expiresAtMillis) {}

    private record ExpiringCounter(int count, long expiresAtMillis) {}
}
