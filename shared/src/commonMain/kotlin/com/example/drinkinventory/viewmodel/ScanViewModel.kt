package com.example.drinkinventory.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.model.PickupOutcome
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ScanUiState {
    /** Camera is armed: the next QR code seen will be processed. */
    data object Ready : ScanUiState

    /** A code was accepted and is being saved; all other frames are ignored. */
    data object Processing : ScanUiState

    /** Showing the result; nothing is scanned until the user taps "Scan next". */
    data class Result(val outcome: PickupOutcome) : ScanUiState
}

/**
 * The camera reports the same QR code many times per second. To count each
 * deliberate scan exactly once, this ViewModel works like a one-shot switch:
 *
 *   Ready --(first QR frame)--> Processing --(saved)--> Result --(Scan next)--> Ready
 *
 * Only the Ready -> Processing transition accepts a code, and it uses
 * compareAndSet so two frames can never both get through.
 */
class ScanViewModel(
    private val repository: DrinkRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<ScanUiState>(ScanUiState.Ready)
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    /**
     * One-time event per finished scan (used to play a beep). A Channel is used instead of
     * state so the sound plays exactly once and is not replayed when the screen is reopened.
     */
    private val _scanCompleted = Channel<PickupOutcome>(Channel.BUFFERED)
    val scanCompleted: Flow<PickupOutcome> = _scanCompleted.receiveAsFlow()

    fun onQrCodeDetected(rawValue: String) {
        if (!_state.compareAndSet(ScanUiState.Ready, ScanUiState.Processing)) return

        viewModelScope.launch {
            val outcome = repository.recordPickup(rawValue)
            _state.value = ScanUiState.Result(outcome)
            _scanCompleted.trySend(outcome)
        }
    }

    /** User explicitly starts the next scan. */
    fun scanNext() {
        if (_state.value is ScanUiState.Result) _state.value = ScanUiState.Ready
    }
}
