package com.hiretrail.repository;

import com.hiretrail.entity.Interview;
import com.hiretrail.entity.InterviewState;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface InterviewRepository extends JpaRepository<Interview, Long> {
    @EntityGraph(attributePaths = "application")
    Optional<Interview> findByIdAndApplicationUserId(long id, long userId);

    @Query("select i.application.id from Interview i where i.id = :id and i.application.user.id = :userId")
    Optional<Long> parentId(long id, long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Interview i where i.id = :id and i.application.user.id = :userId")
    Optional<Interview> lockOwned(long id, long userId);

    @EntityGraph(attributePaths = "application")
    List<Interview> findByApplicationIdAndApplicationUserIdOrderByScheduledAtAscIdAsc(long appId, long userId);
    @EntityGraph(attributePaths = "application")
    List<Interview> findByApplicationUserIdOrderByScheduledAtAscIdAsc(long userId);
    @EntityGraph(attributePaths = "application")
    List<Interview> findByApplicationUserIdAndStateAndScheduledAtAfterOrderByScheduledAtAscIdAsc(
        long userId, InterviewState state, Instant now);
}
