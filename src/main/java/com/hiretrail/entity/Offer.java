package com.hiretrail.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "offers")
public class Offer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    public Application application;
    @Column(precision = 14, scale = 2)
    public BigDecimal salaryAnnual;
    @Column(nullable = false, length = 3)
    public String currency;
    @Column(length = 180)
    public String location;
    @Column(length = 80)
    public String employmentType;
    public LocalDate joiningDate;
    @Lob
    public String notes;
}
