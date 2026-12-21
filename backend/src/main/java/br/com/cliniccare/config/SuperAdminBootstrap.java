package br.com.cliniccare.config;

import br.com.cliniccare.domain.AppUser;
import br.com.cliniccare.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

/** Cria uma conta administrativa local sem alterar uma conta preexistente. */
@Configuration
public class SuperAdminBootstrap {

    @Bean
    CommandLineRunner bootstrapSuperAdmin(
            AppUserRepository users,
            PasswordEncoder encoder,
            @Value("${app.bootstrap.super-admin.email:}") String configuredEmail,
            @Value("${app.bootstrap.super-admin.password:}") String configuredPassword,
            @Value("${app.bootstrap.super-admin.name:Administrador da plataforma}") String configuredName) {
        return args -> {
            String email = configuredEmail == null
                    ? ""
                    : configuredEmail.trim().toLowerCase(Locale.ROOT);
            String password = configuredPassword == null ? "" : configuredPassword;

            // Sem credenciais válidas, a aplicação inicia normalmente sem criar usuário privilegiado.
            if (email.isBlank() || password.length() < 14) {
                return;
            }

            // Nunca reseta senha, papel ou status de uma conta que já exista.
            var existing = users.findByEmailIgnoreCase(email);
            if (existing.isPresent()) {
                if (!"SUPER_ADMIN".equals(existing.get().getRole()))
                    org.slf4j.LoggerFactory.getLogger(SuperAdminBootstrap.class)
                        .error("SUPER_ADMIN_EMAIL já pertence a uma conta comum; superadmin NÃO foi criado. Verifique possível squatting.");
                return;
            }

            String name = configuredName == null || configuredName.isBlank()
                    ? "Administrador da plataforma"
                    : configuredName.trim();

            AppUser admin = new AppUser();
            admin.setFullName(name);
            admin.setEmail(email);
            admin.setPasswordHash(encoder.encode(password));
            admin.setRole("SUPER_ADMIN");
            admin.setActive(true);
            // Conta criada pela configuração local: não passa por confirmação de e-mail.
            admin.setEmailVerifiedAt(java.time.Instant.now());
            users.save(admin);
        };
    }
}
