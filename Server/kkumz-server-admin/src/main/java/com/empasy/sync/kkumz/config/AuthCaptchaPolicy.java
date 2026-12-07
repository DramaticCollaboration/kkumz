package com.empasy.sync.kkumz.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * 로그인 CAPTCHA 검증 활성화 정책 컴포넌트.
 * <p>기본값은 {@code true}이며, {@code prod} 프로파일이 활성화된 경우
 * 환경변수 값과 무관하게 무조건 CAPTCHA 검증을 강제({@code true})합니다.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthCaptchaPolicy {

    public static final String PROPERTY_KEY = "sync.auth.captcha-enabled";

    private final Environment environment;

    public boolean isProdProfileActive() {
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> "prod".equalsIgnoreCase(profile));
    }

    public boolean isCaptchaEnabled() {
        Boolean configured = environment.getProperty(PROPERTY_KEY, Boolean.class, Boolean.TRUE);
        if (isProdProfileActive()) {
            if (Boolean.FALSE.equals(configured)) {
                log.warn("Property {}=false is overridden to true because the prod profile is active", PROPERTY_KEY);
            }
            return true;
        }
        return !Boolean.FALSE.equals(configured);
    }
}
