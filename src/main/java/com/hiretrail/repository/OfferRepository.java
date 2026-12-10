package com.hiretrail.repository;

import com.hiretrail.entity.Offer;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface OfferRepository extends JpaRepository<Offer, Long> {
    @EntityGraph(attributePaths = "application")
    List<Offer> findByApplicationUserIdOrderByIdDesc(long userId);
    @EntityGraph(attributePaths = "application")
    List<Offer> findByApplicationIdAndApplicationUserIdOrderByIdDesc(long appId, long userId);
    @EntityGraph(attributePaths = "application")
    Optional<Offer> findByIdAndApplicationUserId(long id, long userId);
}
