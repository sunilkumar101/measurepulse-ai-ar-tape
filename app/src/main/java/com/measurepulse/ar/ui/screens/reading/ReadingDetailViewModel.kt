package com.measurepulse.ar.ui.screens.reading

import android.content.Context
import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.measurepulse.ar.data.RoomScanRepository
import com.measurepulse.ar.data.UserPreferencesRepository
import com.measurepulse.ar.data.export.ExportLibrary
import com.measurepulse.ar.data.local.RoomScanEntity
import com.measurepulse.ar.domain.math.FractionPrecision
import com.measurepulse.ar.domain.math.UnitSystem
import com.measurepulse.ar.ui.screens.shareText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class ReadingUiState(
    val loading: Boolean = true,
    /** Null after loading = deleted. */
    val scan: RoomScanEntity? = null,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val precision: FractionPrecision = FractionPrecision.SIXTEENTH,
)

@HiltViewModel
class ReadingDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val repo: RoomScanRepository,
    prefs: UserPreferencesRepository,
) : ViewModel() {
    private val id: Long = savedState.get<Long>("scanId") ?: -1L

    val state = combine(repo.observeScan(id), prefs.preferences) { scan, p ->
        ReadingUiState(loading = false, scan = scan, unitSystem = p.unitSystem, precision = p.fractionPrecision)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReadingUiState())

    fun rename(title: String) = viewModelScope.launch { repo.rename(id, title) }
    fun delete() = viewModelScope.launch { repo.delete(id) }

    fun shareIntent(): Intent? = state.value.run {
        scan?.let { ExportLibrary.shareReading(context, it.shareText(unitSystem, precision), File(it.imageKey).takeIf { f -> f.isAbsolute }) }
    }
}
