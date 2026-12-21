package br.com.cliniccare.service;

import br.com.cliniccare.domain.AppUser;
import br.com.cliniccare.domain.AuthEmailToken;
import br.com.cliniccare.domain.Plan;
import br.com.cliniccare.domain.Tenant;
import br.com.cliniccare.dto.AuthDtos.LoginRequest;
import br.com.cliniccare.dto.AuthDtos.RegisterRequest;
import br.com.cliniccare.repository.AppUserRepository;
import br.com.cliniccare.repository.AuthEmailTokenRepository;
import br.com.cliniccare.repository.PatientPortalLinkCodeRepository;
import br.com.cliniccare.repository.PatientPortalMembershipRepository;
import br.com.cliniccare.repository.PatientRepository;
import br.com.cliniccare.repository.PlanRepository;
import br.com.cliniccare.repository.RefreshTokenRepository;
import br.com.cliniccare.repository.SubscriptionRepository;
import br.com.cliniccare.repository.TeamInvitationRepository;
import br.com.cliniccare.repository.TenantRepository;
import br.com.cliniccare.security.JwtService;
import br.com.cliniccare.tenant.TenantScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Confirmação de e-mail: token guardado só como hash, uso único, sem enumeração. */
class AuthServiceEmailConfirmationTest {
    private TenantRepository tenants;
    private AppUserRepository users;
    private PlanRepository plans;
    private AuthEmailTokenRepository emailTokens;
    private PasswordEncoder encoder;
    private JwtService jwt;
    private AuthService service;

    @BeforeEach
    void setup() {
        tenants = mock(TenantRepository.class);
        users = mock(AppUserRepository.class);
        plans = mock(PlanRepository.class);
        emailTokens = mock(AuthEmailTokenRepository.class);
        encoder = mock(PasswordEncoder.class);
        jwt = mock(JwtService.class);
        when(encoder.encode(anyString())).thenReturn("hash-da-senha");
        when(encoder.matches(anyString(), anyString())).thenReturn(true);
        service = new AuthService(tenants, users, plans, mock(SubscriptionRepository.class),
            mock(RefreshTokenRepository.class), mock(PatientRepository.class), mock(ConsentService.class),
            mock(PatientPortalMembershipRepository.class), mock(TeamInvitationRepository.class),
            mock(TenantPlanService.class), mock(PatientPortalLinkCodeRepository.class), emailTokens,
            encoder, jwt, mock(TenantScope.class), 14, "http://localhost:5174");
    }

    private static void setId(Object entity, UUID id) {
        Class<?> type = entity.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField("id");
                field.setAccessible(true);
                field.set(entity, id);
                return;
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException(new NoSuchFieldException("id"));
    }

    private AppUser user(boolean verified) {
        AppUser user = new AppUser();
        setId(user, UUID.randomUUID());
        user.setFullName("Maria Teste");
        user.setEmail("maria@clinica.test");
        user.setPasswordHash("hash-da-senha");
        user.setRole("CLINIC_OWNER");
        user.setActive(true);
        if (verified) user.setEmailVerifiedAt(Instant.now());
        return user;
    }

    private AuthEmailToken tokenRow(AppUser user) {
        AuthEmailToken token = new AuthEmailToken();
        setId(token, UUID.randomUUID());
        token.setUserId(user.getId());
        token.setPurpose(AuthEmailToken.EMAIL_CONFIRMATION);
        token.setTokenHash("hash");
        token.setExpiresAt(Instant.now().plus(Duration.ofHours(1)));
        return token;
    }

