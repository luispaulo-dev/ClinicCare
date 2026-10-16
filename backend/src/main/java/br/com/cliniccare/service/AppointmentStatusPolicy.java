package br.com.cliniccare.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Set;

/** Regras centrais de transição de status de atendimento, compartilhadas pelo controller e pelos testes. */
@Component
public class AppointmentStatusPolicy {
    private static final Set<String> VALID_STATUSES = Set.of(
        "SCHEDULED", "CONFIRMED", "IN_PROGRESS", "COMPLETED", "CANCELED",
        "CANCELED_BY_PROFESSIONAL", "NO_SHOW", "NO_SHOW_NOTICE"
    );
    private static final Set<String> TIME_GATED_STATUSES = Set.of(
        "IN_PROGRESS", "COMPLETED", "NO_SHOW", "NO_SHOW_NOTICE"
    );

    public void validate(String requestedStatus, String currentStatus, String role,
                         Instant appointmentStartsAt, Instant now) {
        if (requestedStatus == null || !VALID_STATUSES.contains(requestedStatus)) {
            throw new IllegalArgumentException("Status de agendamento inválido.");
        }
        if ("THERAPIST".equals(role)
            && !Set.of("IN_PROGRESS", "COMPLETED", "CANCELED_BY_PROFESSIONAL").contains(requestedStatus)) {
            throw new AccessDeniedException(
                "Como profissional, você só pode iniciar, concluir ou cancelar seus próprios atendimentos."
            );
        }
        if (!Set.of("CLINIC_OWNER", "RECEPTIONIST", "THERAPIST").contains(role)) {
            throw new AccessDeniedException("Seu perfil não pode alterar o status dos atendimentos.");
        }
        if (TIME_GATED_STATUSES.contains(requestedStatus) && now.isBefore(appointmentStartsAt)) {
            throw new IllegalArgumentException(
                "Este atendimento ainda não começou. Só é possível iniciar, concluir ou registrar falta a partir do horário marcado para a chegada do paciente."
            );
        }
        if (Set.of("CANCELED", "CANCELED_BY_PROFESSIONAL").contains(currentStatus)) {
            throw new IllegalArgumentException("Um atendimento cancelado não pode receber novas alterações de situação.");
        }
        if ("COMPLETED".equals(currentStatus) && !"COMPLETED".equals(requestedStatus)) {
            throw new IllegalArgumentException("Um atendimento concluído não pode voltar para outro status.");
        }
    }
}
