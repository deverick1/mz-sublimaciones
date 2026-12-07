package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.config.TimeConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class TimeConfigurationTest {

    @Test
    @DisplayName("Configura el Clock de la aplicación en zona horaria America/Argentina/Buenos_Aires")
    void shouldProvideBuenosAiresClock_whenApplicationClockBeanCreated() {
        // ARRANGE
        TimeConfiguration configuration = new TimeConfiguration();

        // ACT
        Clock clock = configuration.applicationClock();

        // ASSERT
        assertNotNull(clock);
        assertEquals(ZoneId.of("America/Argentina/Buenos_Aires"), clock.getZone());
    }
}
