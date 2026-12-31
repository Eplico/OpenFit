package com.eplico.openfit.core.backup

import com.eplico.openfit.core.DistanceUnit
import com.eplico.openfit.core.Measure
import com.eplico.openfit.core.SetType
import com.eplico.openfit.core.SetValues
import com.eplico.openfit.core.WeightMode
import com.eplico.openfit.core.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate

class BackupSpreadsheetTest {
    private val squat = BackupExercise("Barbell Squat", "Legs")
    private val bench = BackupExercise("Flat Barbell Bench Press", "Chest")
    private val cable = BackupExercise("Cable Row (single arm)", "Back")
    private val running = BackupExercise("Running", "Cardio", Measure.DISTANCE_TIME, WeightMode.NONE)
    private val plank = BackupExercise("Plank", "Core", Measure.TIME, WeightMode.NONE)
    private val press = BackupExercise("Leg Press", "Legs", Measure.REPS, WeightMode.LB, machine = true)

    private val sample = Backup(
        exercises = listOf(squat, bench, cable, BackupExercise("Zercher Squat", "Legs"), running, plank, press),
        workouts = listOf(
            BackupWorkout(
                date = LocalDate.of(2026, 9, 30),
                exercises = listOf(
                    BackupWorkoutExercise(
                        squat,
                        listOf(
                            SetValues(135.0, WeightUnit.LB, 1.0, 8, type = SetType.WARMUP),
                            SetValues(225.0, WeightUnit.LB, 1.0, 5),
                            SetValues(235.0, WeightUnit.LB, 1.0, 3, type = SetType.FAILURE),
                            SetValues(185.0, WeightUnit.LB, 1.0, 6, drop = true),
                        ),
                    ),
                    BackupWorkoutExercise(cable, listOf(SetValues(40.0, WeightUnit.KG, 0.5, 12))),
                    BackupWorkoutExercise(bench, emptyList()),
                    BackupWorkoutExercise(running, listOf(SetValues(0.0, WeightUnit.KG, durationSeconds = 1530, distance = 5.0, distanceUnit = DistanceUnit.MI))),
                    BackupWorkoutExercise(plank, listOf(SetValues(0.0, WeightUnit.KG, durationSeconds = 90))),
                    BackupWorkoutExercise(press, listOf(SetValues(180.0, WeightUnit.LB, 1.0, 10, machineWeight = 90.0))),
                ),
            ),
            BackupWorkout(
                date = LocalDate.of(2026, 9, 28),
                exercises = listOf(BackupWorkoutExercise(bench, listOf(SetValues(62.5, WeightUnit.KG, 1.0, 8)))),
            ),
        ),
        presets = listOf(
            BackupPreset("Legs", listOf(squat, BackupExercise("Zercher Squat", "Legs"))),
            BackupPreset("Empty day", emptyList()),
        ),
        categories = listOf("Chest", "Back", "Legs", "Core", "Cardio", "Mobility"),
    )

    private fun roundTrip(backup: Backup): ParsedBackup {
        val out = ByteArrayOutputStream()
        BackupSpreadsheet.write(backup, out)
        return BackupSpreadsheet.read(ByteArrayInputStream(out.toByteArray()))
    }

    @Test
    fun roundTripKeepsEverything() {
        val parsed = roundTrip(sample)
        assertEquals(emptyList<String>(), parsed.warnings)
        // Workouts come back oldest first and the library sorted by category; nothing else changes.
        val expected = sample.copy(
            exercises = listOf(cable, running, bench, plank, squat, press, BackupExercise("Zercher Squat", "Legs")),
            workouts = sample.workouts.sortedBy { it.date },
        )
        assertEquals(expected, parsed.backup)
        assertEquals(9, parsed.backup.setCount)
    }

