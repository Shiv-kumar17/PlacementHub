package com.placementhub.profile.event;

/** Published after a student's skill list is replaced (mandatory-skill rules depend on it). */
public record StudentSkillsChanged(Long userId) {
}
