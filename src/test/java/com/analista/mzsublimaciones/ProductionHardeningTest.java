package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test suite verifying HTTP security headers, production health endpoint,
 * logout Clear-Site-Data, hardened prod properties, and accessible/responsive admin UI hooks
 * following ATDD and AAA pattern. Covers CA-01 to CA-04 of [M09].
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductionHardeningTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CA-01: GET /api/publico/health responde 200 UP con metadatos v3.1 de forma anónima")
    void shouldExposeHealthEndpointWithUpStatus_whenRequestedAnonymously() throws Exception {
        // ARRANGE
        var request = get("/api/publico/health");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("mz-sublimaciones"))
                .andExpect(jsonPath("$.version").value("3.1"))
                .andExpect(jsonPath("$.timestamp").value(not(blankOrNullString())));
    }

    @Test
    @DisplayName("CA-01: Respuestas incluyen cabeceras HTTP defensivas contra XSS, clickjacking y MIME sniffing")
    void shouldIncludeHardenedSecurityHeaders_whenServingPublicPagesAndApis() throws Exception {
        // ARRANGE
        var homeRequest = get("/");
        var healthRequest = get("/api/publico/health");

        // ACT
        ResultActions homeResult = mockMvc.perform(homeRequest);
        ResultActions healthResult = mockMvc.perform(healthRequest);

        // ASSERT
        homeResult.andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Permissions-Policy",
                        allOf(containsString("camera=()"), containsString("geolocation=()"), containsString("microphone=()"))))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin-allow-popups"));

        healthResult.andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }

    @Test
    @DisplayName("CA-01: POST /api/auth/logout limpia cookies, storage y cache con Clear-Site-Data")
    void shouldSendClearSiteDataAndExpireCookie_whenLogoutEndpointCalled() throws Exception {
        // ARRANGE
        var request = post("/api/auth/logout");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("MZ_AUTH_TOKEN="),
                        containsString("Max-Age=0"),
                        containsString("HttpOnly")
                )))
                .andExpect(header().string("Clear-Site-Data", allOf(
                        containsString("\"cookies\""),
                        containsString("\"storage\""),
                        containsString("\"cache\"")
                )));
    }

    @Test
    @DisplayName("CA-02: Perfil prod endurecido sin stacktraces expuestos y sin secretos literales en properties")
    void shouldEnforceProductionProfileHardeningAndNoHardcodedSecrets_whenInspectingProperties() throws Exception {
        // ARRANGE
        String baseProps = Files.readString(Path.of("src/main/resources/application.properties"));
        String prodProps = Files.readString(Path.of("src/main/resources/application-prod.properties"));
        Pattern mpSecretPattern = Pattern.compile("APP_USR-|TEST-[0-9]{4,}");

        // ACT & ASSERT
        assertTrue(prodProps.contains("spring.jpa.hibernate.ddl-auto=validate"));
        assertTrue(prodProps.contains("app.security.cookie-secure=${AUTH_COOKIE_SECURE:true}"));
        assertTrue(prodProps.contains("app.storage.provider=${STORAGE_PROVIDER:s3}"));
        assertTrue(prodProps.contains("app.mail.enabled=${MAIL_ENABLED:true}"));
        assertTrue(prodProps.contains("server.error.include-stacktrace=never"));
        assertTrue(prodProps.contains("server.error.include-exception=false"));
        assertTrue(prodProps.contains("server.error.include-binding-errors=never"));
        assertTrue(prodProps.contains("server.forward-headers-strategy=framework"));

        assertFalse(baseProps.contains("jwt.secret="), "application.properties no debe contener jwt.secret literal");
        assertFalse(mpSecretPattern.matcher(baseProps).find());
        assertFalse(mpSecretPattern.matcher(prodProps).find());
    }

    @Test
    @DisplayName("CA-03/CA-04: Panel /admin renderiza navegación responsive accesible, tablas con region y secciones activas")
    void shouldRenderAccessibleResponsiveAdminPanelWithActiveSections_whenAdminRouteRequested() throws Exception {
        // ARRANGE
        var request = get("/admin");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("skip-link"),
                        containsString("id=\"adminMainContent\""),
                        containsString("id=\"adminSidebar\""),
                        containsString("id=\"adminSidebarToggle\""),
                        containsString("aria-controls=\"adminSidebar\""),
                        containsString("id=\"adminThemeToggle\""),
                        containsString("<button type=\"button\" class=\"nav-item\""),
                        containsString("role=\"region\""),
                        containsString("tabindex=\"0\""),
                        containsString("data-view=\"pedidos\""),
                        containsString("data-view=\"stock\""),
                        containsString("data-view=\"packs\""),
                        containsString("data-view=\"tarifas\""),
                        containsString("data-view=\"calculadora\""),
                        containsString("data-view=\"clientes\""),
                        containsString("data-view=\"pagos\""),
                        not(containsString("data-view=\"reportes\""))
                )));
    }
}
