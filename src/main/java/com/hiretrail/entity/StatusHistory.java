package com.hiretrail.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "status_history", indexes = @Index(name = "ix_history_app_date", columnList = "application_id,changed_at"))
public class StatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    public Application application;
    @Enumerated(EnumType.STRING) @Column(length = 30)
    public Stage previousStatus;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30)
    public Stage newStatus;
    @Column(nullable = false)
    public Instant changedAt;
    @Column(length = 2000)
    public String note;
}
