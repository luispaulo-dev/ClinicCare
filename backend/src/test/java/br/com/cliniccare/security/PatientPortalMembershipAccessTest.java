package br.com.cliniccare.security;

import br.com.cliniccare.repository.PatientPortalMembershipRepository;
import br.com.cliniccare.service.PatientPortalMembershipAccess;
import br.com.cliniccare.tenant.TenantScope;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatientPortalMembershipAccessTest {
    @Mock PatientPortalMembershipRepository memberships;
    @Mock TenantScope scope;
    @InjectMocks PatientPortalMembershipAccess access;

    @Test
    void acceptsOnlyTheExactUserClinicAndPatientMembership() {
        UUID userId=UUID.randomUUID(), tenantId=UUID.randomUUID(), patientId=UUID.randomUUID();
        when(memberships.existsByTenantIdAndUserIdAndPatientId(tenantId,userId,patientId)).thenReturn(true);
        assertTrue(access.isLinked(userId,tenantId,patientId));
        verify(scope).activateForUser(tenantId,userId);
    }

    @Test
    void rejectsMembershipWhenThePatientOrClinicDoesNotMatch() {
        UUID userId=UUID.randomUUID(), tenantId=UUID.randomUUID(), patientId=UUID.randomUUID();
        when(memberships.existsByTenantIdAndUserIdAndPatientId(tenantId,userId,patientId)).thenReturn(false);
        assertFalse(access.isLinked(userId,tenantId,patientId));
    }

    @Test
    void rejectsIncompleteContextWithoutQueryingTheDatabase() {
        assertFalse(access.isLinked(UUID.randomUUID(),null,UUID.randomUUID()));
        assertFalse(access.isLinked(UUID.randomUUID(),UUID.randomUUID(),null));
        verifyNoInteractions(memberships,scope);
    }
}
