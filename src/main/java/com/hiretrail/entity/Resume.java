package com.hiretrail.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "resumes")
public class Resume extends OwnedRecord {
    @Column(nullable = false, length = 100)
    public String label;
    @Column(nullable = false, length = 200)
    public String originalFilename;
    @Column(nullable = false, unique = true, length = 80)
    public String storageKey;
    @Column(nullable = false, length = 100)
    public String contentType;
    @Column(nullable = false)
    public long sizeBytes;
    @Column(nullable = false)
    public Instant createdAt;
    public LocalDate versionDate;
    public String getLabel() { return label; }
}
