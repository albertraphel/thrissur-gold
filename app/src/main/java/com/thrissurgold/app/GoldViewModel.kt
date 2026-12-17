package com.thrissurgold.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val snapshot: Snapshot? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val fromCache: Boolean = false,
)

class GoldViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) {
                runCatching { Repository.readCache(getApplication<Application>().cacheDir)?.let(Repository::parse) }.getOrNull()
            }
            if (cached != null) _state.value = UiState(cached, loading = true, fromCache = true)
            refresh()
        }
    }

    fun refresh() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            val dir = getApplication<Application>().cacheDir
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = Repository.download(BuildConfig.DATA_URL)
                    val snap = Repository.parse(json)
                    Repository.writeCache(dir, json)
                    snap
                }
            }
            _state.value = result.fold(
                onSuccess = { UiState(it, loading = false) },
                onFailure = { _state.value.copy(loading = false, error = "Could not refresh. Showing last saved prices.") },
            )
        }
    }
}
