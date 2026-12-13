package com.sep.transactionservice.outbox;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /** Oldest events that are not yet published (OutboxPublisher), a limited batch per round. */
    List<OutboxEvent> findTop50BySentFalseOrderByIdAsc();
}
