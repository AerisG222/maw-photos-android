package us.mikeandwan.photos.ui.screens.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import us.mikeandwan.photos.data.repository.CategoryPreferenceRepository
import us.mikeandwan.photos.data.repository.CategoryRepository
import us.mikeandwan.photos.data.repository.ErrorRepository
import us.mikeandwan.photos.domain.models.Category
import us.mikeandwan.photos.domain.models.CategoryPreference
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.MediaFilters
import us.mikeandwan.photos.domain.models.filteredCategoriesBy

data class CategoriesUiState(
    val year: Int? = null,
    val categories: List<Category> = emptyList(),
    val isRefreshing: Boolean = false,
    val preferences: CategoryPreference = CategoryPreference(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val invalidYearMostRecent: Int? = null,
    val filters: MediaFilters = MediaFilters(),
)

@HiltViewModel
class CategoriesViewModel
    @Inject
    constructor(
        private val categoryRepository: CategoryRepository,
        private val categoryPreferenceRepository: CategoryPreferenceRepository,
        private val errorRepository: ErrorRepository,
    ) : ViewModel() {
        private val _year = MutableStateFlow<Int?>(null)
        private val _isRefreshing = MutableStateFlow(false)

        @OptIn(ExperimentalCoroutinesApi::class)
        private val categories = _year
            .flatMapLatest { year ->
                if (year != null) {
                    categoryRepository.getCategories(year)
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, WhileSubscribed(5000), emptyList())

        val uiState: StateFlow<CategoriesUiState>

        init {
            viewModelScope.launch { categoryRepository.ensureYears() }

            // whichever year is picked has its categories fetched if they have not been yet - a
            // change of year abandons the last one's fetch rather than waiting on it
            viewModelScope.launch {
                _year
                    .filterNotNull()
                    .collectLatest { year -> categoryRepository.ensureCategories(year) }
            }

            viewModelScope.launch {
                categoryRepository
                    .getYears()
                    .collect { years ->
                        if (_year.value == null && years.isNotEmpty()) {
                            setYear(years.max())
                        }
                    }
            }

            uiState = combine(
                categoryRepository.getYears(),
                categories,
                _year,
                _isRefreshing,
                categoryPreferenceRepository.getCategoryPreference(),
            ) { years, categories, year, isRefreshing, preferences ->
                var isLoading = true
                var invalidYearMostRecent: Int? = null

                if (year == null) {
                    if (years.isNotEmpty()) setYear(years.max())
                } else {
                    isLoading = categories.isEmpty()
                    if (years.isNotEmpty() && !years.contains(year)) {
                        invalidYearMostRecent = years.max()
                    }
                }

                CategoriesUiState(
                    year = year,
                    categories = categories.filteredCategoriesBy(preferences.filters),
                    filters = preferences.filters,
                    isRefreshing = isRefreshing,
                    preferences = preferences,
                    isLoading = isLoading,
                    invalidYearMostRecent = invalidYearMostRecent,
                )
            }.stateIn(viewModelScope, WhileSubscribed(5000), CategoriesUiState())
        }

        fun setYear(year: Int?) {
            _year.update { year }
        }

        fun setFilters(filters: MediaFilters) {
            viewModelScope.launch {
                categoryPreferenceRepository.setFilters(filters)
            }
        }

        // the saved category is updated by the call itself, and the grid follows from there
        fun toggleFavorite(category: Category) {
            viewModelScope.launch {
                categoryRepository.setFavorite(category.id, !category.isFavorite)
            }
        }

        fun refreshCategories() {
            viewModelScope.launch {
                _isRefreshing.update { true }

                val status = categoryRepository.loadUpdatedCategories()

                _isRefreshing.update { false }

                when (status) {
                    is ExternalCallStatus.Success -> {
                        val msg = when (status.result.count()) {
                            0 -> "No updates available"
                            1 -> "1 category updated"
                            else -> "${status.result.count()} categories updated"
                        }

                        errorRepository.showError(msg)
                    }

                    is ExternalCallStatus.Error -> {
                        Timber.e(status.cause, status.message)

                        errorRepository.showError("There was an error loading categories")
                    }
                }
            }
        }
    }
