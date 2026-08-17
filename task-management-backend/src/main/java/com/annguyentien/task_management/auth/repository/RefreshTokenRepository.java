package com.annguyentien.task_management.auth.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.auth.entity.RefreshToken;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT refreshToken FROM RefreshToken refreshToken WHERE refreshToken.tokenHash = :tokenHash")
	Optional<RefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

	boolean existsByTokenHash(String tokenHash);

	List<RefreshToken> findByUser_IdAndRevokedAtIsNullAndExpiresAtAfter(UUID userId, Instant now);

	List<RefreshToken> findByUser_IdAndSessionIdAndFamilyIdAndRevokedAtIsNull(
			UUID userId,
			UUID sessionId,
			UUID familyId
	);

	List<RefreshToken> findByUser_IdAndSessionIdAndFamilyId(UUID userId, UUID sessionId, UUID familyId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			DELETE FROM refresh_tokens
			WHERE id IN (
				SELECT TOP (:batchSize) id
				FROM refresh_tokens
				WHERE expires_at < :cutoff
				ORDER BY expires_at ASC, id ASC
			)
			""", nativeQuery = true)
	int deleteExpiredBefore(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);

	@Modifying(flushAutomatically = true)
	@Query("""
			UPDATE RefreshToken refreshToken
			SET refreshToken.compromisedAt = :compromisedAt
			WHERE refreshToken.user.id = :userId
				AND refreshToken.sessionId = :sessionId
				AND refreshToken.familyId = :familyId
				AND refreshToken.compromisedAt IS NULL
			""")
	int markFamilyCompromisedIfNotYet(
			@Param("userId") UUID userId,
			@Param("sessionId") UUID sessionId,
			@Param("familyId") UUID familyId,
			@Param("compromisedAt") Instant compromisedAt
	);
}
