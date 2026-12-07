package com.analista.mzsublimaciones.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfiguration {

    public static final ZoneId ZONA_BUENOS_AIRES = ZoneId.of("America/Argentina/Buenos_Aires");

    @Bean
    public Clock applicationClock() {
        return Clock.system(ZONA_BUENOS_AIRES);
    }
}
