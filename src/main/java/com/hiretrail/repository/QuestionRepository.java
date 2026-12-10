package com.hiretrail.repository;

import com.hiretrail.entity.InterviewQuestion;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface QuestionRepository extends JpaRepository<InterviewQuestion, Long> {
    @EntityGraph(attributePaths = {"interview", "interview.application"})
    Optional<InterviewQuestion> findByIdAndInterviewApplicationUserId(long id, long userId);

    @EntityGraph(attributePaths = {"interview", "interview.application"})
    @Query("""
        select q from InterviewQuestion q join q.interview i join i.application a
        where a.user.id = :userId
          and (:interviewId is null or i.id = :interviewId)
          and (:q is null or lower(a.company) like :q escape '!' or lower(a.role) like :q escape '!'
               or lower(q.topic) like :q escape '!' or lower(q.question) like :q escape '!')
          and (:topic is null or lower(q.topic) like :topic escape '!')
        order by q.createdAt desc, q.id desc
        """)
    List<InterviewQuestion> search(long userId, Long interviewId, String q, String topic);
}
