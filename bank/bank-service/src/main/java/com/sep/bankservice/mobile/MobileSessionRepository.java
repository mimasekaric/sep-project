package com.sep.bankservice.mobile;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MobileSessionRepository extends JpaRepository<MobileSession, String> {

    /** Old logins are removed at every new login, so the table does not grow. */
    @Modifying
    @Query("delete from MobileSession s where s.expiresAt < :now")
    void deleteExpired(Instant now);
}
