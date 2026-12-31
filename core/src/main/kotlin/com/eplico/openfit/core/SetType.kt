package com.eplico.openfit.core

/** What kind of set it was. Warm-ups and cool-downs don't count toward trophies. */
enum class SetType(val label: String, val badge: String?) {
    WARMUP("Warm-up", "W"),
    STANDARD("Standard", null),
    FAILURE("To failure", "F"),
    COOLDOWN("Cool-down", "C");

    /** Whether sets of this type can earn and set personal records. */
    val countsForRecords: Boolean get() = this == STANDARD || this == FAILURE

    companion object {
        fun parse(text: String): SetType? = when (text.trim().lowercase().replace(Regex("[^a-z]"), "")) {
            "" -> null
            "w", "warmup", "warm" -> WARMUP
            "standard", "normal", "working", "work", "s" -> STANDARD
            "f", "failure", "tofailure", "fail" -> FAILURE
            "c", "cooldown", "cool" -> COOLDOWN
            else -> null
        }
    }
}

/** The short label shown in front of a set: a number for standard sets, or W / D / F / C. */
data class SetBadge(val text: String, val description: String, val isDrop: Boolean)

object SetBadges {
    /**
     * Badges for one exercise's sets in the order they were done. Standard sets are numbered 1, 2, 3...;
     * a drop set (which carries straight on from the set before it) shows D; other types show their
     * letter. Warm-ups, drops and the rest don't use up a number.
     */
    fun of(sets: List<SetValues>): List<SetBadge> {
        var number = 0
        return sets.map { set ->
            when {
                set.drop -> SetBadge("D", "Drop set", isDrop = true)
                set.type == SetType.STANDARD -> {
                    number++
                    SetBadge("$number", "Set $number", isDrop = false)
                }
                else -> SetBadge(set.type.badge!!, "${set.type.label} set", isDrop = false)
            }
        }
    }
}

object DropSets {
    /** How much a one-tap drop set takes off: 20%. */
    const val DROP_FRACTION = 0.2

    /**
     * The weight for a drop set after one at [weight]: 20% lighter, rounded to [step], and always at
     * least one [step] lighter (but never below 0).
     */
    fun nextWeight(weight: Double, step: Double): Double {
        if (weight <= 0.0) return 0.0
        if (step <= 0.0) return WeightMath.round(weight * (1 - DROP_FRACTION))
        val dropped = Math.round(weight * (1 - DROP_FRACTION) / step) * step
        val atMost = weight - step
        return WeightMath.round(minOf(dropped, atMost).coerceAtLeast(0.0), 3)
    }
}
