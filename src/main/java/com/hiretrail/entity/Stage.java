package com.hiretrail.entity;

public enum Stage {
    APPLIED, SHORTLISTED, ASSESSMENT, TECHNICAL_INTERVIEW, HR_INTERVIEW,
    OFFER_RECEIVED, ACCEPTED, REJECTED, WITHDRAWN;

    public boolean active() {
        return this != ACCEPTED && this != REJECTED && this != WITHDRAWN;
    }
}
