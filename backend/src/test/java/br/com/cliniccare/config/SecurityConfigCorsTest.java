package br.com.cliniccare.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigCorsTest {
    @Test
    void permiteSomenteOrigemConfiguradaSemLocalhostFixoNemWildcard() {
        CorsConfigurationSource source = new SecurityConfig().corsConfigurationSource("https://cliniccare.local");
        assertEquals("https://cliniccare.local", resolve(source, "https://cliniccare.local").getAllowedOrigins().get(0));
        assertEquals(1, resolve(source, "https://cliniccare.local").getAllowedOrigins().size());
        assertNull(resolve(source, "http://localhost:5174").checkOrigin("http://localhost:5174"));
        assertNull(resolve(source, "http://127.0.0.1:5174").checkOrigin("http://127.0.0.1:5174"));
        assertNull(resolve(source, "https://untrusted.example").checkOrigin("https://untrusted.example"));
    }

    @Test
    void restringeMetodosECabecalhosEHabilitaCredenciaisSomenteParaOrigemConfigurada() {
        CorsConfiguration config = resolve(new SecurityConfig().corsConfigurationSource("http://localhost:5174"), "http://localhost:5174");
        assertTrue(config.getAllowedMethods().contains("GET"));
        assertTrue(config.getAllowedMethods().contains("POST"));
        assertTrue(config.getAllowedMethods().contains("DELETE"));
        assertTrue(config.getAllowedHeaders().contains("Authorization"));
        // Cookie HttpOnly de refresh exige credenciais, mas só para a origem configurada.
        assertTrue(config.getAllowCredentials());
        assertTrue(config.getAllowedHeaders().contains("X-ClinicCare-Client"));
    }

    private CorsConfiguration resolve(CorsConfigurationSource source, String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/test");
        request.addHeader("Origin", origin);
        request.addHeader("Access-Control-Request-Method", "GET");
        return source.getCorsConfiguration(request);
    }
}
