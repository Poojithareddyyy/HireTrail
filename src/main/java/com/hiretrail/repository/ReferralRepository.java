package com.hiretrail.repository;

import com.hiretrail.entity.Referral;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReferralRepository extends JpaRepository<Referral, Long> {
    List<Referral> findByUserIdOrderByContactDateDescIdDesc(long userId);
    Optional<Referral> findByIdAndUserId(long id, long userId);
}
