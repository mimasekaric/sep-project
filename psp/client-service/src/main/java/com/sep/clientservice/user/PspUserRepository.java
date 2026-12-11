package com.sep.clientservice.user;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PspUserRepository extends JpaRepository<PspUser, Long> {

    Optional<PspUser> findByUsername(String username);

    boolean existsByUsername(String username);

    List<PspUser> findByClientIdOrderByUsername(Long clientId);

    /**
     * Counts a failed login in one atomic statement, so parallel attempts cannot get around the limit.
     * Locks the account when the limit is reached; a lock that has already expired starts a new count.
     * (In an UPDATE every column on the right-hand side has its old value.)
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE psp_user SET
                failed_login_attempts = CASE WHEN locked_until IS NOT NULL AND locked_until <= :now THEN 1
                                             ELSE failed_login_attempts + 1 END,
                locked_until = CASE WHEN locked_until IS NOT NULL AND locked_until <= :now THEN NULL
                                    WHEN failed_login_attempts + 1 >= :maxAttempts THEN :lockUntil
                                    ELSE locked_until END
            WHERE id = :id
            """)
    void registerFailedLogin(@Param("id") Long id, @Param("now") Instant now,
                             @Param("maxAttempts") int maxAttempts, @Param("lockUntil") Instant lockUntil);
}
