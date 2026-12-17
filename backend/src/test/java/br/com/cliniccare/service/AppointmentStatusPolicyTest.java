package br.com.cliniccare.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

class AppointmentStatusPolicyTest {
    private final AppointmentStatusPolicy policy = new AppointmentStatusPolicy();
    private final Instant now = Instant.parse("2026-12-12T12:00:00Z");

    @Test
    void naoPermiteIniciarConcluirOuRegistrarFaltaAntesDoHorario() {
        Instant future = now.plus(2, ChronoUnit.HOURS);
        for (String status : new String[]{"IN_PROGRESS", "COMPLETED", "NO_SHOW", "NO_SHOW_NOTICE"}) {
            assertThrows(IllegalArgumentException.class,
                () -> policy.validate(status, "SCHEDULED", "CLINIC_OWNER", future, now), status);
        }
    }

    @Test
    void permiteConclusaoAposInicioParaOwnerERecepcaoETerapeuta() {
        Instant startsAt = now.minus(1, ChronoUnit.MINUTES);
        for (String role : new String[]{"CLINIC_OWNER", "RECEPTIONIST", "THERAPIST"}) {
            assertDoesNotThrow(() -> policy.validate("COMPLETED", "IN_PROGRESS", role, startsAt, now), role);
        }
    }

    @Test
    void terapeutaSoPodeIniciarConcluirOuCancelarComoProfissional() {
        Instant startsAt = now.minus(1, ChronoUnit.HOURS);
        assertDoesNotThrow(() -> policy.validate("IN_PROGRESS", "SCHEDULED", "THERAPIST", startsAt, now));
        assertDoesNotThrow(() -> policy.validate("CANCELED_BY_PROFESSIONAL", "SCHEDULED", "THERAPIST", startsAt, now));
        assertThrows(AccessDeniedException.class,
            () -> policy.validate("NO_SHOW", "SCHEDULED", "THERAPIST", startsAt, now));
        assertThrows(AccessDeniedException.class,
            () -> policy.validate("CANCELED", "SCHEDULED", "THERAPIST", startsAt, now));
    }

    @Test
    void transicoesInvalidasSaoBloqueadas() {
        // M2: falta não vira conclusão (fraude de folha) e atendimento iniciado não volta à agenda.
        Instant past = now.minus(1, ChronoUnit.HOURS);
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate("COMPLETED", "NO_SHOW", "CLINIC_OWNER", past, now));
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate("SCHEDULED", "NO_SHOW", "CLINIC_OWNER", past, now));
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate("SCHEDULED", "IN_PROGRESS", "CLINIC_OWNER", past, now));
        assertDoesNotThrow(() -> policy.validate("NO_SHOW_NOTICE", "NO_SHOW", "CLINIC_OWNER", past, now));
    }

    @Test
    void statusConcluidoOuCanceladoNaoPodeSerReaberto() {
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate("IN_PROGRESS", "COMPLETED", "CLINIC_OWNER", now.minusSeconds(60), now));
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate("SCHEDULED", "CANCELED", "CLINIC_OWNER", now.minusSeconds(60), now));
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate("SCHEDULED", "CANCELED_BY_PROFESSIONAL", "CLINIC_OWNER", now.minusSeconds(60), now));
    }

    @Test
    void limiteDoHorarioExatoPermiteInicioEConclusao() {
        assertDoesNotThrow(() -> policy.validate("IN_PROGRESS", "SCHEDULED", "CLINIC_OWNER", now, now));
        assertDoesNotThrow(() -> policy.validate("COMPLETED", "IN_PROGRESS", "RECEPTIONIST", now, now));
    }

    @Test
    void rejeitaStatusNuloETransicaoDeFaltaAntesDoHorario() {
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate(null, "SCHEDULED", "CLINIC_OWNER", now, now));
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate("NO_SHOW", "CONFIRMED", "RECEPTIONIST", now.plusSeconds(1), now));
    }

    @Test
    void statusDesconhecidoOuPerfilSemPoderDeAlteracaoSaoRejeitados() {
        assertThrows(IllegalArgumentException.class,
            () -> policy.validate("UNKNOWN", "SCHEDULED", "CLINIC_OWNER", now, now));
        assertThrows(AccessDeniedException.class,
            () -> policy.validate("COMPLETED", "IN_PROGRESS", "COORDINATOR", now.minusSeconds(60), now));
        assertThrows(AccessDeniedException.class,
            () -> policy.validate("COMPLETED", "IN_PROGRESS", "STAFF", now.minusSeconds(60), now));
    }
}
