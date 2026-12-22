package com.trishank.assettracker.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Services read the current time from a Clock bean instead of calling LocalDate.now()
 * directly, so unit tests can use a fixed clock and get repeatable results.
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
