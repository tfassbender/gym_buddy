package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.Serializable

/**
 * Backup / export file. Nested aggregates (plans with items and sets, sessions with exercises and sets),
 * so it doubles as the future server format. Journal entries and settings are not part of it.
 */
@Serializable
data class Backup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val exercises: List<Exercise>,
    val plans: List<Plan>,
    val sessions: List<Session>,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
