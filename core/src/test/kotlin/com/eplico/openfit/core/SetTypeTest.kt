package com.eplico.openfit.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetTypeTest {
    private fun set(type: SetType = SetType.STANDARD, drop: Boolean = false) =
        SetValues(100.0, WeightUnit.KG, reps = 5, type = type, drop = drop)

    @Test
    fun badgesNumberOnlyStandardSets() {
        val sets = listOf(
            set(SetType.WARMUP),
            set(SetType.WARMUP),
            set(),
            set(drop = true),
            set(drop = true),
            set(),
            set(SetType.FAILURE),
            set(SetType.COOLDOWN),
        )
        assertEquals(listOf("W", "W", "1", "D", "D", "2", "F", "C"), SetBadges.of(sets).map { it.text })
        assertEquals(listOf(false, false, false, true, true, false, false, false), SetBadges.of(sets).map { it.isDrop })
        assertEquals("Warm-up set", SetBadges.of(sets)[0].description)
        assertEquals("Set 2", SetBadges.of(sets)[5].description)
        // A drop of a failure set is still shown as a drop.
        assertEquals("D", SetBadges.of(listOf(set(), set(SetType.FAILURE, drop = true)))[1].text)
    }

    @Test
    fun dropSetsTakeOffAboutAFifthRoundedToTheStep() {
        assertEquals(80.0, DropSets.nextWeight(100.0, 2.5), 0.0)
        assertEquals(47.5, DropSets.nextWeight(60.0, 2.5), 0.0) // 48 rounds to 47.5
        assertEquals(180.0, DropSets.nextWeight(225.0, 5.0), 0.0)
        assertEquals(7.5, DropSets.nextWeight(10.0, 2.5), 0.0) // at least one step lighter
        assertEquals(0.0, DropSets.nextWeight(2.5, 2.5), 0.0)
        assertEquals(0.0, DropSets.nextWeight(0.0, 2.5), 0.0)
        assertEquals(40.0, DropSets.nextWeight(50.0, 0.0), 0.0)
    }

    @Test
    fun parsesSetTypes() {
        assertEquals(SetType.WARMUP, SetType.parse("Warm-up"))
        assertEquals(SetType.WARMUP, SetType.parse("warmup"))
        assertEquals(SetType.FAILURE, SetType.parse("To failure"))
        assertEquals(SetType.COOLDOWN, SetType.parse("Cool down"))
        assertEquals(SetType.STANDARD, SetType.parse("Standard"))
        assertNull(SetType.parse(""))
        assertNull(SetType.parse("superset"))
    }

    @Test
    fun onlyStandardAndFailureSetsCountForRecords() {
        assertEquals(listOf(SetType.STANDARD, SetType.FAILURE), SetType.entries.filter { it.countsForRecords })
    }

    @Test
    fun machineWeightIsPartOfTheWeight() {
        val legPress = SetValues(150.0, WeightUnit.KG, reps = 10, machineWeight = 50.0)
        assertEquals(100.0, legPress.plateWeight, 0.0)
        assertEquals(150.0, legPress.calculatedWeight, 0.0)
        val inLb = legPress.inUnit(WeightUnit.LB)
        assertEquals(330.69, inLb.weight, 0.0)
        assertEquals(110.23, inLb.machineWeight, 0.0)
    }
}