    @Test
    fun setsSheetIsReadableAsAPlainTable() {
        val sheets = BackupSpreadsheet.toSheets(sample)
        assertEquals(listOf("Sets", "Presets", "Exercises", "Categories"), sheets.map { it.name })
        val sets = sheets.first()
        assertEquals(
            listOf(
                "Date", "Exercise", "Category", "Set", "Weight", "Unit", "Ratio", "Calculated Weight", "Reps",
                "Time", "Distance", "Distance Unit", "Type", "Drop", "Machine Weight",
            ),
            sets.header,
        )
        assertTrue(sets.rows.all { it.size == sets.header.size })
        val cableRow = sets.rows.first { (it[1] as Cell.Text).value == cable.name }
        assertEquals(Cell.Number(40.0), cableRow[4])
        assertEquals(Cell.Text("kg"), cableRow[5])
        assertEquals(Cell.Number(0.5), cableRow[6])
        assertEquals(Cell.Number(20.0), cableRow[7]) // calculated weight = 40 × 0.5
        assertEquals(Cell.Number(12.0), cableRow[8])
        assertEquals(Cell.Empty, cableRow[9])
        assertEquals(Cell.Text("Standard"), cableRow[12])
        assertEquals(Cell.Empty, cableRow[13])

        val squatRows = sets.rows.filter { (it[1] as Cell.Text).value == squat.name }
        assertEquals(listOf("Warm-up", "Standard", "To failure", "Standard"), squatRows.map { (it[12] as Cell.Text).value })
        assertEquals(listOf(Cell.Empty, Cell.Empty, Cell.Empty, Cell.Text("Yes")), squatRows.map { it[13] })
        val pressRow = sets.rows.first { (it[1] as Cell.Text).value == press.name }
        assertEquals(Cell.Number(180.0), pressRow[4]) // the whole weight
        assertEquals(Cell.Number(90.0), pressRow[14]) // of which the machine

        val runRow = sets.rows.first { (it[1] as Cell.Text).value == running.name }
        assertEquals(List(4) { Cell.Empty }, runRow.subList(4, 8)) // no weight columns for "No weight"
        assertEquals(Cell.Text("25:30"), runRow[9])
        assertEquals(Cell.Number(5.0), runRow[10])
        assertEquals(Cell.Text("mi"), runRow[11])
    }

    @Test
    fun exerciseTypesAreInferredFromASheetWithoutAnExercisesTab() {
        val parsed = BackupSpreadsheet.fromWorkbook(
            workbook(
                "Sets" to listOf(
                    listOf("Date", "Exercise", "Weight", "Reps", "Time", "Distance", "Distance Unit"),
                    listOf("2026-09-01", "Running", "", "", "25:30", "5", "mi"),
                    listOf("2026-09-01", "Plank", "", "", "1:30", "", ""),
                    listOf("2026-09-01", "Farmer Walk", "40", "", "", "0.05", ""),
                    listOf("2026-09-01", "Squat", "100", "5", "", "", ""),
                    listOf("2026-09-01", "Sled", "20", "", "", "", ""),
                ),
            ),
        )
        assertEquals(listOf("Sets row 6: needs reps, a time or a distance"), parsed.warnings)
        val types = parsed.backup.exercises.associate { it.name to (it.measure to it.weightMode) }
        assertEquals(Measure.DISTANCE_TIME to WeightMode.NONE, types["Running"])
        assertEquals(Measure.TIME to WeightMode.NONE, types["Plank"])
        assertEquals(Measure.DISTANCE to WeightMode.DEFAULT, types["Farmer Walk"])
        assertEquals(Measure.REPS to WeightMode.DEFAULT, types["Squat"])
        val run = parsed.backup.workouts.single().exercises.first().sets.single()
        assertEquals(SetValues(0.0, WeightUnit.KG, durationSeconds = 1530, distance = 5.0, distanceUnit = DistanceUnit.MI), run)
    }

    @Test
    fun exercisesTabOverridesInferenceAndCategoriesTabIsRead() {
        val parsed = BackupSpreadsheet.fromWorkbook(
            workbook(
                "Sets" to listOf(
                    listOf("Date", "Exercise", "Reps", "Time"),
                    listOf("2026-09-01", "Burpees", "", "2:00"),
                ),
                "Exercises" to listOf(
                    listOf("Exercise", "Category", "Measure", "Weight"),
                    listOf("Burpees", "Conditioning", "Time", "n/a"),
                    listOf("Hip Airplane", "Mobility", "sideways", "kg"),
                ),
                "Categories" to listOf(listOf("Category"), listOf("Conditioning"), listOf("Mobility"), listOf("mobility")),
            ),
        )
        assertEquals(listOf("Exercises row 3: unknown measure \"sideways\" (use Reps, Time, Distance or Distance + Time)"), parsed.warnings)
        assertEquals(
            listOf(
                BackupExercise("Burpees", "Conditioning", Measure.TIME, WeightMode.NONE),
                BackupExercise("Hip Airplane", "Mobility", Measure.REPS, WeightMode.KG),
            ),
            parsed.backup.exercises,
        )
        assertEquals(listOf("Conditioning", "Mobility"), parsed.backup.categories)
    }

    private fun workbook(vararg sheets: Pair<String, List<List<String>>>) = linkedMapOf(*sheets)

