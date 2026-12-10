package com.hiretrail.repository;

import com.hiretrail.entity.Resume;
import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ResumeRepository extends JpaRepository<Resume, Long> {
    Optional<Resume> findByIdAndUserId(long id, long userId);
    List<Resume> findAllByUserIdOrderByCreatedAtDescIdDesc(long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Resume r where r.id = :id and r.user.id = :userId")
    Optional<Resume> lockOwned(long id, long userId);
}
