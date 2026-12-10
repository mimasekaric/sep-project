package com.sep.clientservice.client;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClientRepository extends JpaRepository<Client, Long> {

    boolean existsByNameIgnoreCase(String name);

    List<Client> findAllByOrderByName();

    /** Clients whose HMAC secret is still plain text (dev seed, rows from before encryption). */
    @Query("select c from Client c where c.hmacSecretEnc not like 'v1:%'")
    List<Client> findWithPlainHmacSecret();
}
