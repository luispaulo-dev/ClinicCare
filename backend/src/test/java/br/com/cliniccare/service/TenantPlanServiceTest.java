package br.com.cliniccare.service;

import br.com.cliniccare.domain.Subscription;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class TenantPlanServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    private Subscription subscription(String status, LocalDate dueDate, LocalDate trialEndsAt) {
        Subscription s = new Subscription();
        s.setStatus(status);
        s.setDueDate(dueDate);
        s.setTrialEndsAt(trialEndsAt);
        return s;
    }

    @Test void trialValidoLiberaETrialVencidoBloqueia() {
        assertTrue(TenantPlanService.subscriptionAllowsFeatures(
            subscription("TRIAL", TODAY.plusDays(3), TODAY.plusDays(3)), TODAY));
        assertFalse(TenantPlanService.subscriptionAllowsFeatures(
            subscription("TRIAL", TODAY.minusDays(1), TODAY.minusDays(1)), TODAY));
    }

    @Test void activeVencidoAlemDaCarenciaBloqueia() {
        assertTrue(TenantPlanService.subscriptionAllowsFeatures(
            subscription("ACTIVE", TODAY.minusDays(TenantPlanService.GRACE_DAYS), null), TODAY));
        assertFalse(TenantPlanService.subscriptionAllowsFeatures(
            subscription("ACTIVE", TODAY.minusDays(TenantPlanService.GRACE_DAYS + 1), null), TODAY));
    }

    @Test void pastDueECancelRequestedSeguemCarencia() {
        assertTrue(TenantPlanService.subscriptionAllowsFeatures(
            subscription("PAST_DUE", TODAY.minusDays(1), null), TODAY));
        assertFalse(TenantPlanService.subscriptionAllowsFeatures(
            subscription("PAST_DUE", TODAY.minusDays(30), null), TODAY));
        assertTrue(TenantPlanService.subscriptionAllowsFeatures(
            subscription("CANCEL_REQUESTED", TODAY.plusDays(5), null), TODAY));
        assertFalse(TenantPlanService.subscriptionAllowsFeatures(
            subscription("CANCEL_REQUESTED", TODAY.minusDays(30), null), TODAY));
    }

    @Test void semDataDeVencimentoBloqueiaFailClosed() {
        assertFalse(TenantPlanService.subscriptionAllowsFeatures(subscription("ACTIVE", null, null), TODAY));
        assertFalse(TenantPlanService.subscriptionAllowsFeatures(subscription("TRIAL", null, null), TODAY));
        assertFalse(TenantPlanService.subscriptionAllowsFeatures(subscription("CANCEL_REQUESTED", null, null), TODAY));
    }

    @Test void canceladaExpiradaSuspensaEDesconhecidaBloqueiam() {
        for (String status : new String[]{"CANCELED", "EXPIRED", "SUSPENDED", "WHATEVER"}) {
            assertFalse(TenantPlanService.subscriptionAllowsFeatures(
                subscription(status, TODAY.plusDays(30), null), TODAY), status);
        }
        assertFalse(TenantPlanService.subscriptionAllowsFeatures(null, TODAY));
    }
}
