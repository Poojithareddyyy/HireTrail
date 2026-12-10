package com.hiretrail.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "applications", indexes = {
    @Index(name = "ix_app_owner_status", columnList = "user_id,status"),
    @Index(name = "ix_app_owner_date", columnList = "user_id,applied_date")
})
public class Application extends OwnedRecord {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_id")
    public Resume resume;
    @Column(nullable = false, length = 150)
    public String company;
    @Column(nullable = false, length = 150)
    public String role;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30)
    public Source source;
    @Column(nullable = false)
    public LocalDate appliedDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30)
    public Stage status;
    @Column(length = 1000)
    public String jobUrl;
    @Lob
    public String jdText;
    @Column(length = 180)
    public String location;
    @Column(precision = 14, scale = 2)
    public BigDecimal expectedSalary;
    @Lob
    public String notes;
    @Column(length = 150)
    public String referralName;
    @Column(length = 200)
    public String referralContact;
    public LocalDate followUpDate;
    @Column(nullable = false)
    public boolean followUpCompleted;
    @Column(nullable = false)
    public Instant createdAt;
    @Column(nullable = false)
    public Instant updatedAt;
    @OneToMany(mappedBy = "application", cascade = CascadeType.REMOVE)
    public List<StatusHistory> history = new ArrayList<>();
    @OneToMany(mappedBy = "application", cascade = CascadeType.REMOVE)
    public List<Interview> interviews = new ArrayList<>();
    @OneToMany(mappedBy = "application", cascade = CascadeType.REMOVE)
    public List<Offer> offers = new ArrayList<>();
}
