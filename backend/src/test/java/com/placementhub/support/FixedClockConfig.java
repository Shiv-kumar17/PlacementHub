package com.placementhub.support;

import java.time.Clock;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Pins "now" to {@link EmailFixtures#RECEIVED} (9 Dec 2026) for tests whose fixtures contain
 * dates. Without it, deadlines in the fixtures would drift into the validator's "implausibly
 * old" range as real time passes and the tests would start failing on their own.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FixedClockConfig {

    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(EmailFixtures.RECEIVED, ZoneOffset.UTC);
    }
}
