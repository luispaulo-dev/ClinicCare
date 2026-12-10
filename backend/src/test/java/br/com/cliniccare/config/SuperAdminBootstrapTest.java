package br.com.cliniccare.config;

import br.com.cliniccare.domain.AppUser;
import br.com.cliniccare.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SuperAdminBootstrapTest {
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final SuperAdminBootstrap bootstrap = new SuperAdminBootstrap();

    private CommandLineRunner runner(String email, String password, String name) {
        return bootstrap.bootstrapSuperAdmin(users, encoder, email, password, name);
    }

    @Test
    void criaSuperAdminAtivoComEmailNormalizadoESenhaHash() throws Exception {
        when(users.findByEmailIgnoreCase("admin@cliniccare.demo")).thenReturn(Optional.empty());
        when(encoder.encode("Senha-Super-Admin-2026!")).thenReturn("{bcrypt}hash-seguro");

        runner("  ADMIN@ClinicCare.Demo  ", "Senha-Super-Admin-2026!", "  Admin local  ").run();

        var captor = org.mockito.ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(captor.capture());
        AppUser created = captor.getValue();
        assertEquals("admin@cliniccare.demo", created.getEmail());
        assertEquals("Admin local", created.getFullName());
        assertEquals("SUPER_ADMIN", created.getRole());
        assertTrue(created.isActive());
        assertNull(created.getTenantId());
        assertEquals("{bcrypt}hash-seguro", created.getPasswordHash());
        verify(encoder).encode("Senha-Super-Admin-2026!");
    }

    @Test
    void naoCriaContaQuandoEmailOuSenhaNaoForamConfigurados() throws Exception {
        runner("", "Senha-Super-Admin-2026!", "Admin").run();
        runner("admin@cliniccare.demo", "curta", "Admin").run();
        runner(null, null, null).run();

        verifyNoInteractions(users, encoder);
    }

    @Test
    void naoSobrescreveUmaContaExistente() throws Exception {
        AppUser existing = new AppUser();
        existing.setEmail("admin@cliniccare.demo");
        existing.setRole("CLINIC_OWNER");
        when(users.findByEmailIgnoreCase("admin@cliniccare.demo")).thenReturn(Optional.of(existing));

        runner("admin@cliniccare.demo", "Senha-Super-Admin-2026!", "Outro nome").run();

        verify(users, never()).save(any(AppUser.class));
        verifyNoInteractions(encoder);
        assertEquals("CLINIC_OWNER", existing.getRole());
    }

    @Test
    void usaNomePadraoQuandoConfiguracaoVemVazia() throws Exception {
        when(users.findByEmailIgnoreCase("admin@cliniccare.demo")).thenReturn(Optional.empty());
        when(encoder.encode(any())).thenReturn("hash");

        runner("admin@cliniccare.demo", "Senha-Super-Admin-2026!", " ").run();

        var captor = org.mockito.ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(captor.capture());
        assertEquals("Administrador da plataforma", captor.getValue().getFullName());
    }
}