    @Test
    void cadastroDeClinicaExigeConfirmacaoEGuardaSoOHashDoToken() {
        Plan plan = new Plan();
        setId(plan, UUID.randomUUID());
        when(plans.findByCodeAndActiveTrue("CLINICA")).thenReturn(Optional.of(plan));
        when(users.findByEmailIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(tenants.saveAndFlush(any(Tenant.class))).thenAnswer(inv -> {
            Tenant tenant = inv.getArgument(0);
            setId(tenant, UUID.randomUUID());
            return tenant;
        });
        when(users.saveAndFlush(any(AppUser.class))).thenAnswer(inv -> {
            AppUser created = inv.getArgument(0);
            setId(created, UUID.randomUUID());
            return created;
        });

        var result = service.register(new RegisterRequest("Clínica Teste", "Maria Teste",
            "maria@clinica.test", "SenhaForte#2026", null, "OWNER", null, null, null, null,
            "TEAM", null, null, null, null, true), "127.0.0.1");

        assertEquals("PENDING_EMAIL_CONFIRMATION", result.status());
        assertNull(result.auth(), "sem sessão antes de confirmar o e-mail");
        ArgumentCaptor<AuthEmailToken> saved = ArgumentCaptor.forClass(AuthEmailToken.class);
        verify(emailTokens).save(saved.capture());
        assertEquals(AuthEmailToken.EMAIL_CONFIRMATION, saved.getValue().getPurpose());
        assertTrue(saved.getValue().getTokenHash().matches("[0-9a-f]{64}"), "banco guarda só o hash SHA-256");
        assertTrue(saved.getValue().getExpiresAt().isAfter(Instant.now().plus(Duration.ofHours(23))));
        assertTrue(saved.getValue().getExpiresAt().isBefore(Instant.now().plus(Duration.ofHours(25))));
    }

    @Test
    void loginBloqueadoAteConfirmarEmail() {
        AppUser pending = user(false);
        when(users.findByEmailIgnoreCase(pending.getEmail())).thenReturn(Optional.of(pending));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.login(new LoginRequest(pending.getEmail(), "SenhaForte#2026"), "127.0.0.1"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Confirme seu e-mail"));
    }

    @Test
    void confirmarEmailLiberaLogin() {
        AppUser pending = user(false);
        when(emailTokens.findByTokenHash(anyString())).thenReturn(Optional.of(tokenRow(pending)));
        when(emailTokens.consumeIfValid(anyString(), eq(AuthEmailToken.EMAIL_CONFIRMATION), any())).thenReturn(1);
        when(users.findById(pending.getId())).thenReturn(Optional.of(pending));

        service.confirmEmail("token-do-link", "127.0.0.1");
        assertNotNull(pending.getEmailVerifiedAt());

        when(users.findByEmailIgnoreCase(pending.getEmail())).thenReturn(Optional.of(pending));
        when(jwt.generateAccessToken(any(), nullable(Instant.class), anyLong())).thenReturn("access");
        var auth = service.login(new LoginRequest(pending.getEmail(), "SenhaForte#2026"), "127.0.0.1");
        assertEquals("access", auth.accessToken());
    }

    @Test
    void tokenExpiradoUsadoOuInexistenteEhRejeitado() {
        AppUser pending = user(false);
        when(emailTokens.findByTokenHash(anyString())).thenReturn(Optional.of(tokenRow(pending)));
        when(emailTokens.consumeIfValid(anyString(), eq(AuthEmailToken.EMAIL_CONFIRMATION), any())).thenReturn(0);
        assertThrows(IllegalArgumentException.class, () -> service.confirmEmail("token-velho", "127.0.0.1"));
        assertNull(pending.getEmailVerifiedAt());

        when(emailTokens.findByTokenHash(anyString())).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.confirmEmail("token-inventado", "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> service.confirmEmail("  ", "127.0.0.1"));
    }

    @Test
    void reenviarConfirmacaoRespondeGenericoESoParaContaPendente() {
        when(users.findByEmailIgnoreCase("ninguem@clinica.test")).thenReturn(Optional.empty());
        String unknown = service.resendConfirmation("ninguem@clinica.test", "127.0.0.1");
        verify(emailTokens, never()).save(any());

        AppUser verified = user(true);
        when(users.findByEmailIgnoreCase(verified.getEmail())).thenReturn(Optional.of(verified));
        assertEquals(unknown, service.resendConfirmation(verified.getEmail(), "127.0.0.1"));
        verify(emailTokens, never()).save(any());

        AppUser pending = user(false);
        pending.setEmail("pendente@clinica.test");
        when(users.findByEmailIgnoreCase(pending.getEmail())).thenReturn(Optional.of(pending));
        assertEquals(unknown, service.resendConfirmation(pending.getEmail(), "127.0.0.1"),
            "mesma resposta exista ou não a conta");
        verify(emailTokens).save(any(AuthEmailToken.class));
    }
}
