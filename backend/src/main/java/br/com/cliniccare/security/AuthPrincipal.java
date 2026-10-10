package br.com.cliniccare.security;
import java.util.UUID;
public record AuthPrincipal(UUID userId, UUID tenantId, String email, String role, String fullName, UUID patientId) {}
