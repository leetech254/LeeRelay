package com.leetec.relay.ui.messages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leetec.relay.database.LocalSmsStore
import com.leetec.relay.dtos.SmsMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val HISTORY_PAGE_SIZE = 200

data class MessagesState(
    val messages: List<SmsMessage> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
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
    private var refreshJob: Job? = null

    init { fetchMessages(clearFirst = true) }

    fun setFilter(filter: String) {
        if (filter == _state.value.filter) return
        _state.update { it.copy(filter = filter, messages = emptyList(), currentPage = 1) }
        if (filter == EVENTS_FILTER) return
        fetchMessages(clearFirst = true)
    }

    fun refresh() {
        if (_state.value.filter == EVENTS_FILTER || _state.value.isRefreshing) return
        fetchMessages(clearFirst = false)
    }

    fun loadMore() {
        val current = _state.value
        if (current.filter == EVENTS_FILTER || current.isLoading || current.isRefreshing || current.isLoadingMore || current.currentPage >= current.totalPages) return
        val nextPage = current.currentPage + 1
        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val store = LocalSmsStore.get(context)
                val page = store.list(current.filter, HISTORY_PAGE_SIZE, (nextPage - 1) * HISTORY_PAGE_SIZE)
                _state.update { state ->
                    val known = state.messages.asSequence().map { it.id }.toHashSet()
                    state.copy(
                        messages = state.messages + page.filterNot { it.id in known },
                        currentPage = nextPage,
                        isLoadingMore = false,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingMore = false, error = "Could not load more local message history") }
            }
        }
    }

    private fun fetchMessages(clearFirst: Boolean) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            _state.update {
                it.copy(
                    isLoading = clearFirst && it.messages.isEmpty(),
                    isRefreshing = !clearFirst,
                    error = null
                )
            }
            try {
                val store = LocalSmsStore.get(context)
                val filter = _state.value.filter
                val loadedRows = _state.value.messages.size.coerceAtLeast(HISTORY_PAGE_SIZE)
                val (firstPage, total) = withContext(Dispatchers.IO) {
                    store.list(filter, loadedRows) to store.count(filter)
                }
                _state.update {
                    val loadedPages = maxOf(1, (firstPage.size + HISTORY_PAGE_SIZE - 1) / HISTORY_PAGE_SIZE)
                    it.copy(
                        // Replacing the currently loaded page keeps each row's key stable while
                        // applying sent/delivered/failed callback updates in place.
                        messages = firstPage,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        currentPage = loadedPages,
                        totalPages = maxOf(1, (total + HISTORY_PAGE_SIZE - 1) / HISTORY_PAGE_SIZE),
                        total = total,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        error = if (it.messages.isEmpty()) "Could not read local message history" else null
                    )
                }
            }
        }
    }
}
