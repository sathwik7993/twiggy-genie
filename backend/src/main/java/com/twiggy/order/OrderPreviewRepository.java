package com.twiggy.order;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface OrderPreviewRepository extends JpaRepository<OrderPreview, String> {

    Optional<OrderPreview> findByConfirmationIdAndUserId(String confirmationId, Long userId);

    // Atomic claim: only one caller can flip used_at from null, even if two place_order
    // calls with the same id arrive at the same moment. Returns 1 for the winner, 0 otherwise.
    @Modifying(clearAutomatically = true)
    @Query("update OrderPreview p set p.usedAt = :now where p.confirmationId = :id and p.usedAt is null")
    int claim(@Param("id") String confirmationId, @Param("now") Instant now);
}
