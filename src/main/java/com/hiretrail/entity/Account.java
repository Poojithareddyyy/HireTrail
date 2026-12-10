package com.hiretrail.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users")
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false, length = 100)
    public String name;
    @Column(nullable = false, unique = true, length = 254)
    public String email;
    @Column(nullable = false, length = 100)
    public String passwordHash;
    @Column(nullable = false)
    public Instant createdAt;
    @Column(nullable = false, length = 80)
    public String timezone = "UTC";
    public Integer weeklyGoal;
}
