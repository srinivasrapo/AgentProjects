package com.quickcommerce.events;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {
    List<OutboxEvent> findTop500ByPublishedAtIsNullOrderByCreatedAtAsc();
    long countByPublishedAtIsNull();
}
