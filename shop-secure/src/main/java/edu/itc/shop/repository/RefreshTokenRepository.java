package edu.itc.shop.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import edu.itc.shop.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Query("select token.username from RefreshToken token where token.tokenHash = :hash")
    Optional<String> findOwner(@Param("hash") String hash);

    @Modifying
    @Query("""
            update RefreshToken token set token.revokedAt = :now
            where token.familyId = :family and token.revokedAt is null
            """)
    int revokeFamily(@Param("family") UUID family, @Param("now") Instant now);
}
