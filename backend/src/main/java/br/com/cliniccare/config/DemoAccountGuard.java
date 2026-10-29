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
            @Value("${app.demo.seed.enabled:false}") boolean demoSeedEnabled) {
        return args -> {
            if (demoSeedEnabled) {
                log.warn("Contas e dados fictícios habilitados: ambiente de demonstração local; não exponha este ambiente.");
                return;
            }
            byte[] random = new byte[48]; new SecureRandom().nextBytes(random);
            String inaccessibleHash = encoder.encode(HexFormat.of().formatHex(random));
            int disabled = jdbc.update("UPDATE app_users SET active=FALSE, password_hash=?, must_change_password=TRUE WHERE lower(email) LIKE '%@cliniccare.demo' OR lower(email) LIKE '%@teste.demo'", inaccessibleHash);
            if (disabled > 0) log.warn("{} contas seed de demonstração foram desativadas. Use apenas em ambiente isolado para demonstração.", disabled);
        };
    }
}
