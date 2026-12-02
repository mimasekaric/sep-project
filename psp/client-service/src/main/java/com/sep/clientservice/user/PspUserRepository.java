package com.sep.clientservice.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PspUserRepository extends JpaRepository<PspUser, Long> {

    Optional<PspUser> findByUsername(String username);
}
