package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.Serializable

/**
 * Backup / export file. Nested aggregates (plans with items and sets, sessions with exercises and sets),
 * so it doubles as the future server format. Journal entries and settings are not part of it,
 * except the body data: it is tedious to enter again.
 */
@Serializable
data class Backup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val exercises: List<Exercise>,
    val plans: List<Plan>,
    val sessions: List<Session>,
    /** Null in backups of older app versions. */
    val body: BodyData? = null,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
