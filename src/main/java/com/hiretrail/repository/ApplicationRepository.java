package com.hiretrail.repository;

import com.hiretrail.entity.Application;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ApplicationRepository extends JpaRepository<Application, Long>, JpaSpecificationExecutor<Application> {
    @EntityGraph(attributePaths = "resume")
    Optional<Application> findByIdAndUserId(long id, long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Application a where a.id = :id and a.user.id = :userId")
    Optional<Application> lockOwned(long id, long userId);

    @EntityGraph(attributePaths = "resume")
    List<Application> findAllByUserIdOrderByUpdatedAtDescIdDesc(long userId);
    List<Application> findByUserIdAndAppliedDate(long userId, LocalDate appliedDate);
    boolean existsByUserIdAndResumeId(long userId, long resumeId);
}
