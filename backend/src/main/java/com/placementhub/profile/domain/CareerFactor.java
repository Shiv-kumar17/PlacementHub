package com.placementhub.profile.domain;

/** The factors of the Career Fit Score (PRD FR-9). Each gets a 0–10 weight from the student. */
public enum CareerFactor {
    SALARY,
    CAREER_GROWTH,
    LEARNING,
    WORK_LIFE_BALANCE,
    JOB_SECURITY,
    COMPANY_TYPE,
    JOB_ROLE,
    LOCATION,
    TECH_STACK,
    EMPLOYMENT_CONDITIONS;

    public static final int MIN_WEIGHT = 0;
    public static final int MAX_WEIGHT = 10;
    public static final int DEFAULT_WEIGHT = 5;
}
