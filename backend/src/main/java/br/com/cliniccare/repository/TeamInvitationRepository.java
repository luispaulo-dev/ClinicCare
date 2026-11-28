package br.com.cliniccare.repository;

import br.com.cliniccare.domain.TeamInvitation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface TeamInvitationRepository extends JpaRepository<TeamInvitation, UUID> {
    Optional<TeamInvitation> findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from TeamInvitation i where i.tokenHash = :hash and i.usedAt is null and i.revokedAt is null")
    Optional<TeamInvitation> lockActiveByTokenHash(@Param("hash") String tokenHash);

    List<TeamInvitation> findAllByTenantIdAndUsedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc(UUID tenantId);
    Optional<TeamInvitation> findByIdAndTenantId(UUID id, UUID tenantId);
}
