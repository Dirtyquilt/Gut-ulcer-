package com.example.data.model

/**
 * Domain enums and preset metadata keeping terminology clear and medically restrained.
 */
enum class TimeSlot(val key: String, val label: String) {
    MORNING("MORNING", "Morning"),
    AFTERNOON("AFTERNOON", "Afternoon"),
    NIGHT("NIGHT", "Night");

    companion object {
        fun fromKey(key: String?): TimeSlot = entries.firstOrNull { it.key == key } ?: MORNING
    }
}

enum class BowelPreset(
    val key: String,
    val label: String,
    val shortLabel: String,
    val defaultBristol: Int?,
    val defaultQuantity: String?,
    val defaultSatisfaction: Int?,
    val defaultStraining: String?,
    val defaultIncomplete: Boolean?,
    val isNoBm: Boolean = false
) {
    NORMAL(
        key = "NORMAL",
        label = "Normal and satisfactory",
        shortLabel = "Normal",
        defaultBristol = 4,
        defaultQuantity = "MODERATE",
        defaultSatisfaction = 4,
        defaultStraining = "NONE",
        defaultIncomplete = false
    ),
    SMALL_INCOMPLETE(
        key = "SMALL_INCOMPLETE",
        label = "Small quantity / incomplete",
        shortLabel = "Small / Incomplete",
        defaultBristol = 3,
        defaultQuantity = "LITTLE",
        defaultSatisfaction = 2,
        defaultStraining = null, // Never silently assume straining
        defaultIncomplete = true
    ),
    HARD_DIFFICULT(
        key = "HARD_DIFFICULT",
        label = "Hard / difficult",
        shortLabel = "Hard / Difficult",
        defaultBristol = 2,
        defaultQuantity = "LITTLE",
        defaultSatisfaction = 2,
        defaultStraining = null, // Editable — never silently assume every hard stool involves straining
        defaultIncomplete = null
    ),
    SOFT_LOOSE(
        key = "SOFT_LOOSE",
        label = "Soft / loose",
        shortLabel = "Soft / Loose",
        defaultBristol = 6,
        defaultQuantity = "MODERATE",
        defaultSatisfaction = 3,
        defaultStraining = "NONE",
        defaultIncomplete = false
    ),
    NO_BM(
        key = "NO_BM",
        label = "No bowel movement",
        shortLabel = "No BM",
        defaultBristol = null,
        defaultQuantity = null,
        defaultSatisfaction = null,
        defaultStraining = null,
        defaultIncomplete = null,
        isNoBm = true
    );

    companion object {
        fun fromKey(key: String?): BowelPreset = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

enum class StoolQuantity(val key: String, val label: String) {
    VERY_LITTLE("VERY_LITTLE", "Very little"),
    LITTLE("LITTLE", "Little"),
    MODERATE("MODERATE", "Moderate"),
    LARGE("LARGE", "Large");

    companion object {
        fun fromKey(key: String?): StoolQuantity? = entries.firstOrNull { it.key == key }
    }
}

enum class BristolType(val type: Int, val title: String, val description: String) {
    TYPE_1(1, "Type 1", "Separate hard lumps"),
    TYPE_2(2, "Type 2", "Sausage-shaped but lumpy"),
    TYPE_3(3, "Type 3", "Sausage-shaped with cracks"),
    TYPE_4(4, "Type 4", "Smooth, soft sausage or snake"),
    TYPE_5(5, "Type 5", "Soft blobs with clear edges"),
    TYPE_6(6, "Type 6", "Mushy consistency"),
    TYPE_7(7, "Type 7", "Entirely liquid");

    companion object {
        fun fromInt(value: Int?): BristolType? = entries.firstOrNull { it.type == value }
    }
}

enum class SatisfactionLevel(val value: Int, val label: String, val shortLabel: String) {
    COMPLETELY_UNSAT(1, "Completely unsatisfactory", "Very poor"),
    UNSAT(2, "Unsatisfactory", "Poor"),
    PARTIAL(3, "Partially satisfactory", "Partial"),
    SAT(4, "Satisfactory", "Good"),
    COMPLETELY_SAT(5, "Completely satisfactory", "Excellent");

    companion object {
        fun fromInt(value: Int?): SatisfactionLevel? = entries.firstOrNull { it.value == value }
    }
}

enum class StrainingLevel(val key: String, val label: String) {
    NONE("NONE", "None"),
    MILD("MILD", "Mild"),
    MODERATE("MODERATE", "Moderate"),
    SEVERE("SEVERE", "Severe");

    companion object {
        fun fromKey(key: String?): StrainingLevel? = entries.firstOrNull { it.key == key }
    }
}

enum class SeverityLevel(val key: String, val label: String, val numericScore: Int) {
    NONE("NONE", "None", 0),
    MILD("MILD", "Mild", 1),
    MODERATE("MODERATE", "Moderate", 2),
    SEVERE("SEVERE", "Severe", 3);

    companion object {
        fun fromKey(key: String?): SeverityLevel = entries.firstOrNull { it.key == key } ?: NONE
        fun ulcerSeverities(): List<SeverityLevel> = listOf(MILD, MODERATE, SEVERE)
    }
}

enum class UlcerChange(val key: String, val label: String) {
    NO_ULCERS("NO_ULCERS", "No ulcers"),
    IMPROVED("IMPROVED", "Improved"),
    SAME("SAME", "Same"),
    WORSENED("WORSENED", "Worsened"),
    NEW_ULCERS("NEW_ULCERS", "New ulcers appeared");

    companion object {
        fun fromKey(key: String?): UlcerChange = entries.firstOrNull { it.key == key } ?: SAME
    }
}

enum class UlcerLocation(val key: String, val label: String) {
    INNER_UPPER_LIP("INNER_UPPER_LIP", "Inner upper lip"),
    INNER_LOWER_LIP("INNER_LOWER_LIP", "Inner lower lip"),
    RIGHT_CHEEK("RIGHT_CHEEK", "Right cheek"),
    LEFT_CHEEK("LEFT_CHEEK", "Left cheek"),
    TONGUE("TONGUE", "Tongue"),
    FLOOR_OF_MOUTH("FLOOR_OF_MOUTH", "Floor of mouth"),
    GUMS("GUMS", "Gums"),
    HARD_PALATE("HARD_PALATE", "Hard palate"),
    SOFT_PALATE("SOFT_PALATE", "Soft palate"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromKey(key: String?): UlcerLocation = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

enum class UlcerFollowUpStatus(val key: String, val label: String) {
    BETTER("BETTER", "Better"),
    SAME("SAME", "Same"),
    WORSE("WORSE", "Worse"),
    HEALED("HEALED", "Healed");

    companion object {
        fun fromKey(key: String?): UlcerFollowUpStatus = entries.firstOrNull { it.key == key } ?: SAME
    }
}

enum class LevelThree(val key: String, val label: String, val numericValue: Int) {
    LOW("LOW", "Low", 1),
    MODERATE("MODERATE", "Moderate", 2),
    HIGH("HIGH", "High", 3);

    companion object {
        fun fromKey(key: String?): LevelThree? = entries.firstOrNull { it.key == key }
    }
}

enum class EveningBowelStatus(val key: String, val label: String, val fallbackScore: Int) {
    GOOD("GOOD", "Good", 85),
    MIXED("MIXED", "Mixed", 55),
    POOR("POOR", "Poor", 30),
    NO_BM("NO_BM", "No bowel movement", 20);

    companion object {
        fun fromKey(key: String?): EveningBowelStatus? = entries.firstOrNull { it.key == key }
    }
}

enum class EveningEventType(val key: String, val label: String) {
    NOTHING("NOTHING", "Nothing unusual"),
    DIETARY_CHANGE("DIETARY_CHANGE", "Dietary change"),
    POOR_SLEEP_OR_STRESS("POOR_SLEEP_OR_STRESS", "Poor sleep or stress"),
    MEDICATION_CHANGE("MEDICATION_CHANGE", "Medication change"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromKey(key: String?): EveningEventType? = entries.firstOrNull { it.key == key }
    }
}

enum class MedicationType(val key: String, val label: String) {
    MEDICATION("MEDICATION", "Medication"),
    SUPPLEMENT("SUPPLEMENT", "Supplement");

    companion object {
        fun fromKey(key: String?): MedicationType = entries.firstOrNull { it.key == key } ?: MEDICATION
    }
}
