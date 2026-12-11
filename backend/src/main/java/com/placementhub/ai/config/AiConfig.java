package com.placementhub.ai.config;

import com.placementhub.ai.service.ExtractionValidator;
import java.time.ZoneId;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class AiConfig {

    @Bean
    ExtractionValidator extractionValidator(AiProperties properties) {
        return new ExtractionValidator(ZoneId.of(properties.assumedTimezone()));
    }
}
