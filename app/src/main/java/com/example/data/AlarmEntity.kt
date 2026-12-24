package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int = 7,
    val minute: Int = 0,
    val label: String = "Morning Wake-Up",
    val isEnabled: Boolean = true,
    /** Bitmask: bit 0=Mon, 1=Tue, 2=Wed, 3=Thu, 4=Fri, 5=Sat, 6=Sun. 0 = one-time */
    val repeatDaysMask: Int = 0b0011111,
    val soundId: String = AlarmSound.SIREN.id,
    val vibrate: Boolean = true,
    val missionMathEnabled: Boolean = true,
    val missionCaptchaEnabled: Boolean = false,
    val missionMemoryEnabled: Boolean = false,
    val missionPhotoEnabled: Boolean = false,
    val photoTargetLabel: String = "Bathroom Sink",
    val referencePhotoPath: String? = null,
    val referenceSignatureJson: String? = null,
    val similarityThreshold: Float = 0.58f,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val activeMissions: List<MissionType>
        get() = buildList {
            if (missionMathEnabled) add(MissionType.MATH)
            if (missionCaptchaEnabled) add(MissionType.CAPTCHA)
            if (missionMemoryEnabled) add(MissionType.MEMORY)
            if (missionPhotoEnabled) add(MissionType.PHOTO_PROOF)
        }.ifEmpty { listOf(MissionType.MATH) }

    val hasAnyMission: Boolean
        get() = missionMathEnabled || missionCaptchaEnabled || missionMemoryEnabled || missionPhotoEnabled

    fun formattedTime24(): String = "%02d:%02d".format(hour, minute)

    fun formattedTime12(): Pair<String, String> {
        val period = if (hour < 12) "AM" else "PM"
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "%d:%02d".format(h12, minute) to period
    }
}

enum class MissionType(val title: String, val shortLabel: String) {
    MATH("3 Math Problems", "Math"),
    CAPTCHA("Distorted Captcha", "Captcha"),
    MEMORY("3×3 Memory Grid", "Memory"),
    PHOTO_PROOF("Live Photo Proof", "Photo"),
}

enum class AlarmSound(
    val id: String,
    val title: String,
    val description: String,
    val baseFreqHz: Double,
    val altFreqHz: Double,
    val patternMs: Int,
) {
    SIREN("SIREN", "Klaxon Siren", "Piercing rising emergency sweep", 760.0, 1280.0, 620),
    PULSE("PULSE", "Hard Pulse", "Rapid triple-burst square beep", 1040.0, 0.0, 180),
    RADAR("RADAR", "Sonar Radar", "High-contrast alternating ping", 880.0, 1480.0, 320),
    CHIME("CHIME", "Sharp Chime", "Crisp bright triad arpeggio", 987.0, 1318.0, 400),
    OVERDRIVE("OVERDRIVE", "Overdrive", "Intense dual-tone heavy alarm", 640.0, 1620.0, 140);

    companion object {
        fun fromId(id: String): AlarmSound = entries.firstOrNull { it.id == id } ?: SIREN
    }
}

object RepeatDays {
    val labels = listOf("M", "T", "W", "T", "F", "S", "S")
    val fullNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    const val WEEKDAYS = 0b0011111
    const val WEEKENDS = 0b1100000
    const val EVERY_DAY = 0b1111111

    fun isDaySelected(mask: Int, dayIndex: Int): Boolean = (mask and (1 shl dayIndex)) != 0

    fun toggleDay(mask: Int, dayIndex: Int): Int = mask xor (1 shl dayIndex)

    fun summary(mask: Int): String = when (mask) {
        0 -> "Once"
        EVERY_DAY -> "Every day"
        WEEKDAYS -> "Weekdays"
        WEEKENDS -> "Weekends"
        else -> labels.indices
            .filter { isDaySelected(mask, it) }
            .joinToString(", ") { fullNames[it] }
    }
}

val PresetPhotoTargets = listOf(
    "Bathroom Sink",
    "Kitchen Coffee Maker",
    "Front Door",
    "Bedroom Window",
    "Desk Lamp",
    "Bookshelf",
)
