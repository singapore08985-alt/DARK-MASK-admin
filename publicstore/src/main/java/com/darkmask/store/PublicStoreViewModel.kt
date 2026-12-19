package com.darkmask.store

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PublicStoreUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val publishedApps: List<StoreApp> = emptyList(),
    val featuredApps: List<StoreApp> = emptyList(),
    val categories: List<StoreCategory> = emptyList(),
    val settings: StoreSettings = StoreSettings(),
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val isRealtime: Boolean = false
) {
  val filteredApps: List<StoreApp>
    get() = publishedApps.filter { app ->
      val matchCat = selectedCategory == "All" ||
          app.category.equals(selectedCategory, ignoreCase = true)
      val q = searchQuery.trim().lowercase()
      val matchQuery = q.isEmpty() ||
          app.name.lowercase().contains(q) ||
          app.description.lowercase().contains(q) ||
          app.category.lowercase().contains(q)
      matchCat && matchQuery
    }
}

class PublicStoreViewModel(
    private val repository: PublicStoreRepository = PublicStoreRepository()
) : ViewModel() {

  private val _uiState = MutableStateFlow(PublicStoreUiState())
  val uiState: StateFlow<PublicStoreUiState> = _uiState.asStateFlow()

  private var syncJob: Job? = null

  init {
    refresh()
  }

  fun refresh() {
    syncJob?.cancel()
    _uiState.update { it.copy(isLoading = true, error = null) }
    syncJob = viewModelScope.launch {
      repository.observeStore().collect { result ->
        result.fold(
            onSuccess = { payload ->
              _uiState.update {
                it.copy(
                    isLoading = false,
                    error = null,
                    publishedApps = payload.publishedApps,
                    featuredApps = payload.featuredApps,
                    categories = payload.categories,
                    settings = payload.settings,
                    isRealtime = payload.realtimeConnected
                )
              }
            },
            onFailure = { ex ->
              _uiState.update {
                it.copy(
                    isLoading = false,
                    error = ex.localizedMessage ?: "Unable to connect to store."
                )
              }
            }
        )
      }
    }
  }

  fun selectCategory(category: String) {
    _uiState.update { it.copy(selectedCategory = category) }
  }

  fun updateSearch(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  class Factory(private val repository: PublicStoreRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return PublicStoreViewModel(repository) as T
    }
  }
}
