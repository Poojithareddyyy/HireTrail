package com.hiretrail.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "interview_questions")
public class InterviewQuestion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    public Interview interview;
    @Column(nullable = false, length = 120)
    public String topic;
    @Column(nullable = false, length = 8000)
    public String question;
    @Lob
    public String answer;
    @Lob
    public String improvementNotes;
    @Lob
    public String feedback;
    @Column(length = 120)
    public String improvementTopic;
    @Column(nullable = false)
    public Instant createdAt;
}
