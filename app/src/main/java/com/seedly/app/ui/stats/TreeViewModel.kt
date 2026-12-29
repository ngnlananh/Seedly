package com.seedly.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seedly.app.data.xp.XpAwarder
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
internal class TreeViewModel @Inject constructor(
    xp: XpAwarder
) : ViewModel() {
    /** Tổng XP tích lũy; null khi chưa đọc xong để cây không nháy sai giai đoạn lúc mở. */
    val totalXp: StateFlow<Int?> = xp.total
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
