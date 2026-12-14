package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.json.Json

/** The one JSON configuration for backups, the plan catalog, sync messages and Room JSON columns. */
val GymBuddyJson: Json = Json {
    // Older app versions must read files written by newer ones (and the other way round).
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}
