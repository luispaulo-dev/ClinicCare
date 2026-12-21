package br.com.cliniccare.repository;

import br.com.cliniccare.domain.AuthEmailToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AuthEmailTokenRepository extends JpaRepository<AuthEmailToken, UUID> {
 Optional<AuthEmailToken> findByTokenHash(String tokenHash);

 /** Novo link invalida os anteriores ainda não usados do mesmo tipo. */
 @Modifying(flushAutomatically = true, clearAutomatically = true)
 @Query("update AuthEmailToken t set t.revokedAt = :now where t.userId = :userId and t.purpose = :purpose and t.usedAt is null and t.revokedAt is null")
 int revokeUnusedByUserIdAndPurpose(@Param("userId") UUID userId, @Param("purpose") String purpose, @Param("now") Instant now);

 /**
  * Consumo atômico de uso único: só vence quem chegar primeiro com token
  * válido, não usado, não revogado e dentro do prazo. Retorna 1 se consumiu.
  */
 @Modifying(flushAutomatically = true, clearAutomatically = true)
 @Query("update AuthEmailToken t set t.usedAt = :now where t.tokenHash = :hash and t.purpose = :purpose and t.usedAt is null and t.revokedAt is null and t.expiresAt > :now")
 int consumeIfValid(@Param("hash") String hash, @Param("purpose") String purpose, @Param("now") Instant now);
}
