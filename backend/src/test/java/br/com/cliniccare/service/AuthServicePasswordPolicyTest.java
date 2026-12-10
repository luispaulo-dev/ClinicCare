package br.com.cliniccare.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthServicePasswordPolicyTest {
    @Test void exigeMinimoDeDozeCaracteres() {
        assertThrows(IllegalArgumentException.class, () -> AuthService.validatePasswordPolicy(null));
        assertThrows(IllegalArgumentException.class, () -> AuthService.validatePasswordPolicy("curta12345"));
        assertDoesNotThrow(() -> AuthService.validatePasswordPolicy("SenhaForte#2026"));
    }

    @Test void limitaA72BytesParaNaoTruncarNoBcrypt() {
        assertDoesNotThrow(() -> AuthService.validatePasswordPolicy("a".repeat(72)));
        assertThrows(IllegalArgumentException.class, () -> AuthService.validatePasswordPolicy("a".repeat(73)));
        // Caracteres multibyte contam em bytes, não em chars.
        assertThrows(IllegalArgumentException.class, () -> AuthService.validatePasswordPolicy("ç".repeat(40)));
    }
}
