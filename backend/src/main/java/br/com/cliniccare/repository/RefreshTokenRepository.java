package br.com.cliniccare.repository;
import br.com.cliniccare.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.*;
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
 Optional<RefreshToken> findByTokenHashAndRevokedAtIsNull(String hash);
 Optional<RefreshToken> findByTokenHash(String hash);
 java.util.List<RefreshToken> findAllByUserIdAndRevokedAtIsNull(UUID userId);

 /** Revogação atômica: só um refresh concorrente vence a rotação. */
 @Modifying(flushAutomatically = true, clearAutomatically = true)
 @Query("update RefreshToken t set t.revokedAt = :now where t.id = :id and t.revokedAt is null")
 int revokeIfActive(@Param("id") UUID id, @Param("now") Instant now);

 /** Revoga toda a família de sessões do usuário (reuso detectado, troca de senha etc.). */
 @Modifying(flushAutomatically = true, clearAutomatically = true)
 @Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
 int revokeAllActiveByUserId(@Param("userId") UUID userId, @Param("now") Instant now);
}
