package com.placementhub.profile.event;

/** Published after a student's academic profile is saved; eligibility recalculates on it. */
public record StudentProfileChanged(Long userId) {
}
