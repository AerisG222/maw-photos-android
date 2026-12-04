package us.mikeandwan.photos.ui.screens.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import us.mikeandwan.photos.data.repository.CategoryRepository
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaFilters
import us.mikeandwan.photos.domain.models.filteredBy

/**
 * One category and its media, read from the repository rather than copied out of it - so the grid
 * and the pager over the same category are looking at the one list, and a favorite toggled in
 * either is already true in the other.
 */
abstract class BaseCategoryViewModel(
    private val categoryRepository: CategoryRepository,
    categoryId: Uuid,
) : ViewModel() {
    val category = categoryRepository
        .getCategory(categoryId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val media = categoryRepository
        .getMedia(categoryId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _filters = MutableStateFlow(MediaFilters())
    val filters = _filters.asStateFlow()

    // what next, previous and the slideshow walk as well as what the grid draws, so stepping through
    // a filtered category cannot land on something the filter left out
    val filteredMedia = combine(media, filters) { media, filters -> media.filteredBy(filters) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch { categoryRepository.ensureCategory(categoryId) }
        viewModelScope.launch { categoryRepository.loadMedia(categoryId) }
    }

    protected fun applyFilters(filters: MediaFilters) {
        _filters.update { filters }
    }

    protected fun updateMedia(updated: Media) {
        categoryRepository.updateMedia(updated)
    }
}
