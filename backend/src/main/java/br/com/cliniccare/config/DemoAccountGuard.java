package br.com.cliniccare.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.security.SecureRandom;
import java.util.HexFormat;

@Configuration
public class DemoAccountGuard {
    private static final Logger log = LoggerFactory.getLogger(DemoAccountGuard.class);

    @Bean
    ApplicationRunner guardDemoAccounts(JdbcTemplate jdbc, PasswordEncoder encoder,
            @Value("${app.demo.seed.enabled:false}") boolean demoSeedEnabled,
            @Value("${app.frontend-url:http://localhost:5174}") String frontendUrl) {
        return args -> {
            if (demoSeedEnabled) {
                String url = frontendUrl == null ? "" : frontendUrl.toLowerCase(java.util.Locale.ROOT);
                boolean local = url.contains("://localhost") || url.contains("://127.0.0.1") || url.contains("://[::1]");
                if (!local) throw new IllegalStateException("DEMO_SEED_ENABLED=true com FRONTEND_URL não-local: contas demo têm senha conhecida. Desative o seed ou use apenas localhost.");
                log.warn("Contas e dados fictícios habilitados: ambiente de demonstração local; não exponha este ambiente.");
                return;
            }
            byte[] random = new byte[48]; new SecureRandom().nextBytes(random);
            String inaccessibleHash = encoder.encode(HexFormat.of().formatHex(random));
            int disabled = jdbc.update("UPDATE app_users SET active=FALSE, password_hash=?, must_change_password=TRUE WHERE lower(email) LIKE '%@cliniccare.demo' OR lower(email) LIKE '%@teste.demo'", inaccessibleHash);
            jdbc.update("UPDATE refresh_tokens SET revoked_at=now() WHERE revoked_at IS NULL AND user_id IN (SELECT id FROM app_users WHERE lower(email) LIKE '%@cliniccare.demo' OR lower(email) LIKE '%@teste.demo')");
            jdbc.update("UPDATE app_users SET auth_version=auth_version+1 WHERE lower(email) LIKE '%@cliniccare.demo' OR lower(email) LIKE '%@teste.demo'");
            if (disabled > 0) log.warn("{} contas seed de demonstração foram desativadas. Use apenas em ambiente isolado para demonstração.", disabled);
        };
    }
}
