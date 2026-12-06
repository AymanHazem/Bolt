package com.bolt.repository;

import com.bolt.model.UrlDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;

public interface UrlRepositoryCustom {

    /**
     * Atomically deactivates an active, non-expired document owned by {@code ownerId} for the given alias.
     */
    boolean deactivateActive(String alias, String ownerId, Instant now);

    /**
     * Atomically deactivates an active document that has already passed {@code expiresAt}
     * (freeing the partial unique index before MongoDB's background TTL monitor runs).
     */
    boolean deactivateExpired(String alias, Instant now);

    /**
     * Finds active, non-expired documents owned by {@code ownerId}, optionally filtered by
     * case-insensitive substring {@code q} matching {@code alias} or {@code originalUrl}.
     */
    Page<UrlDocument> findOwned(String ownerId, String q, Instant now, Pageable pageable);
}
