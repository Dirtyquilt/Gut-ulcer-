package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bowel_entries",
    indices = [Index(value = ["dateIso"])]
)
data class BowelEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val timestampMillis: Long,
    val timeSlot: String, // MORNING, AFTERNOON, NIGHT
    val preset: String, // NORMAL, SMALL_INCOMPLETE, HARD_DIFFICULT, SOFT_LOOSE, NO_BM
    val isNoBm: Boolean = false,
    val quantity: String? = null, // VERY_LITTLE, LITTLE, MODERATE, LARGE
    val bristolType: Int? = null, // 1..7
    val satisfaction: Int? = null, // 1..5
    val straining: String? = null, // NONE, MILD, MODERATE, SEVERE
    val incompleteEvacuation: Boolean? = null,
    val bloating: Int? = null, // 0..10
    val abdominalDiscomfort: Int? = null, // 0..10
    val painDuringDefecation: Boolean? = null,
    val notes: String? = null,
    val fromEveningCheckIn: Boolean = false
)

@Entity(tableName = "daily_ulcer_logs")
data class DailyUlcerLog(
    @PrimaryKey val dateIso: String,
    val timestampMillis: Long,
    val activeUlcerCount: Int, // 0, 1, 2, 3, 4 (meaning 4+)
    val exactCountKnown: Boolean = true,
    val overallPain: Int, // 0..10
    val overallSeverity: String, // NONE, MILD, MODERATE, SEVERE
    val changeFromYesterday: String, // NO_ULCERS, IMPROVED, SAME, WORSENED, NEW_ULCERS
    val eatingDifficulty: String = "NONE", // NONE, MILD, MODERATE, SEVERE
    val speakingDifficulty: String = "NONE", // NONE, MILD, MODERATE, SEVERE
    val notes: String? = null,
    val fromEveningCheckIn: Boolean = false
)

@Entity(
    tableName = "ulcers",
    indices = [Index(value = ["appearedDateIso"]), Index(value = ["isActive"])]
)
data class UlcerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String, // e.g. "Ulcer A", "Ulcer B"
    val location: String,
    val appearedDateIso: String,
    val healedDateIso: String? = null,
    val initialDiameterMm: Double? = null,
    val currentDiameterMm: Double? = null,
    val initialPain: Int = 0,
    val currentPain: Int = 0,
    val initialSeverity: String = "MILD",
    val description: String? = null,
    val isActive: Boolean = true
)

@Entity(
    tableName = "ulcer_follow_ups",
    foreignKeys = [
        ForeignKey(
            entity = UlcerEntity::class,
            parentColumns = ["id"],
            childColumns = ["ulcerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ulcerId"]), Index(value = ["dateIso"])]
)
data class UlcerFollowUp(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ulcerId: Long,
    val dateIso: String,
    val timestampMillis: Long,
    val status: String, // BETTER, SAME, WORSE, HEALED
    val pain: Int? = null,
    val diameterMm: Double? = null,
    val notes: String? = null
)

@Entity(
    tableName = "ulcer_photos",
    foreignKeys = [
        ForeignKey(
            entity = UlcerEntity::class,
            parentColumns = ["id"],
            childColumns = ["ulcerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ulcerId"]), Index(value = ["dateIso"])]
)
data class UlcerPhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ulcerId: Long,
    val dateIso: String,
    val timestampMillis: Long,
    val localFilePath: String,
    val caption: String? = null
)

@Entity(tableName = "daily_context")
data class DailyContext(
    @PrimaryKey val dateIso: String,
    val updatedAtMillis: Long,
    val waterLitres: Double? = null,
    val dietaryFibre: String? = null,
    val fruitsAndVeg: String? = null,
    val spicyOrAcidicFood: Boolean? = null,
    val outsideFood: Boolean? = null,
    val sleepHours: Double? = null,
    val sleepQuality: Int? = null,
    val stress: Int? = null,
    val physicalActivity: String? = null,
    val feverOrIllness: Boolean? = null,
    val eveningBowelSummary: String? = null,
    val eveningUlcerSummary: String? = null,
    val eveningUnusualEvent: String? = null,
    val notes: String? = null
)

@Entity(tableName = "medications")
data class MedicationRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = "MEDICATION", // MEDICATION or SUPPLEMENT
    val dose: String = "",
    val startDateIso: String,
    val endDateIso: String? = null,
    val notes: String? = null
)
