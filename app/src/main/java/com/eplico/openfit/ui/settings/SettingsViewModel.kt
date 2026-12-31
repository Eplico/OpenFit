package com.eplico.openfit.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eplico.openfit.core.AccentColor
import com.eplico.openfit.core.DistanceUnit
import com.eplico.openfit.core.Trophy
import com.eplico.openfit.core.WeightUnit
import com.eplico.openfit.data.AppUpdater
import com.eplico.openfit.data.BackupManager
import com.eplico.openfit.data.ImportResult
import com.eplico.openfit.data.PreparedImport
import com.eplico.openfit.data.ReleaseInfo
import com.eplico.openfit.data.SettingsRepository
import com.eplico.openfit.data.UserSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek

/** Where checking for and installing an update has got to. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object NoReleases : UpdateState

    /** [needsPermission]: Android first needs OpenFit allowed to install apps (the page was opened). */
    data class Available(val release: ReleaseInfo, val needsPermission: Boolean = false) : UpdateState
    data class Downloading(val release: ReleaseInfo, val percent: Int) : UpdateState
    data class Failed(val message: String, val release: ReleaseInfo? = null) : UpdateState
}

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val backups: BackupManager,
    private val updater: AppUpdater,
) : ViewModel() {
    val settings: StateFlow<UserSettings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setDefaultUnit(unit: WeightUnit) {
        viewModelScope.launch { repository.setDefaultUnit(unit) }
    }

    fun setWeekStart(day: DayOfWeek) {
        viewModelScope.launch { repository.setWeekStart(day) }
    }

    fun setIncrement(unit: WeightUnit, value: Double) {
        viewModelScope.launch { repository.setIncrement(unit, value) }
    }

    fun setDistanceUnit(unit: DistanceUnit) {
        viewModelScope.launch { repository.setDistanceUnit(unit) }
    }

    fun setAccent(accent: AccentColor) {
        viewModelScope.launch { repository.setAccent(accent) }
    }

    fun setWeeklyGoal(goal: Int) {
        viewModelScope.launch { repository.setWeeklyGoal(goal) }
    }

    /** Null puts the trophy back to its default colour. */
    fun setTrophyColor(trophy: Trophy, argb: Int?) {
        viewModelScope.launch { repository.setTrophyColor(trophy, argb) }
    }

    fun resetTrophyColors() {
        viewModelScope.launch { repository.resetTrophyColors() }
    }

    // ---- App updates ----

    val currentVersion: String get() = updater.currentVersion

    var update by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    /** Something for the screen to open: Android's installer, or the page that allows installs. */
    var launch by mutableStateOf<Intent?>(null)
        private set

    fun checkForUpdates() {
        if (update == UpdateState.Checking || update is UpdateState.Downloading) return
        update = UpdateState.Checking
        viewModelScope.launch {
            update = try {
                val release = updater.latestRelease()
                when {
                    release == null -> UpdateState.NoReleases
                    updater.isNewer(release) -> UpdateState.Available(release)
                    else -> UpdateState.UpToDate
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateState.Failed("Couldn't check for updates: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    /** Downloads the available release and opens the installer, which updates OpenFit in place. */
    fun installUpdate() {
        val release = when (val state = update) {
            is UpdateState.Available -> state.release
            is UpdateState.Failed -> state.release
            else -> null
        } ?: return
        if (!updater.canInstall()) {
            update = UpdateState.Available(release, needsPermission = true)
            launch = updater.allowInstallsIntent()
            return
        }
        update = UpdateState.Downloading(release, 0)
        viewModelScope.launch {
            try {
                val apk = updater.download(release) { progress ->
                    val percent = (progress * 100).toInt()
                    if ((update as? UpdateState.Downloading)?.percent != percent) update = UpdateState.Downloading(release, percent)
                }
                update = UpdateState.Available(release)
                launch = updater.installIntent(apk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                update = UpdateState.Failed("Download failed: ${e.message ?: e.javaClass.simpleName}", release)
            }
        }
    }

    fun launchHandled() {
        launch = null
    }

    // ---- Spreadsheet export / import ----

    /** True while an export or import is running. */
    var busy by mutableStateOf(false)
        private set

    /** One-off snackbar text. */
    var message by mutableStateOf<String?>(null)
        private set

    /** Set when an import finishes; the screen shows a summary dialog. */
    var importResult by mutableStateOf<ImportResult?>(null)
        private set

    /** A read spreadsheet that uses categories the app doesn't have; the screen asks what to do. */
    var pendingImport by mutableStateOf<PreparedImport?>(null)
        private set

    /** Set when a spreadsheet is ready to hand to the share sheet. */
    var shareUri by mutableStateOf<Uri?>(null)
        private set

    fun suggestedFileName(): String = backups.suggestedFileName()

    fun exportTo(uri: Uri) = runTask("Export failed") {
        val sets = backups.exportTo(uri)
        message = if (sets == 1) "Saved a spreadsheet with 1 set" else "Saved a spreadsheet with $sets sets"
    }

    fun share() = runTask("Couldn't create the spreadsheet") {
        shareUri = backups.exportForSharing()
    }

    fun importFrom(uri: Uri) = runTask("Import failed") {
        val prepared = backups.prepareImport(uri)
        if (prepared.unknownCategories.isEmpty()) {
            importResult = backups.commitImport(prepared, addUnknownCategories = true)
        } else {
            pendingImport = prepared
        }
    }

    /** Finishes a [pendingImport]: create its new categories, or file those exercises under "Other". */
    fun resolvePendingImport(addUnknownCategories: Boolean) {
        val prepared = pendingImport ?: return
        pendingImport = null
        runTask("Import failed") { importResult = backups.commitImport(prepared, addUnknownCategories) }
    }

    fun cancelPendingImport() {
        pendingImport = null
    }

    fun messageShown() {
        message = null
    }

    fun shareHandled() {
        shareUri = null
    }

    fun importResultShown() {
        importResult = null
    }

    private fun runTask(failure: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "$failure: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }
}
