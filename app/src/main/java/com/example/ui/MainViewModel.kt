package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ChatDetails
import com.example.data.ChatFilter
import com.example.data.ChatMessage
import com.example.data.ChatSummary
import com.example.data.ChatTypeKind
import com.example.data.ComposerContext
import com.example.data.TelegramAuthState
import com.example.data.TelegramConnectionState
import com.example.data.TelegramRepository
import com.example.data.TelegramUser
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    CHATS,
    CONTACTS,
    SETTINGS,
}

class MainViewModel(
    private val repository: TelegramRepository,
    private val themePreferences: ThemePreferences,
) : ViewModel() {

    val authState: StateFlow<TelegramAuthState> = repository.authState
    val authBusy: StateFlow<Boolean> = repository.authBusy
    val connectionState: StateFlow<TelegramConnectionState> = repository.connectionState
    val currentUser: StateFlow<TelegramUser?> = repository.currentUser
    val contacts: StateFlow<List<TelegramUser>> = repository.contacts
    val searchResults: StateFlow<List<ChatSummary>> = repository.searchResults
    val activeMessages: StateFlow<List<ChatMessage>> = repository.activeMessages
    val activeChatDetails: StateFlow<ChatDetails?> = repository.activeChatDetails
    val activeTypingText: StateFlow<String> = repository.activeTypingText
    val isLoadingMoreMessages: StateFlow<Boolean> = repository.isLoadingMoreMessages
    val storageSummary: StateFlow<String?> = repository.storageSummary

    val themeMode: StateFlow<ThemeMode> = themePreferences.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeMode.DARK,
    )

    private val _selectedTab = MutableStateFlow(MainTab.CHATS)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedChatId = MutableStateFlow<Long?>(null)
    val selectedChatId: StateFlow<Long?> = _selectedChatId.asStateFlow()

    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    val chatFilter: StateFlow<ChatFilter> = _chatFilter.asStateFlow()

    private val _chatSearchQuery = MutableStateFlow("")
    val chatSearchQuery: StateFlow<String> = _chatSearchQuery.asStateFlow()

    private val _contactsSearchQuery = MutableStateFlow("")
    val contactsSearchQuery: StateFlow<String> = _contactsSearchQuery.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _composerContext = MutableStateFlow(ComposerContext())
    val composerContext: StateFlow<ComposerContext> = _composerContext.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var searchJob: Job? = null
    private var lastTypingSentMs: Long = 0L

    val filteredChats: StateFlow<List<ChatSummary>> = combine(
        repository.chats,
        _chatFilter,
        _chatSearchQuery,
    ) { chats, filter, query ->
        val q = query.trim().lowercase()
        chats.filter { chat ->
            val matchesFilter = when (filter) {
                ChatFilter.ALL -> true
                ChatFilter.UNREAD -> chat.unreadCount > 0 || chat.unreadMentionCount > 0
                ChatFilter.PEOPLE -> chat.typeKind == ChatTypeKind.PRIVATE || chat.typeKind == ChatTypeKind.SECRET
                ChatFilter.GROUPS -> chat.typeKind == ChatTypeKind.BASIC_GROUP || chat.typeKind == ChatTypeKind.SUPERGROUP
                ChatFilter.CHANNELS -> chat.typeKind == ChatTypeKind.CHANNEL
            }
            val matchesQuery = q.isEmpty() ||
                chat.title.lowercase().contains(q) ||
                chat.lastMessageText.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val filteredContacts: StateFlow<List<TelegramUser>> = combine(
        repository.contacts,
        _contactsSearchQuery,
    ) { list, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) list
        else list.filter { u ->
            u.fullName.lowercase().contains(q) ||
                u.username.lowercase().contains(q) ||
                u.phoneNumber.lowercase().contains(q)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val totalUnreadCount: StateFlow<Int> = combine(repository.chats) { arr ->
        arr.first().count { !it.isMuted && it.unreadCount > 0 }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
    )

    init {
        viewModelScope.launch {
            repository.errorEvents.collect { msg ->
                _snackbarEvents.tryEmit(msg)
            }
        }
    }

    // ---- Navigation ----

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        if (tab == MainTab.SETTINGS) {
            viewModelScope.launch { repository.refreshStorageStats() }
        } else if (tab == MainTab.CONTACTS) {
            viewModelScope.launch { repository.loadContacts() }
        }
    }

    fun openChat(chatId: Long) {
        _composerContext.value = ComposerContext()
        _selectedChatId.value = chatId
        repository.openChat(chatId)
    }

    fun closeChat() {
        _selectedChatId.value = null
        _composerContext.value = ComposerContext()
        repository.closeActiveChat()
    }

    fun openChatWithUser(userId: Long) {
        viewModelScope.launch {
            val chatId = repository.openChatWithUser(userId)
            if (chatId != null) {
                _selectedTab.value = MainTab.CHATS
                openChat(chatId)
            }
        }
    }

    // ---- Auth ----

    fun clearAuthError() {
        _authError.value = null
    }

    fun retryInitialize() {
        _authError.value = null
        repository.startClient()
    }

    fun submitPhone(fullPhone: String) {
        _authError.value = null
        viewModelScope.launch {
            val res = repository.submitPhoneNumber(fullPhone)
            res.onFailure { _authError.value = it.message ?: "Invalid phone number." }
        }
    }

    fun submitCode(code: String) {
        _authError.value = null
        viewModelScope.launch {
            val res = repository.submitAuthCode(code)
            res.onFailure { _authError.value = it.message ?: "Incorrect verification code." }
        }
    }

    fun resendCode() {
        _authError.value = null
        viewModelScope.launch {
            val res = repository.resendAuthCode()
            res.onSuccess { _snackbarEvents.tryEmit("Verification code resent") }
                .onFailure { _authError.value = it.message ?: "Could not resend code." }
        }
    }

    fun submitPassword(password: String) {
        _authError.value = null
        viewModelScope.launch {
            val res = repository.submitPassword(password)
            res.onFailure { _authError.value = it.message ?: "Incorrect password." }
        }
    }

    fun submitRegistration(firstName: String, lastName: String) {
        _authError.value = null
        viewModelScope.launch {
            val res = repository.submitRegistration(firstName, lastName)
            res.onFailure { _authError.value = it.message ?: "Could not complete registration." }
        }
    }

    fun editPhoneNumber() {
        _authError.value = null
        repository.editPhoneNumber()
    }

    fun logOut() {
        _selectedChatId.value = null
        repository.logOut()
    }

    // ---- Search & Filters ----

    fun setChatFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun setChatSearchQuery(query: String) {
        _chatSearchQuery.value = query
        triggerGlobalSearch(query)
    }

    fun setContactsSearchQuery(query: String) {
        _contactsSearchQuery.value = query
        triggerGlobalSearch(query)
    }

    private fun triggerGlobalSearch(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            searchJob = viewModelScope.launch { repository.searchChatsAndUsers("") }
            return
        }
        searchJob = viewModelScope.launch {
            delay(320L)
            repository.searchChatsAndUsers(query)
        }
    }

    fun refreshChats() {
        viewModelScope.launch {
            repository.loadMoreChats(limit = 50)
        }
    }

    fun addContact(phone: String, firstName: String, lastName: String) {
        viewModelScope.launch {
            val res = repository.addContact(phone, firstName, lastName)
            res.onSuccess { _snackbarEvents.tryEmit("Contact saved") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Failed to add contact") }
        }
    }

    // ---- Messaging ----

    fun loadOlderMessages() {
        val chatId = _selectedChatId.value ?: return
        val oldestId = activeMessages.value.lastOrNull()?.id ?: return
        if (isLoadingMoreMessages.value) return
        viewModelScope.launch {
            repository.loadChatHistory(chatId, fromMessageId = oldestId, limit = 35)
        }
    }

    fun sendText(text: String) {
        val chatId = _selectedChatId.value ?: return
        val ctx = _composerContext.value
        val editing = ctx.editingMessage
        if (editing != null) {
            repository.editMessage(chatId, editing.id, text)
            _composerContext.value = ComposerContext()
        } else {
            repository.sendTextMessage(chatId, text, ctx.replyToMessage?.id)
            _composerContext.value = ComposerContext()
        }
    }

    fun sendPhoto(uri: Uri, caption: String = "") {
        val chatId = _selectedChatId.value ?: return
        val replyId = _composerContext.value.replyToMessage?.id
        repository.sendPhotoMessage(chatId, uri, caption, replyId)
        _composerContext.value = ComposerContext()
    }

    fun notifyTyping() {
        val chatId = _selectedChatId.value ?: return
        val now = System.currentTimeMillis()
        if (now - lastTypingSentMs > 4000L) {
            lastTypingSentMs = now
            repository.sendTypingAction(chatId)
        }
    }

    fun startReply(message: ChatMessage) {
        _composerContext.value = ComposerContext(replyToMessage = message)
    }

    fun startEdit(message: ChatMessage) {
        _composerContext.value = ComposerContext(editingMessage = message)
    }

    fun clearComposerContext() {
        _composerContext.value = ComposerContext()
    }

    fun deleteMessage(message: ChatMessage, revoke: Boolean = true) {
        repository.deleteMessage(message.chatId, message.id, revoke)
    }

    fun toggleMute(chatId: Long) {
        repository.toggleChatMute(chatId)
    }

    fun markChatRead(chatId: Long) {
        repository.markChatAsRead(chatId)
    }

    // ---- Settings ----

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
        }
    }

    fun updateProfile(firstName: String, lastName: String, bio: String) {
        viewModelScope.launch {
            val res = repository.updateProfile(firstName, lastName, bio)
            res.onSuccess { _snackbarEvents.tryEmit("Profile updated") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not update profile") }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val res = repository.clearCache()
            res.onSuccess { size -> _snackbarEvents.tryEmit("Storage optimized ($size)") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not clear cache") }
        }
    }

    class Factory(
        private val repository: TelegramRepository,
        private val themePreferences: ThemePreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, themePreferences) as T
        }
    }
}
