package com.hiretrail.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "referrals")
public class Referral extends OwnedRecord {
    @Column(nullable = false, length = 150)
    public String company;
    @Column(nullable = false, length = 150)
    public String contactName;
    @Column(length = 200)
    public String contactDetails;
    @Column(nullable = false)
    public LocalDate contactDate;
    public LocalDate followUpDate;
    @Lob
    public String notes;
}
