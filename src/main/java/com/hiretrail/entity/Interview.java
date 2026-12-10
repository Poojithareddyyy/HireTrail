package com.hiretrail.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "interviews", indexes = {
    @Index(name = "ix_interview_app", columnList = "application_id"),
    @Index(name = "ix_interview_time", columnList = "scheduled_at")
})
public class Interview {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    public Application application;
    @Column(nullable = false, length = 120)
    public String roundName;
    @Column(nullable = false)
    public Instant scheduledAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    public InterviewMode mode;
    @Column(length = 1000)
    public String meetingLinkOrLocation;
    @Lob
    public String preparationNotes;
    @Lob
    public String feedback;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    public InterviewState state;
    @OneToMany(mappedBy = "interview", cascade = CascadeType.REMOVE)
    public List<InterviewQuestion> questions = new ArrayList<>();
    public Long getId() { return id; }
}