    @Test
    fun handEditedSheetWithReorderedColumnsAndDefaults() {
        val parsed = BackupSpreadsheet.fromWorkbook(
            workbook(
                "sets" to listOf(
                    listOf(),
                    listOf("reps", " EXERCISE ", "weight", "date", "unit"),
                    listOf("5", "Deadlift", "140", "2026-09-01", ""),
                    listOf("3", "deadlift", "150,5", "2026-09-01", "kgs"),
                    listOf("8", "Pull Up", "", "2026-09-01", ""),
                    listOf("", "", "", "", ""),
                    listOf("10", "Curl", "30", "45901", "lbs"),
                ),
            ),
        )
        assertEquals(emptyList<String>(), parsed.warnings)
        val (sep1, sep2) = parsed.backup.workouts
        assertEquals(LocalDate.of(2025, 9, 1), sep1.date) // serial 45901
        assertEquals(listOf(SetValues(30.0, WeightUnit.LB, 1.0, 10)), sep1.exercises.single().sets)
        assertEquals(LocalDate.of(2026, 9, 1), sep2.date)
        assertEquals(listOf("Deadlift", "Pull Up"), sep2.exercises.map { it.exercise.name })
        assertEquals(
            listOf(SetValues(140.0, WeightUnit.KG, 1.0, 5), SetValues(150.5, WeightUnit.KG, 1.0, 3)),
            sep2.exercises[0].sets,
        )
        assertEquals(listOf(SetValues(0.0, WeightUnit.KG, 1.0, 8)), sep2.exercises[1].sets) // bodyweight
        assertEquals("", sep2.exercises[0].exercise.category)
    }

    @Test
    fun setsWithoutAUnitUseTheOldWorkoutUnitColumnOrTheDefaultUnit() {
        val sheet = workbook(
            "Sets" to listOf(
                listOf("Date", "Exercise", "Weight", "Unit", "Reps", "Workout Unit"),
                listOf("2026-09-01", "Squat", "100", "", "5", "lb"), // an OpenFit 0.3 file: the day was in lb
                listOf("2026-09-01", "Curl", "20", "kg", "10", "lb"), // a set's own unit always wins
                listOf("2026-09-02", "Squat", "60", "", "5", ""),
            ),
        )
        val sets = BackupSpreadsheet.fromWorkbook(sheet, defaultUnit = WeightUnit.LB).backup.workouts
            .flatMap { day -> day.exercises.flatMap { it.sets } }
        assertEquals(
            listOf(SetValues(100.0, WeightUnit.LB, 1.0, 5), SetValues(20.0, WeightUnit.KG, 1.0, 10), SetValues(60.0, WeightUnit.LB, 1.0, 5)),
            sets,
        )
        val inKg = BackupSpreadsheet.fromWorkbook(sheet, defaultUnit = WeightUnit.KG).backup.workouts.last()
        assertEquals(WeightUnit.KG, inKg.exercises.single().sets.single().unit)
    }

    @Test
    fun olderSheetsWithoutTypeDropOrMachineColumnsReadAsStandardSets() {
        val parsed = BackupSpreadsheet.fromWorkbook(
            workbook(
                "Sets" to listOf(
                    listOf("Date", "Exercise", "Weight", "Unit", "Reps"),
                    listOf("2026-09-01", "Leg Press", "150", "kg", "10"),
                ),
                "Exercises" to listOf(listOf("Exercise", "Category", "Measure", "Weight"), listOf("Leg Press", "Legs", "Reps", "Default unit")),
            ),
        )
        assertEquals(emptyList<String>(), parsed.warnings)
        assertEquals(listOf(SetValues(150.0, WeightUnit.KG, 1.0, 10)), parsed.backup.workouts.single().exercises.single().sets)
        assertEquals(false, parsed.backup.exercises.single().machine)
    }

