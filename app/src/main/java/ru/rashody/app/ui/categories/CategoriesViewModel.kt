package ru.rashody.app.ui.categories

import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.rashody.app.AppContainer
import ru.rashody.app.FinansApp
import ru.rashody.app.data.db.CategoryCount
import ru.rashody.app.data.db.CategoryColorPresets
import ru.rashody.app.data.db.entity.Category
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Категория со счётчиком операций. */
data class CategoryItem(
    val category: Category,
    val usage: Int
)

/** Состояние диалога редактирования категории (id == null — создание). */
data class CategoryEditState(
    val id: Long?,
    val name: String,
    val emoji: String,
    val color: Int,
    val usage: Int
)

class CategoriesViewModel(private val container: AppContainer) : ViewModel() {

    val items: StateFlow<List<CategoryItem>> = combine(
        container.categoryRepository.observeAll(),
        container.expenseRepository.observeCategoryCounts()
    ) { categories, counts: List<CategoryCount> ->
        val countById = counts.associate { it.categoryId to it.count }
        categories
            .map { CategoryItem(it, countById[it.id] ?: 0) }
            .sortedBy { it.category.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _editState = MutableStateFlow<CategoryEditState?>(null)
    val editState: StateFlow<CategoryEditState?> = _editState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun openNew() {
        _editState.value = CategoryEditState(
            id = null,
            name = "",
            emoji = "",
            color = CategoryColorPresets.first(),
            usage = 0
        )
    }

    fun openEdit(item: CategoryItem) {
        _editState.value = CategoryEditState(
            id = item.category.id,
            name = item.category.name,
            emoji = item.category.emoji,
            color = item.category.color,
            usage = item.usage
        )
    }

    fun closeEdit() {
        _editState.value = null
    }

    fun updateName(value: String) {
        _editState.value = _editState.value?.copy(name = value.take(40))
    }

    fun updateEmoji(value: String) {
        _editState.value = _editState.value?.copy(emoji = value.take(4))
    }

    fun updateColor(color: Int) {
        _editState.value = _editState.value?.copy(color = color)
    }

    fun save() {
        val state = _editState.value ?: return
        val name = state.name.trim()
        if (name.isEmpty()) {
            _message.value = "Введите название категории"
            return
        }
        val emoji = state.emoji.trim().ifEmpty { "📦" }
        viewModelScope.launch {
            try {
                if (state.id == null) {
                    container.categoryRepository.add(
                        Category(name = name, color = state.color, emoji = emoji)
                    )
                } else {
                    container.categoryRepository.update(
                        Category(
                            id = state.id,
                            name = name,
                            color = state.color,
                            emoji = emoji
                        )
                    )
                }
                _editState.value = null
            } catch (e: SQLiteConstraintException) {
                _message.value = "Категория «$name» уже существует"
            }
        }
    }

    fun delete() {
        val state = _editState.value ?: return
        if (state.id != null && state.usage == 0) {
            viewModelScope.launch {
                container.categoryRepository.delete(
                    Category(id = state.id, name = state.name, color = state.color, emoji = state.emoji)
                )
                _editState.value = null
            }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as FinansApp
                CategoriesViewModel(app.container)
            }
        }
    }
}
