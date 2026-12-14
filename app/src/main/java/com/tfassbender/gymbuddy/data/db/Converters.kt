package com.tfassbender.gymbuddy.data.db

import androidx.room.TypeConverter
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.GymBuddyJson
import kotlinx.serialization.encodeToString

/** Settings lists are stored as JSON arrays. Enums use Room's built-in name mapping. */
class Converters {

    @TypeConverter
    fun settingsToJson(settings: List<ExerciseSetting>): String = GymBuddyJson.encodeToString(settings)

    @TypeConverter
    fun settingsFromJson(json: String): List<ExerciseSetting> = GymBuddyJson.decodeFromString(json)
}
