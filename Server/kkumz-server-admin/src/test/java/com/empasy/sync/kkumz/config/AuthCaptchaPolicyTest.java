package com.empasy.sync.kkumz.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Kkumz AuthCaptchaPolicy Tests")
class AuthCaptchaPolicyTest {

    @Test
    @DisplayName("기본값 true, local/dev 프로파일 false 허용, prod 프로파일 false 강제 오버라이드(true) 검증")
    void resolvesCaptchaPolicyByProfileAndProperty() {
        AuthCaptchaPolicy defaultPolicy = new AuthCaptchaPolicy(new MockEnvironment());
        assertTrue(defaultPolicy.isCaptchaEnabled());

        MockEnvironment localEnv = new MockEnvironment().withProperty(AuthCaptchaPolicy.PROPERTY_KEY, "false");
        localEnv.setActiveProfiles("local");
        assertFalse(new AuthCaptchaPolicy(localEnv).isCaptchaEnabled());

        MockEnvironment devEnv = new MockEnvironment().withProperty(AuthCaptchaPolicy.PROPERTY_KEY, "false");
        devEnv.setActiveProfiles("dev");
        assertFalse(new AuthCaptchaPolicy(devEnv).isCaptchaEnabled());

        MockEnvironment prodEnv = new MockEnvironment().withProperty(AuthCaptchaPolicy.PROPERTY_KEY, "false");
        prodEnv.setActiveProfiles("prod");
        AuthCaptchaPolicy prodPolicy = new AuthCaptchaPolicy(prodEnv);
        assertTrue(prodPolicy.isProdProfileActive());
        assertTrue(prodPolicy.isCaptchaEnabled());
    }
}