    @Test
    fun handMadeTypeDropAndMachineColumns() {
        val parsed = BackupSpreadsheet.fromWorkbook(
            workbook(
                "Sets" to listOf(
                    listOf("Date", "Exercise", "Weight", "Reps", "Type", "Drop", "Machine Weight"),
                    listOf("2026-09-01", "Hack Squat", "60", "10", "warmup", "", "40"),
                    listOf("2026-09-01", "Hack Squat", "120", "8", "", "", "40"),
                    listOf("2026-09-01", "Hack Squat", "100", "6", "failure", "yes", "40"),
                    listOf("2026-09-01", "Hack Squat", "100", "6", "superset", "", ""),
                    listOf("2026-09-01", "Hack Squat", "100", "6", "", "maybe", ""),
                    listOf("2026-09-01", "Hack Squat", "30", "6", "", "", "40"),
                ),
            ),
        )
        assertEquals(
            listOf(
                "Sets row 5: type must be Warm-up, Standard, To failure or Cool-down (got \"superset\")",
                "Sets row 6: drop must be Yes or left empty (got \"maybe\")",
                "Sets row 7: the machine weight is more than the whole weight",
            ),
            parsed.warnings,
        )
        assertEquals(
            listOf(
                SetValues(60.0, WeightUnit.KG, 1.0, 10, type = SetType.WARMUP, machineWeight = 40.0),
                SetValues(120.0, WeightUnit.KG, 1.0, 8, machineWeight = 40.0),
                SetValues(100.0, WeightUnit.KG, 1.0, 6, type = SetType.FAILURE, drop = true, machineWeight = 40.0),
            ),
            parsed.backup.workouts.single().exercises.single().sets,
        )
        // No Exercises sheet: a machine weight in the sets makes it a machine + plates exercise.
        assertEquals(true, parsed.backup.exercises.single().machine)
    }

    @Test
    fun badRowsAreSkippedWithAReason() {
        val parsed = BackupSpreadsheet.fromWorkbook(
            workbook(
                "Sets" to listOf(
                    listOf("Date", "Exercise", "Weight", "Reps", "Ratio", "Unit"),
                    listOf("yesterday", "Squat", "100", "5", "", ""),
                    listOf("2026-09-30", "", "100", "5", "", ""),
                    listOf("2026-09-30", "Squat", "heavy", "5", "", ""),
                    listOf("2026-09-30", "Squat", "100", "2.5", "", ""),
                    listOf("2026-09-30", "Squat", "100", "5", "0", ""),
                    listOf("2026-09-30", "Squat", "100", "5", "", "stone"),
                    listOf("2026-09-30", "Squat", "100", "5", "2", "lb"),
                ),
            ),
        )
        assertEquals(6, parsed.warnings.size)
        assertTrue(parsed.warnings[0], parsed.warnings[0].startsWith("Sets row 2: couldn't read the date"))
        assertTrue(parsed.warnings[5], parsed.warnings[5].startsWith("Sets row 7: unit must be kg or lb"))
        val squatSets = parsed.backup.workouts.single().exercises.single().sets
        assertEquals(listOf(SetValues(100.0, WeightUnit.LB, 2.0, 5)), squatSets)
    }

    @Test
    fun missingRequiredColumnsIsAnError() {
        val error = assertThrows(SpreadsheetFormatException::class.java) {
            BackupSpreadsheet.fromWorkbook(workbook("Sets" to listOf(listOf("Date", "Exercise", "Weight"))))
        }
        assertTrue(error.message!!, error.message!!.contains("Reps"))

        assertThrows(SpreadsheetFormatException::class.java) {
            BackupSpreadsheet.fromWorkbook(workbook("Notes" to listOf(listOf("Hello"))))
        }
    }

    @Test
    fun presetsAreOrderedByTheOrderColumn() {
        val parsed = BackupSpreadsheet.fromWorkbook(
            workbook(
                "Sets" to listOf(listOf("Date", "Exercise", "Weight", "Reps")),
                "Presets" to listOf(
                    listOf("Preset", "Order", "Exercise", "Category"),
                    listOf("Push", "2", "Dips", "Chest"),
                    listOf("Push", "1", "Bench", "Chest"),
                    listOf("push", "", "Pushdown", "Triceps"),
                    listOf("", "1", "Orphan", ""),
                ),
            ),
        )
        val push = parsed.backup.presets.single()
        assertEquals("Push", push.name)
        assertEquals(listOf("Bench", "Dips", "Pushdown"), push.exercises.map { it.name })
        assertEquals(listOf("Presets row 5: no preset name"), parsed.warnings)
    }

    @Test
    fun parsesUnitsAndDatesLeniently() {
        assertEquals(WeightUnit.LB, BackupSpreadsheet.parseUnit(" Pounds "))
        assertEquals(WeightUnit.KG, BackupSpreadsheet.parseUnit("KG"))
        assertEquals(null, BackupSpreadsheet.parseUnit("st"))
        assertEquals(LocalDate.of(2026, 9, 30), BackupSpreadsheet.parseDate("2026-09-30T08:00:00"))
        assertEquals(LocalDate.of(2026, 9, 30), BackupSpreadsheet.parseDate("46295"))
        assertEquals(null, BackupSpreadsheet.parseDate("-3"))
        assertEquals(null, BackupSpreadsheet.parseDate("30/09/2026"))
    }
}
