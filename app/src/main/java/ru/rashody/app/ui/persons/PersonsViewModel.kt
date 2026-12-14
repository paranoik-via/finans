package ru.rashody.app.ui.persons

import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.rashody.app.AppContainer
import ru.rashody.app.FinansApp
import ru.rashody.app.data.db.PersonCount
import ru.rashody.app.data.db.entity.Person
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Человек со счётчиком расходов и планов, где он отмечен. */
data class PersonItem(
    val person: Person,
    val usage: Int
)

/** Состояние диалога редактирования человека (id == null — создание). */
data class PersonEditState(
    val id: Long?,
    val name: String,
    val emoji: String,
    val usage: Int
)

class PersonsViewModel(private val container: AppContainer) : ViewModel() {

    val items: StateFlow<List<PersonItem>> = combine(
        container.personRepository.observeAll(),
        container.expenseRepository.observePersonCounts(),
        container.plannedRepository.observePersonCounts()
    ) { persons, expenseCounts, planCounts ->
        val expenseById = expenseCounts.associate { it.personId to it.count }
        val planById = planCounts.associate { it.personId to it.count }
        persons
            .map { PersonItem(it, (expenseById[it.id] ?: 0) + (planById[it.id] ?: 0)) }
            .sortedBy { it.person.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _editState = MutableStateFlow<PersonEditState?>(null)
    val editState: StateFlow<PersonEditState?> = _editState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun openNew() {
        _editState.value = PersonEditState(id = null, name = "", emoji = "", usage = 0)
    }

    fun openEdit(item: PersonItem) {
        _editState.value = PersonEditState(
            id = item.person.id,
            name = item.person.name,
            emoji = item.person.emoji,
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

    fun save() {
        val state = _editState.value ?: return
        val name = state.name.trim()
        if (name.isEmpty()) {
            _message.value = "Введите имя человека"
            return
        }
        val emoji = state.emoji.trim().ifEmpty { "👤" }
        viewModelScope.launch {
            try {
                if (state.id == null) {
                    container.personRepository.add(Person(name = name, emoji = emoji))
                } else {
                    container.personRepository.update(
                        Person(id = state.id, name = name, emoji = emoji)
                    )
                }
                _editState.value = null
            } catch (e: SQLiteConstraintException) {
                _message.value = "Человек «$name» уже существует"
            }
        }
    }

    fun delete() {
        val state = _editState.value ?: return
        if (state.id != null && state.usage == 0) {
            viewModelScope.launch {
                container.personRepository.delete(
                    Person(id = state.id, name = state.name, emoji = state.emoji)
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
                PersonsViewModel(app.container)
            }
        }
    }
}
