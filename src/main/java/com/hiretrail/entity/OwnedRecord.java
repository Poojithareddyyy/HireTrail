package com.hiretrail.entity;

import jakarta.persistence.*;

@MappedSuperclass
public abstract class OwnedRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    public Account user;
    public Long getId() { return id; }
}
