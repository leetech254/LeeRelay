package com.leetec.relay.ui.messages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leetec.relay.database.LocalSmsStore
import com.leetec.relay.dtos.SmsMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MessagesState(
    val messages: List<SmsMessage> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val filter: String = "all",
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val total: Int = 0
)

const val EVENTS_FILTER = "events"

class MessagesViewModel(app: Application) : AndroidViewModel(app) {
    private val context = getApplication<Application>().applicationContext
    private val _state = MutableStateFlow(MessagesState())
    val state: StateFlow<MessagesState> = _state.asStateFlow()

    init { fetchMessages() }

    fun setFilter(filter: String) {
        _state.update { it.copy(filter = filter, currentPage = 1) }
        fetchMessages()
    }

    fun refresh() = fetchMessages()
    fun loadMore() = Unit

    private fun fetchMessages() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val messages = LocalSmsStore.get(context).list(_state.value.filter)
                _state.update {
                    it.copy(messages = messages, isLoading = false, isLoadingMore = false,
                        total = messages.size, totalPages = 1, currentPage = 1)
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, isLoadingMore = false, error = "Could not read local message history") }
            }
        }
    }
}
