package com.eplico.openfit.ui.log

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eplico.openfit.core.DistanceUnit
import com.eplico.openfit.core.Durations
import com.eplico.openfit.core.Measure
import com.eplico.openfit.core.DropSets
import com.eplico.openfit.core.SetType
import com.eplico.openfit.core.SetValues
import com.eplico.openfit.core.Trophy
import com.eplico.openfit.core.WeightMath
import com.eplico.openfit.core.WeightMode
import com.eplico.openfit.core.WeightUnit
import com.eplico.openfit.data.Exercise
import com.eplico.openfit.data.HistorySet
import com.eplico.openfit.data.SettingsRepository
import com.eplico.openfit.data.UserSettings
import com.eplico.openfit.data.WorkoutEntryWithWorkout
import com.eplico.openfit.data.WorkoutRepository
import com.eplico.openfit.data.values
import com.eplico.openfit.ui.common.describe
import com.eplico.openfit.ui.common.shortLabel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseLogViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: WorkoutRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val entryId: Long = checkNotNull(savedStateHandle.get<Long>("workoutExerciseId"))

    /** The exercise-in-workout being logged, with its workout (date) and sets. */
    var entry by mutableStateOf<WorkoutEntryWithWorkout?>(null)
        private set

    /** True once the entry has been removed elsewhere; the screen should close. */
    var closed by mutableStateOf(false)
        private set

    val settings: StateFlow<UserSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    private val exerciseId = repository.observeEntry(entryId)
        .map { it?.exercise?.id }
        .filterNotNull()
        .distinctUntilChanged()

    val history: StateFlow<List<HistorySet>> = exerciseId
        .flatMapLatest { repository.observeHistory(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Trophies for every set of this exercise (today's and the history's), keyed by set id. */
    val trophies: StateFlow<Map<Long, Trophy>> = exerciseId
        .flatMapLatest { repository.observeTrophies(setOf(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    // ---- Entry form ----

    /** The weight, or for a machine + plates exercise just the plates. */
    var weightText by mutableStateOf("")
        private set
    /** The machine's own weight, for a machine + plates exercise. */
    var machineText by mutableStateOf("")
        private set
    var setType by mutableStateOf(SetType.STANDARD)
        private set
    /** True when the set being entered is a drop set of the one before it. */
    var drop by mutableStateOf(false)
        private set
    var ratioText by mutableStateOf(WeightMath.format(WeightMath.DEFAULT_RATIO))
        private set
    var repsText by mutableStateOf("")
        private set
    var minutesText by mutableStateOf("")
        private set
    var secondsText by mutableStateOf("")
        private set
    var distanceText by mutableStateOf("")
        private set
    var distanceUnit by mutableStateOf(DistanceUnit.KM)
        private set

    /** Set currently loaded into the form for editing, or null when adding a new set. */
    var editingSetId by mutableStateOf<Long?>(null)
        private set

    /** Explains where the prefilled numbers came from, e.g. "From Sep 28: 60 kg × 8 reps". */
    var prefillNote by mutableStateOf<String?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /**
     * Unit of the weight being entered. Starts as the last set's unit (or the exercise's setting /
     * the default unit), and switching it only relabels the number: nothing typed is converted.
     */
    var weightUnit by mutableStateOf(WeightUnit.KG)
        private set

    val exercise: Exercise? get() = entry?.exercise
    val measure: Measure get() = exercise?.measure ?: Measure.REPS
    val weightMode: WeightMode get() = exercise?.weightMode ?: WeightMode.DEFAULT

    /** Unit the weight is entered in, or null when this exercise has no weight. */
    val unit: WeightUnit? get() = if (weightMode.tracksWeight) weightUnit else null

    /** True when the weight is entered as machine + plates. */
    val usesMachine: Boolean get() = exercise?.machine == true && weightMode.tracksWeight

    val plates: Double? get() = if (weightText.isBlank()) 0.0 else WeightMath.parse(weightText)?.takeIf { it >= 0.0 }
    val machineWeight: Double?
        get() = if (!usesMachine || machineText.isBlank()) 0.0 else WeightMath.parse(machineText)?.takeIf { it >= 0.0 }

    /** The whole weight loaded: the machine plus the plates, or just the weight. */
    val weight: Double?
        get() {
            val p = plates ?: return null
            val m = machineWeight ?: return null
            return WeightMath.round(p + m, 3)
        }

    /** A drop set needs a set before it to drop from. */
    val canDrop: Boolean
        get() {
            val sets = entry?.sets.orEmpty()
            val editing = editingSetId ?: return sets.isNotEmpty()
            return sets.indexOfFirst { it.id == editing } > 0
        }
    val ratio: Double? get() = WeightMath.parse(ratioText)?.takeIf { it > 0.0 }
    val reps: Int? get() = if (repsText.isBlank()) 0 else repsText.toIntOrNull()?.takeIf { it >= 0 }
    val durationSeconds: Int?
        get() {
            val minutes = if (minutesText.isBlank()) 0 else minutesText.toIntOrNull()?.takeIf { it >= 0 } ?: return null
            val seconds = if (secondsText.isBlank()) 0 else secondsText.toIntOrNull()?.takeIf { it >= 0 } ?: return null
            return minutes * 60 + seconds
        }
    val distance: Double? get() = if (distanceText.isBlank()) 0.0 else WeightMath.parse(distanceText)?.takeIf { it >= 0.0 }

    /** weight × ratio, or null while either field is invalid. */
    val calculatedWeight: Double?
        get() {
            val w = weight ?: return null
            val r = ratio ?: return null
            return WeightMath.calculatedWeight(w, r)
        }

    /** "5:06 /km" while both distance and time are filled in. */
    val pace: String?
        get() = Durations.pace(durationSeconds ?: 0, distance ?: 0.0, distanceUnit)

    init {
        viewModelScope.launch {
            repository.observeEntry(entryId).collect { loaded ->
                if (loaded == null) {
                    if (entry != null) closed = true
                    return@collect
                }
                val firstLoad = entry == null
                if (firstLoad) {
                    val prefs = settingsRepository.current()
                    weightUnit = loaded.exercise.weightMode.unitFor(prefs.defaultUnit) ?: prefs.defaultUnit
                    distanceUnit = prefs.distanceUnit
                }
                entry = loaded.copy(sets = loaded.sets.sortedBy { it.position })
                if (firstLoad) prefill(loaded)
                if (editingSetId != null && loaded.sets.none { it.id == editingSetId }) editingSetId = null
            }
        }
    }

    private suspend fun prefill(loaded: WorkoutEntryWithWorkout) {
        val last = repository.lastSet(loaded.exercise.id, loaded.workout.date)
        if (last == null) {
            prefillNote = null
            return
        }
        fillForm(last.set.values)
        prefillNote = if (last.date == loaded.workout.date) {
            null
        } else {
            "From ${last.date.shortLabel()}: ${loaded.exercise.describe(last.set.values)}"
        }
    }

    /**
     * Loads [values] into the form exactly as they were logged, units included. A set loaded to edit
     * keeps its type and drop mark; a set copied from history starts as a standard set.
     */
    private fun fillForm(values: SetValues, editing: Boolean = false) {
        fillWeight(values)
        setType = if (editing) values.type else SetType.STANDARD
        drop = editing && values.drop
        ratioText = WeightMath.format(values.ratio, 3)
        repsText = values.reps.takeIf { it > 0 }?.toString() ?: ""
        setTime(values.durationSeconds)
        distanceText = values.distance.takeIf { it > 0.0 }?.let { WeightMath.format(it) } ?: ""
        if (measure.usesDistance) distanceUnit = values.distanceUnit
        error = null
    }

    /** The weight fields from [values]: machine and plates apart for a machine + plates exercise. */
    private fun fillWeight(values: SetValues) {
        if (values.weight > 0.0) weightUnit = values.unit
        if (usesMachine) {
            machineText = values.machineWeight.takeIf { it > 0.0 }?.let { WeightMath.format(it) } ?: ""
            weightText = values.plateWeight.takeIf { it > 0.0 }?.let { WeightMath.format(it) } ?: ""
        } else {
            weightText = if (values.weight > 0.0) WeightMath.format(values.weight) else ""
        }
    }

    fun onWeightChange(text: String) = edit { weightText = text }

    fun onMachineChange(text: String) = edit { machineText = text }

    fun selectSetType(type: SetType) = edit { setType = type }

    /**
     * Turns the drop mark on or off. Turning it on for a new set also takes about 20% off the set
     * before it (off the plates, for machine + plates), rounded to the weight step.
     */
    fun toggleDrop() = edit {
        if (drop) {
            drop = false
            return@edit
        }
        if (!canDrop) return@edit
        drop = true
        if (editingSetId != null) return@edit
        val previous = entry?.sets?.lastOrNull()?.values ?: return@edit
        if (!weightMode.tracksWeight || previous.weight <= 0.0) return@edit
        val step = settings.value.increment(previous.unit)
        fillWeight(
            if (usesMachine) {
                previous.copy(weight = previous.machineWeight + DropSets.nextWeight(previous.plateWeight, step))
            } else {
                previous.copy(weight = DropSets.nextWeight(previous.weight, step))
            },
        )
    }

    fun onRatioChange(text: String) = edit { ratioText = text }

    fun onRepsChange(text: String) = edit { repsText = text }

    fun onMinutesChange(text: String) = edit { minutesText = text }

    fun onSecondsChange(text: String) = edit { secondsText = text.take(2) }

    private fun setTime(totalSeconds: Int) {
        minutesText = if (totalSeconds > 0) (totalSeconds / 60).toString() else ""
        secondsText = if (totalSeconds > 0) (totalSeconds % 60).toString().padStart(2, '0') else ""
    }

    fun onDistanceChange(text: String) = edit { distanceText = text }

    /** Relabels the distance being entered; the number stays as typed. */
    fun onDistanceUnitChange(target: DistanceUnit) = edit { distanceUnit = target }

    private inline fun edit(block: () -> Unit) {
        block()
        error = null
    }

    fun stepMachine(direction: Int) = edit {
        val step = settings.value.increment(unit ?: return@edit)
        val next = ((WeightMath.parse(machineText) ?: 0.0) + direction * step).coerceAtLeast(0.0)
        machineText = if (next == 0.0) "" else WeightMath.format(WeightMath.round(next, 3))
    }

    fun stepWeight(direction: Int) = edit {
        val step = settings.value.increment(unit ?: return@edit)
        val next = ((WeightMath.parse(weightText) ?: 0.0) + direction * step).coerceAtLeast(0.0)
        weightText = WeightMath.format(WeightMath.round(next, 3))
    }

    fun stepRatio(direction: Int) = edit {
        val next = (WeightMath.parse(ratioText) ?: WeightMath.DEFAULT_RATIO) + direction * RATIO_STEP
        if (next > 0.0) ratioText = WeightMath.format(next, 3)
    }

    fun setRatio(value: Double) = edit { ratioText = WeightMath.format(value, 3) }

    fun stepReps(direction: Int) = edit {
        val next = ((repsText.toIntOrNull() ?: 0) + direction).coerceAtLeast(0)
        repsText = if (next == 0) "" else next.toString()
    }

    fun stepTime(direction: Int) = edit {
        val step = if (measure == Measure.TIME) 15 else 30
        setTime(((durationSeconds ?: 0) + direction * step).coerceAtLeast(0))
    }

    fun stepDistance(direction: Int) = edit {
        val current = WeightMath.parse(distanceText) ?: 0.0
        // Metres go up by 10 m to 100 m, then 50 m; km and miles by 0.1 to 1, then 0.5.
        val (fine, coarse, switchAt) = if (distanceUnit == DistanceUnit.M) Triple(10.0, 50.0, 100.0) else Triple(0.1, 0.5, 1.0)
        val step = if (current < switchAt || (current == switchAt && direction < 0)) fine else coarse
        val next = WeightMath.round((current + direction * step).coerceAtLeast(0.0), 2)
        distanceText = if (next == 0.0) "" else WeightMath.format(next)
    }

    fun clearForm() {
        weightText = ""
        machineText = ""
        setType = SetType.STANDARD
        drop = false
        ratioText = WeightMath.format(WeightMath.DEFAULT_RATIO)
        repsText = ""
        minutesText = ""
        secondsText = ""
        distanceText = ""
        editingSetId = null
        prefillNote = null
        error = null
    }

    fun save() {
        val current = entry ?: return
        val values = buildSet() ?: return
        val editing = editingSetId?.let { id -> current.sets.firstOrNull { it.id == id } }
        viewModelScope.launch {
            if (editing != null) {
                repository.updateSet(editing, values)
                editingSetId = null
            } else {
                repository.addSet(entryId, values)
            }
        }
        // A drop mark is for one set; tap Drop set again for the next drop. The set type carries on.
        drop = false
        prefillNote = null
    }

    /** Validates the form for this exercise's type; sets [error] and returns null when something is missing. */
    private fun buildSet(): SetValues? {
        val tracksWeight = weightMode.tracksWeight
        val w = if (tracksWeight) weight else 0.0
        val r = if (tracksWeight) ratio else WeightMath.DEFAULT_RATIO
        val n = if (measure.usesReps) reps else 0
        val t = if (measure.usesTime) durationSeconds else 0
        val d = if (measure.usesDistance) distance else 0.0
        error = when {
            tracksWeight && machineWeight == null -> "Enter a valid machine weight"
            w == null -> if (usesMachine) "Enter a valid plate weight" else "Enter a valid weight"
            r == null -> "Ratio must be greater than 0"
            n == null -> "Reps must be a whole number"
            t == null -> "Enter the time in minutes and seconds"
            d == null -> "Enter a valid distance"
            measure == Measure.REPS && n == 0 -> "Enter how many reps"
            measure == Measure.TIME && t == 0 -> "Enter a time"
            measure == Measure.DISTANCE && d == 0.0 -> "Enter a distance"
            measure == Measure.DISTANCE_TIME && d == 0.0 && t == 0 -> "Enter a distance or a time"
            else -> null
        }
        if (w == null || r == null || n == null || t == null || d == null || error != null) return null
        return SetValues(
            weight = w,
            unit = weightUnit,
            ratio = r,
            reps = n,
            durationSeconds = t,
            distance = d,
            distanceUnit = if (measure.usesDistance) distanceUnit else DistanceUnit.KM,
            type = setType,
            drop = drop && canDrop,
            machineWeight = if (tracksWeight && usesMachine) machineWeight ?: 0.0 else 0.0,
        )
    }

    /** Tapping a set loads it into the form for editing; tapping it again goes back to adding. */
    fun toggleSelect(setId: Long) {
        val current = entry ?: return
        if (editingSetId == setId) {
            editingSetId = null
            return
        }
        val set = current.sets.firstOrNull { it.id == setId } ?: return
        editingSetId = setId
        fillForm(set.values, editing = true)
        prefillNote = null
    }

    fun cancelEdit() {
        editingSetId = null
    }

    fun deleteEditingSet() {
        val id = editingSetId ?: return
        editingSetId = null
        viewModelScope.launch { repository.deleteSet(id) }
    }

    /** Relabels the weight being entered; the number stays as typed. */
    fun setUnit(unit: WeightUnit) = edit { weightUnit = unit }

    companion object {
        const val RATIO_STEP = 0.25
        val QUICK_RATIOS = listOf(0.5, 1.0, 2.0)
    }
}
