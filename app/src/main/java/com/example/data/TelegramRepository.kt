package com.example.data

import android.content.Context
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class TdApiException(val code: Int, override val message: String) : Exception(message)

class TelegramRepository(private val context: Context) : Client.ResultHandler {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var client: Client? = null
    private val credentials = TelegramCredentialsProvider.load()

    private val usersMap = ConcurrentHashMap<Long, TdApi.User>()
    private val chatsMap = ConcurrentHashMap<Long, TdApi.Chat>()
    private val mainOrderMap = ConcurrentHashMap<Long, Long>()
    private val pinnedChatIds = ConcurrentHashMap.newKeySet<Long>()
    private val filePaths = ConcurrentHashMap<Int, String>()
    private val requestedFileDownloads = ConcurrentHashMap.newKeySet<Int>()
    private val chatMessagesMap = ConcurrentHashMap<Long, ConcurrentHashMap<Long, TdApi.Message>>()
    private val typingActionsMap = ConcurrentHashMap<Long, String>()
    private val typingClearJobs = ConcurrentHashMap<Long, Job>()
    private val basicGroupsMap = ConcurrentHashMap<Long, TdApi.BasicGroup>()
    private val supergroupsMap = ConcurrentHashMap<Long, TdApi.Supergroup>()

    private var activeChatId: Long? = null
    private var currentUserId: Long = 0L
    private var lastSubmittedPhone: String = ""
    private var debounceChatsJob: Job? = null

    private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
    val authState: StateFlow<TelegramAuthState> = _authState.asStateFlow()

    private val _connectionState = MutableStateFlow(TelegramConnectionState.CONNECTING)
    val connectionState: StateFlow<TelegramConnectionState> = _connectionState.asStateFlow()

    private val _currentUser = MutableStateFlow<TelegramUser?>(null)
    val currentUser: StateFlow<TelegramUser?> = _currentUser.asStateFlow()

    private val _chats = MutableStateFlow<List<ChatSummary>>(emptyList())
    val chats: StateFlow<List<ChatSummary>> = _chats.asStateFlow()

    private val _contacts = MutableStateFlow<List<TelegramUser>>(emptyList())
    val contacts: StateFlow<List<TelegramUser>> = _contacts.asStateFlow()

    private val _searchResults = MutableStateFlow<List<ChatSummary>>(emptyList())
    val searchResults: StateFlow<List<ChatSummary>> = _searchResults.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val activeMessages: StateFlow<List<ChatMessage>> = _activeMessages.asStateFlow()

    private val _activeChatDetails = MutableStateFlow<ChatDetails?>(null)
    val activeChatDetails: StateFlow<ChatDetails?> = _activeChatDetails.asStateFlow()

    private val _activeTypingText = MutableStateFlow("")
    val activeTypingText: StateFlow<String> = _activeTypingText.asStateFlow()

    private val _isLoadingMoreMessages = MutableStateFlow(false)
    val isLoadingMoreMessages: StateFlow<Boolean> = _isLoadingMoreMessages.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _storageSummary = MutableStateFlow<String?>(null)
    val storageSummary: StateFlow<String?> = _storageSummary.asStateFlow()

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val errorEvents: SharedFlow<String> = _errorEvents.asSharedFlow()

    val isCredentialsConfigured: Boolean
        get() = credentials.isConfigured

    init {
        startClient()
    }

    fun startClient() {
        if (!credentials.isConfigured) {
            _authState.value = TelegramAuthState.CredentialsMissing
            return
        }
        if (client != null) return
        _authState.value = TelegramAuthState.Initializing
        try {
            val newClient = Client.create(
                this,
                { e -> emitError(e?.message ?: "TDLib update error") },
                { e -> emitError(e?.message ?: "TDLib error") },
            )
            client = newClient
            newClient.send(TdApi.SetLogVerbosityLevel(1), null)
        } catch (t: Throwable) {
            _authState.value = TelegramAuthState.FatalError(
                t.message ?: "Unable to initialize Telegram native library.",
            )
        }
    }

    override fun onResult(obj: TdApi.Object?) {
        if (obj == null) return
        when (obj) {
            is TdApi.UpdateAuthorizationState -> handleAuthorizationState(obj.authorizationState)
            is TdApi.UpdateConnectionState -> handleConnectionState(obj.state)
            is TdApi.UpdateNewChat -> {
                val chat = obj.chat
                chatsMap[chat.id] = chat
                updatePositions(chat.id, chat.positions)
                requestAvatarDownload(chat.photo?.small)
                scheduleChatsRefresh()
            }
            is TdApi.UpdateChatTitle -> {
                chatsMap[obj.chatId]?.let { it.title = obj.title }
                scheduleChatsRefresh()
                refreshActiveChatDetailsIfNeeded(obj.chatId)
            }
            is TdApi.UpdateChatPhoto -> {
                chatsMap[obj.chatId]?.let { it.photo = obj.photo }
                requestAvatarDownload(obj.photo?.small)
                scheduleChatsRefresh()
                refreshActiveChatDetailsIfNeeded(obj.chatId)
            }
            is TdApi.UpdateChatLastMessage -> {
                chatsMap[obj.chatId]?.let {
                    it.lastMessage = obj.lastMessage
                    updatePositions(obj.chatId, obj.positions)
                }
                scheduleChatsRefresh()
            }
            is TdApi.UpdateChatPosition -> {
                chatsMap[obj.chatId]?.let { updateSinglePosition(obj.chatId, obj.position) }
                scheduleChatsRefresh()
            }
            is TdApi.UpdateChatReadInbox -> {
                chatsMap[obj.chatId]?.let {
                    it.lastReadInboxMessageId = obj.lastReadInboxMessageId
                    it.unreadCount = obj.unreadCount
                }
                scheduleChatsRefresh()
            }
            is TdApi.UpdateChatReadOutbox -> {
                chatsMap[obj.chatId]?.let {
                    it.lastReadOutboxMessageId = obj.lastReadOutboxMessageId
                }
                scheduleChatsRefresh()
                if (activeChatId == obj.chatId) {
                    emitActiveMessages(obj.chatId)
                }
            }
            is TdApi.UpdateChatUnreadMentionCount -> {
                chatsMap[obj.chatId]?.let {
                    it.unreadMentionCount = obj.unreadMentionCount
                }
                scheduleChatsRefresh()
            }
            is TdApi.UpdateChatNotificationSettings -> {
                chatsMap[obj.chatId]?.let {
                    it.notificationSettings = obj.notificationSettings
                }
                scheduleChatsRefresh()
                refreshActiveChatDetailsIfNeeded(obj.chatId)
            }
            is TdApi.UpdateChatAction -> handleChatAction(obj)
            is TdApi.UpdateNewMessage -> {
                val msg = obj.message
                val chatMap = chatMessagesMap.getOrPut(msg.chatId) { ConcurrentHashMap() }
                chatMap[msg.id] = msg
                requestMessageMediaDownload(msg)
                if (activeChatId == msg.chatId) {
                    emitActiveMessages(msg.chatId)
                    markMessagesRead(msg.chatId, listOf(msg.id))
                }
            }
            is TdApi.UpdateMessageSendSucceeded -> {
                val msg = obj.message
                val chatMap = chatMessagesMap.getOrPut(msg.chatId) { ConcurrentHashMap() }
                chatMap.remove(obj.oldMessageId)
                chatMap[msg.id] = msg
                if (activeChatId == msg.chatId) {
                    emitActiveMessages(msg.chatId)
                }
            }
            is TdApi.UpdateMessageSendFailed -> {
                val msg = obj.message
                val chatMap = chatMessagesMap.getOrPut(msg.chatId) { ConcurrentHashMap() }
                chatMap.remove(obj.oldMessageId)
                chatMap[msg.id] = msg
                if (activeChatId == msg.chatId) {
                    emitActiveMessages(msg.chatId)
                }
                emitError(obj.error?.message ?: "Message failed to send")
            }
            is TdApi.UpdateMessageContent -> {
                chatMessagesMap[obj.chatId]?.get(obj.messageId)?.let { existing ->
                    existing.content = obj.newContent
                    requestMessageMediaDownload(existing)
                }
                if (activeChatId == obj.chatId) {
                    emitActiveMessages(obj.chatId)
                }
                scheduleChatsRefresh()
            }
            is TdApi.UpdateMessageEdited -> {
                chatMessagesMap[obj.chatId]?.get(obj.messageId)?.let { existing ->
                    existing.editDate = obj.editDate
                }
                if (activeChatId == obj.chatId) {
                    emitActiveMessages(obj.chatId)
                }
            }
            is TdApi.UpdateDeleteMessages -> {
                if (obj.isPermanent) {
                    chatMessagesMap[obj.chatId]?.let { map ->
                        obj.messageIds.forEach { map.remove(it) }
                    }
                    if (activeChatId == obj.chatId) {
                        emitActiveMessages(obj.chatId)
                    }
                }
            }
            is TdApi.UpdateUser -> {
                val user = obj.user
                usersMap[user.id] = user
                requestAvatarDownload(user.profilePhoto?.small)
                if (user.id == currentUserId) {
                    publishCurrentUser(user)
                }
                scheduleChatsRefresh()
                activeChatId?.let { refreshActiveChatDetailsIfNeeded(it) }
            }
            is TdApi.UpdateUserStatus -> {
                usersMap[obj.userId]?.let { user ->
                    user.status = obj.status
                    if (user.id == currentUserId) publishCurrentUser(user)
                }
                scheduleChatsRefresh()
                activeChatId?.let { refreshActiveChatDetailsIfNeeded(it) }
            }
            is TdApi.UpdateBasicGroup -> {
                basicGroupsMap[obj.basicGroup.id] = obj.basicGroup
                activeChatId?.let { refreshActiveChatDetailsIfNeeded(it) }
            }
            is TdApi.UpdateSupergroup -> {
                supergroupsMap[obj.supergroup.id] = obj.supergroup
                activeChatId?.let { refreshActiveChatDetailsIfNeeded(it) }
            }
            is TdApi.UpdateFile -> {
                val file = obj.file
                val path = TdMessageMapper.validPath(file)
                if (path != null) {
                    filePaths[file.id] = path
                    scheduleChatsRefresh()
                    if (currentUserId != 0L) {
                        usersMap[currentUserId]?.let { me ->
                            if (me.profilePhoto?.small?.id == file.id) {
                                publishCurrentUser(me)
                            }
                        }
                    }
                    activeChatId?.let { id ->
                        emitActiveMessages(id)
                        refreshActiveChatDetailsIfNeeded(id)
                    }
                }
            }
        }
    }

    private fun handleAuthorizationState(state: TdApi.AuthorizationState?) {
        _authBusy.value = false
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                val baseDir = File(context.filesDir, "tdlib")
                val params = TdApi.SetTdlibParameters().apply {
                    useTestDc = false
                    databaseDirectory = baseDir.absolutePath
                    filesDirectory = File(baseDir, "files").absolutePath
                    databaseEncryptionKey = ByteArray(0)
                    useFileDatabase = true
                    useChatInfoDatabase = true
                    useMessageDatabase = true
                    useSecretChats = true
                    apiId = credentials.apiId
                    apiHash = credentials.apiHash
                    systemLanguageCode = Locale.getDefault().language.ifBlank { "en" }
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android" }
                    systemVersion = "Android ${Build.VERSION.RELEASE}"
                    applicationVersion = "1.0.0"
                }
                client?.send(params) { res ->
                    if (res is TdApi.Error) {
                        _authState.value = TelegramAuthState.FatalError(res.message)
                    }
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _authState.value = TelegramAuthState.WaitPhoneNumber
            }
            is TdApi.AuthorizationStateWaitCode -> {
                val codeInfo = state.codeInfo
                _authState.value = TelegramAuthState.WaitCode(
                    phoneNumber = codeInfo?.phoneNumber.orEmpty().ifBlank { lastSubmittedPhone },
                    deliveryDescription = TdMessageMapper.describeCodeType(codeInfo?.type),
                    codeLength = TdMessageMapper.extractCodeLength(codeInfo?.type),
                    canResend = codeInfo?.nextType != null,
                )
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TelegramAuthState.WaitPassword(
                    passwordHint = state.passwordHint.orEmpty(),
                    hasRecoveryEmail = state.hasRecoveryEmailAddress,
                )
            }
            is TdApi.AuthorizationStateWaitRegistration -> {
                _authState.value = TelegramAuthState.WaitRegistration
            }
            is TdApi.AuthorizationStateReady -> {
                _authState.value = TelegramAuthState.Ready
                scope.launch {
                    loadInitialAccountData()
                }
            }
            is TdApi.AuthorizationStateLoggingOut -> {
                _authState.value = TelegramAuthState.LoggingOut
            }
            is TdApi.AuthorizationStateClosed -> {
                _authState.value = TelegramAuthState.Closed
                clearSessionCaches()
                client = null
                startClient()
            }
            else -> Unit
        }
    }

    private fun handleConnectionState(state: TdApi.ConnectionState?) {
        _connectionState.value = when (state) {
            is TdApi.ConnectionStateReady -> TelegramConnectionState.READY
            is TdApi.ConnectionStateUpdating -> TelegramConnectionState.UPDATING
            is TdApi.ConnectionStateWaitingForNetwork -> TelegramConnectionState.WAITING_NETWORK
            else -> TelegramConnectionState.CONNECTING
        }
    }

    private fun handleChatAction(update: TdApi.UpdateChatAction) {
        val chat = chatsMap[update.chatId] ?: return
        val isGroup = chat.type !is TdApi.ChatTypePrivate && chat.type !is TdApi.ChatTypeSecret
        val senderName = resolveSenderName(update.senderId)
        val desc = TdMessageMapper.describeChatAction(update.action, senderName, isGroup)

        typingClearJobs.remove(update.chatId)?.cancel()
        if (desc.isBlank()) {
            typingActionsMap.remove(update.chatId)
        } else {
            typingActionsMap[update.chatId] = desc
            typingClearJobs[update.chatId] = scope.launch {
                delay(5500L)
                typingActionsMap.remove(update.chatId)
                scheduleChatsRefresh()
                if (activeChatId == update.chatId) {
                    _activeTypingText.value = ""
                }
            }
        }
        scheduleChatsRefresh()
        if (activeChatId == update.chatId) {
            _activeTypingText.value = desc
        }
    }

    private suspend fun loadInitialAccountData() {
        val meResult = sendSuspend(TdApi.GetMe())
        if (meResult is TdApi.User) {
            currentUserId = meResult.id
            usersMap[meResult.id] = meResult
            requestAvatarDownload(meResult.profilePhoto?.small)
            publishCurrentUser(meResult)
            loadCurrentUserBio()
        }
        loadMoreChats(limit = 50)
        loadContacts()
    }

    private suspend fun loadCurrentUserBio() {
        if (currentUserId == 0L) return
        val fullInfo = sendSuspend(TdApi.GetUserFullInfo(currentUserId))
        if (fullInfo is TdApi.UserFullInfo) {
            val bioText = fullInfo.bio?.text.orEmpty()
            usersMap[currentUserId]?.let { user ->
                publishCurrentUser(user, bioOverride = bioText)
            }
        }
    }

    private fun publishCurrentUser(user: TdApi.User, bioOverride: String? = null) {
        val avatarId = user.profilePhoto?.small?.id ?: 0
        val existingBio = bioOverride ?: _currentUser.value?.bio.orEmpty()
        val (online, statusText) = TdMessageMapper.mapUserStatus(user.status, user.type is TdApi.UserTypeBot)
        _currentUser.value = TelegramUser(
            id = user.id,
            firstName = user.firstName.orEmpty(),
            lastName = user.lastName.orEmpty(),
            username = user.usernames?.activeUsernames?.firstOrNull().orEmpty(),
            phoneNumber = user.phoneNumber.orEmpty(),
            bio = existingBio,
            avatarFileId = avatarId,
            avatarPath = filePaths[avatarId] ?: TdMessageMapper.validPath(user.profilePhoto?.small),
            isOnline = online,
            lastSeenText = statusText,
            isVerified = TdMessageMapper.isVerified(user),
            isBot = user.type is TdApi.UserTypeBot,
            isContact = user.isContact,
        )
    }

    // ---- Auth Actions ----

    suspend fun submitPhoneNumber(phone: String): Result<Unit> {
        _authBusy.value = true
        lastSubmittedPhone = phone.trim()
        val res = sendSuspend(TdApi.SetAuthenticationPhoneNumber(lastSubmittedPhone, null))
        _authBusy.value = false
        return if (res is TdApi.Error) {
            Result.failure(TdApiException(res.code, res.message))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun submitAuthCode(code: String): Result<Unit> {
        _authBusy.value = true
        val res = sendSuspend(TdApi.CheckAuthenticationCode(code.trim()))
        _authBusy.value = false
        return if (res is TdApi.Error) {
            Result.failure(TdApiException(res.code, res.message))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun resendAuthCode(): Result<Unit> {
        _authBusy.value = true
        val res = sendSuspend(TdApi.ResendAuthenticationCode(null))
        _authBusy.value = false
        return if (res is TdApi.Error) {
            Result.failure(TdApiException(res.code, res.message))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun submitPassword(password: String): Result<Unit> {
        _authBusy.value = true
        val res = sendSuspend(TdApi.CheckAuthenticationPassword(password))
        _authBusy.value = false
        return if (res is TdApi.Error) {
            Result.failure(TdApiException(res.code, res.message))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun submitRegistration(firstName: String, lastName: String): Result<Unit> {
        _authBusy.value = true
        val res = sendSuspend(TdApi.RegisterUser(firstName.trim(), lastName.trim(), false))
        _authBusy.value = false
        return if (res is TdApi.Error) {
            Result.failure(TdApiException(res.code, res.message))
        } else {
            Result.success(Unit)
        }
    }

    fun editPhoneNumber() {
        client?.send(TdApi.Close(), null)
    }

    fun logOut() {
        client?.send(TdApi.LogOut(), null)
    }

    // ---- Chats & Contacts ----

    suspend fun loadMoreChats(limit: Int = 50) {
        val req = TdApi.LoadChats(TdApi.ChatListMain(), limit)
        sendSuspend(req)
        scheduleChatsRefresh()
    }

    suspend fun loadContacts() {
        val res = sendSuspend(TdApi.GetContacts())
        if (res is TdApi.Users) {
            val list = mutableListOf<TelegramUser>()
            for (id in res.userIds) {
                val user = usersMap[id] ?: (sendSuspend(TdApi.GetUser(id)) as? TdApi.User)?.also {
                    usersMap[it.id] = it
                    requestAvatarDownload(it.profilePhoto?.small)
                }
                if (user != null) list.add(user.toDomainUser())
            }
            _contacts.value = list.sortedWith(
                compareByDescending<TelegramUser> { it.isOnline }.thenBy { it.fullName.lowercase() },
            )
        }
    }

    suspend fun searchChatsAndUsers(query: String) {
        val q = query.trim()
        if (q.isEmpty()) {
            _searchResults.value = emptyList()
            return
        }
        val results = mutableListOf<ChatSummary>()
        val seenIds = mutableSetOf<Long>()

        val localRes = sendSuspend(TdApi.SearchChats(q, null, 20))
        if (localRes is TdApi.Chats) {
            localRes.chatIds.forEach { id ->
                chatsMap[id]?.let { chat ->
                    if (seenIds.add(chat.id)) results.add(buildChatSummary(chat))
                }
            }
        }

        val publicRes = sendSuspend(TdApi.SearchPublicChats(q, null))
        if (publicRes is TdApi.Chats) {
            publicRes.chatIds.forEach { id ->
                val chat = chatsMap[id] ?: (sendSuspend(TdApi.GetChat(id)) as? TdApi.Chat)?.also {
                    chatsMap[it.id] = it
                    requestAvatarDownload(it.photo?.small)
                }
                if (chat != null && seenIds.add(chat.id)) {
                    results.add(buildChatSummary(chat))
                }
            }
        }
        _searchResults.value = results
    }

    suspend fun openChatWithUser(userId: Long): Long? {
        val res = sendSuspend(TdApi.CreatePrivateChat(userId, false))
        return if (res is TdApi.Chat) {
            chatsMap[res.id] = res
            requestAvatarDownload(res.photo?.small)
            scheduleChatsRefresh()
            res.id
        } else {
            emitError((res as? TdApi.Error)?.message ?: "Could not open chat")
            null
        }
    }

    suspend fun addContact(phone: String, firstName: String, lastName: String): Result<Unit> {
        val contact = TdApi.ImportedContact().apply {
            phoneNumber = phone.trim()
            this.firstName = firstName.trim()
            this.lastName = lastName.trim()
        }
        val res = sendSuspend(TdApi.ImportContacts(arrayOf(contact)))
        return if (res is TdApi.Error) {
            Result.failure(TdApiException(res.code, res.message))
        } else {
            loadContacts()
            Result.success(Unit)
        }
    }

    // ---- Active Chat Thread ----

    fun openChat(chatId: Long) {
        activeChatId = chatId
        _activeTypingText.value = typingActionsMap[chatId].orEmpty()
        client?.send(TdApi.OpenChat(chatId), null)
        emitActiveMessages(chatId)
        refreshActiveChatDetailsIfNeeded(chatId)
        scope.launch {
            loadChatHistory(chatId, fromMessageId = 0L, limit = 40)
            loadChatFullDetails(chatId)
        }
    }

    fun closeActiveChat() {
        val id = activeChatId ?: return
        activeChatId = null
        _activeMessages.value = emptyList()
        _activeChatDetails.value = null
        _activeTypingText.value = ""
        client?.send(TdApi.CloseChat(id), null)
    }

    suspend fun loadChatHistory(chatId: Long, fromMessageId: Long, limit: Int = 35) {
        if (fromMessageId != 0L) _isLoadingMoreMessages.value = true
        val req = TdApi.GetChatHistory(chatId, fromMessageId, 0, limit, false)
        val res = sendSuspend(req)
        if (res is TdApi.Messages) {
            val map = chatMessagesMap.getOrPut(chatId) { ConcurrentHashMap() }
            val idsToRead = mutableListOf<Long>()
            res.messages.filterNotNull().forEach { msg ->
                map[msg.id] = msg
                requestMessageMediaDownload(msg)
                idsToRead.add(msg.id)
            }
            if (activeChatId == chatId) {
                emitActiveMessages(chatId)
                if (idsToRead.isNotEmpty() && fromMessageId == 0L) {
                    markMessagesRead(chatId, idsToRead)
                }
            }
        }
        _isLoadingMoreMessages.value = false
    }

    fun sendTextMessage(chatId: Long, text: String, replyToMessageId: Long? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val content = TdApi.InputMessageText().apply {
            this.text = TdApi.FormattedText(trimmed, emptyArray())
        }
        val replyTo = replyToMessageId?.let { id ->
            TdApi.InputMessageReplyToMessage().apply {
                messageId = id
            }
        }
        val req = TdApi.SendMessage().apply {
            this.chatId = chatId
            this.replyTo = replyTo
            this.inputMessageContent = content
        }
        client?.send(req) { res ->
            if (res is TdApi.Error) {
                emitError(res.message)
            }
        }
    }

    fun sendPhotoMessage(chatId: Long, uri: Uri, caption: String = "", replyToMessageId: Long? = null) {
        scope.launch {
            val localFile = copyUriToCache(uri)
            if (localFile == null) {
                emitError("Could not read selected image.")
                return@launch
            }
            val content = TdApi.InputMessagePhoto().apply {
                photo = TdApi.InputPhoto().apply {
                    this.photo = TdApi.InputFileLocal(localFile.absolutePath)
                    this.addedStickerFileIds = IntArray(0)
                }
                this.caption = TdApi.FormattedText(caption.trim(), emptyArray())
            }
            val replyTo = replyToMessageId?.let { id ->
                TdApi.InputMessageReplyToMessage().apply { messageId = id }
            }
            val req = TdApi.SendMessage().apply {
                this.chatId = chatId
                this.replyTo = replyTo
                this.inputMessageContent = content
            }
            client?.send(req) { res ->
                if (res is TdApi.Error) emitError(res.message)
            }
        }
    }

    fun editMessage(chatId: Long, messageId: Long, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        val content = TdApi.InputMessageText().apply {
            this.text = TdApi.FormattedText(trimmed, emptyArray())
        }
        val req = TdApi.EditMessageText().apply {
            this.chatId = chatId
            this.messageId = messageId
            this.inputMessageContent = content
        }
        client?.send(req) { res ->
            if (res is TdApi.Error) emitError(res.message)
        }
    }

    fun deleteMessage(chatId: Long, messageId: Long, revoke: Boolean = true) {
        val req = TdApi.DeleteMessages(chatId, longArrayOf(messageId), revoke)
        client?.send(req) { res ->
            if (res is TdApi.Error) emitError(res.message)
        }
    }

    fun sendTypingAction(chatId: Long) {
        val req = TdApi.SendChatAction().apply {
            this.chatId = chatId
            this.action = TdApi.ChatActionTyping()
        }
        client?.send(req, null)
    }

    fun toggleChatMute(chatId: Long) {
        val chat = chatsMap[chatId] ?: return
        val currentlyMuted = (chat.notificationSettings?.muteFor ?: 0) > 0
        val newSettings = TdApi.ChatNotificationSettings().apply {
            useDefaultMuteFor = false
            muteFor = if (currentlyMuted) 0 else Int.MAX_VALUE
            useDefaultSound = true
            useDefaultShowPreview = true
        }
        client?.send(TdApi.SetChatNotificationSettings(chatId, newSettings)) { res ->
            if (res is TdApi.Error) emitError(res.message)
        }
    }

    fun markChatAsRead(chatId: Long) {
        val lastMsgId = chatsMap[chatId]?.lastMessage?.id ?: return
        markMessagesRead(chatId, listOf(lastMsgId))
    }

    // ---- Profile & Storage ----

    suspend fun updateProfile(firstName: String, lastName: String, bio: String): Result<Unit> {
        val nameRes = sendSuspend(TdApi.SetName(firstName.trim(), lastName.trim()))
        if (nameRes is TdApi.Error) {
            return Result.failure(TdApiException(nameRes.code, nameRes.message))
        }
        val bioRes = sendSuspend(TdApi.SetBio(bio.trim()))
        if (bioRes is TdApi.Error) {
            return Result.failure(TdApiException(bioRes.code, bioRes.message))
        }
        usersMap[currentUserId]?.let { publishCurrentUser(it, bioOverride = bio.trim()) }
        return Result.success(Unit)
    }

    suspend fun refreshStorageStats() {
        val res = sendSuspend(TdApi.GetStorageStatisticsFast())
        if (res is TdApi.StorageStatisticsFast) {
            val total = res.filesSize + res.databaseSize
            _storageSummary.value = TelegramFormatters.formatFileSize(total)
        }
    }

    suspend fun clearCache(): Result<String> {
        val res = sendSuspend(
            TdApi.OptimizeStorage().apply {
                size = 0L
                ttl = 0
                count = 0
                immunityDelay = 0
                returnDeletedFileStatistics = true
            },
        )
        return if (res is TdApi.Error) {
            Result.failure(TdApiException(res.code, res.message))
        } else {
            refreshStorageStats()
            Result.success(_storageSummary.value ?: "Cleared")
        }
    }

    // ---- Internal Helpers ----

    private fun markMessagesRead(chatId: Long, messageIds: List<Long>) {
        if (messageIds.isEmpty()) return
        client?.send(
            TdApi.ViewMessages(chatId, messageIds.toLongArray(), null, true),
            null,
        )
    }

    private fun updatePositions(chatId: Long, positions: Array<TdApi.ChatPosition>?) {
        positions?.forEach { updateSinglePosition(chatId, it) }
    }

    private fun updateSinglePosition(chatId: Long, position: TdApi.ChatPosition) {
        if (position.list is TdApi.ChatListMain) {
            if (position.order == 0L) {
                mainOrderMap.remove(chatId)
            } else {
                mainOrderMap[chatId] = position.order
            }
            if (position.isPinned) {
                pinnedChatIds.add(chatId)
            } else {
                pinnedChatIds.remove(chatId)
            }
        }
    }

    private fun scheduleChatsRefresh() {
        debounceChatsJob?.cancel()
        debounceChatsJob = scope.launch {
            delay(50L)
            val list = mainOrderMap.entries.mapNotNull { (chatId, order) ->
                val chat = chatsMap[chatId] ?: return@mapNotNull null
                if (order == 0L) return@mapNotNull null
                buildChatSummary(chat, order)
            }.sortedWith(
                compareByDescending<ChatSummary> { it.isPinned }
                    .thenByDescending { it.order }
                    .thenByDescending { it.lastMessageDate },
            )
            _chats.value = list
        }
    }

    private fun buildChatSummary(chat: TdApi.Chat, orderOverride: Long = 0L): ChatSummary {
        val kind = TdMessageMapper.mapChatType(chat.type)
        val otherUserId = when (val t = chat.type) {
            is TdApi.ChatTypePrivate -> t.userId
            is TdApi.ChatTypeSecret -> t.userId
            else -> 0L
        }
        val otherUser = if (otherUserId != 0L) usersMap[otherUserId] else null
        val isOnline = otherUser?.status is TdApi.UserStatusOnline
        val isVerified = when {
            otherUser != null -> TdMessageMapper.isVerified(otherUser)
            chat.type is TdApi.ChatTypeSupergroup -> {
                val sgId = (chat.type as TdApi.ChatTypeSupergroup).supergroupId
                supergroupsMap[sgId]?.verificationStatus?.isVerified == true
            }
            else -> false
        }
        val avatarId = chat.photo?.small?.id ?: 0
        val avatarPath = filePaths[avatarId] ?: TdMessageMapper.validPath(chat.photo?.small)
        val lastMsg = chat.lastMessage
        val isOut = lastMsg?.isOutgoing == true
        val isRead = isOut && (lastMsg?.id ?: 0L) <= chat.lastReadOutboxMessageId
        val senderPrefix = if (lastMsg != null && !isOut && (kind == ChatTypeKind.BASIC_GROUP || kind == ChatTypeKind.SUPERGROUP)) {
            resolveSenderName(lastMsg.senderId).substringBefore(" ")
        } else {
            ""
        }
        return ChatSummary(
            id = chat.id,
            title = chat.title.orEmpty().ifBlank { "Telegram Chat" },
            typeKind = kind,
            otherUserId = otherUserId,
            avatarFileId = avatarId,
            avatarPath = avatarPath,
            lastMessageId = lastMsg?.id ?: 0L,
            lastMessageText = TdMessageMapper.summarizeMessage(lastMsg),
            lastMessageDate = lastMsg?.date ?: 0,
            lastMessageIsOutgoing = isOut,
            lastMessageIsRead = isRead,
            lastMessageSenderName = senderPrefix,
            unreadCount = chat.unreadCount,
            unreadMentionCount = chat.unreadMentionCount,
            isPinned = pinnedChatIds.contains(chat.id),
            isMuted = (chat.notificationSettings?.muteFor ?: 0) > 0,
            isVerified = isVerified,
            isOnline = isOnline,
            order = orderOverride,
            typingText = typingActionsMap[chat.id].orEmpty(),
        )
    }

    private fun emitActiveMessages(chatId: Long) {
        val chat = chatsMap[chatId] ?: return
        val map = chatMessagesMap[chatId] ?: return
        val sorted = map.values
            .sortedByDescending { it.id }
            .map { msg -> mapToChatMessage(msg, chat, map) }
        _activeMessages.value = sorted
    }

    private fun mapToChatMessage(
        msg: TdApi.Message,
        chat: TdApi.Chat,
        chatMsgCache: Map<Long, TdApi.Message>,
    ): ChatMessage {
        val extracted = TdMessageMapper.extractMedia(msg.content)
        val resolvedPath = if (extracted.fileId != 0) {
            filePaths[extracted.fileId] ?: extracted.localPath
        } else {
            extracted.localPath
        }
        val senderUserId = (msg.senderId as? TdApi.MessageSenderUser)?.userId ?: 0L
        val senderName = if (msg.isOutgoing) "You" else resolveSenderName(msg.senderId)
        val sendState = when (msg.sendingState) {
            is TdApi.MessageSendingStatePending -> MessageSendState.PENDING
            is TdApi.MessageSendingStateFailed -> MessageSendState.FAILED
            else -> MessageSendState.SENT
        }
        val replyPreview = (msg.replyTo as? TdApi.MessageReplyToMessage)?.let { r ->
            val target = chatMsgCache[r.messageId]
            if (target != null) {
                ReplyPreview(
                    messageId = r.messageId,
                    senderName = if (target.isOutgoing) "You" else resolveSenderName(target.senderId),
                    text = TdMessageMapper.summarizeMessage(target),
                )
            } else {
                ReplyPreview(
                    messageId = r.messageId,
                    senderName = "Message",
                    text = "Original message",
                )
            }
        }
        return ChatMessage(
            id = msg.id,
            chatId = msg.chatId,
            senderUserId = senderUserId,
            senderName = senderName,
            isOutgoing = msg.isOutgoing,
            isRead = msg.isOutgoing && sendState == MessageSendState.SENT && msg.id <= chat.lastReadOutboxMessageId,
            text = extracted.text,
            mediaKind = extracted.kind,
            mediaFileId = extracted.fileId,
            mediaLocalPath = resolvedPath,
            mediaTitle = extracted.title,
            mediaDurationSec = extracted.durationSec,
            mediaWidth = extracted.width,
            mediaHeight = extracted.height,
            date = msg.date,
            isEdited = msg.editDate > 0,
            replyPreview = replyPreview,
            sendState = sendState,
            isService = extracted.isService,
        )
    }

    private fun refreshActiveChatDetailsIfNeeded(chatId: Long) {
        if (activeChatId != chatId) return
        val chat = chatsMap[chatId] ?: return
        val kind = TdMessageMapper.mapChatType(chat.type)
        val avatarId = chat.photo?.small?.id ?: 0
        val avatarPath = filePaths[avatarId] ?: TdMessageMapper.validPath(chat.photo?.small)
        val isMuted = (chat.notificationSettings?.muteFor ?: 0) > 0

        var subtitle = ""
        var isOnline = false
        var isVerified = false
        var username = ""
        var phone = ""
        var memberCount = 0

        when (val t = chat.type) {
            is TdApi.ChatTypePrivate -> {
                val u = usersMap[t.userId]
                val (online, statusText) = TdMessageMapper.mapUserStatus(u?.status, u?.type is TdApi.UserTypeBot)
                isOnline = online
                subtitle = statusText
                isVerified = TdMessageMapper.isVerified(u)
                username = u?.usernames?.activeUsernames?.firstOrNull().orEmpty()
                phone = u?.phoneNumber.orEmpty()
            }
            is TdApi.ChatTypeBasicGroup -> {
                val bg = basicGroupsMap[t.basicGroupId]
                memberCount = bg?.memberCount ?: 0
                subtitle = if (memberCount > 0) "$memberCount members" else "group"
            }
            is TdApi.ChatTypeSupergroup -> {
                val sg = supergroupsMap[t.supergroupId]
                memberCount = sg?.memberCount ?: 0
                isVerified = sg?.verificationStatus?.isVerified == true
                username = sg?.usernames?.activeUsernames?.firstOrNull().orEmpty()
                subtitle = when {
                    memberCount > 0 && t.isChannel -> "$memberCount subscribers"
                    memberCount > 0 -> "$memberCount members"
                    t.isChannel -> "channel"
                    else -> "group"
                }
            }
            else -> subtitle = "secret chat"
        }

        _activeChatDetails.value = ChatDetails(
            chatId = chat.id,
            title = chat.title.orEmpty(),
            subtitle = subtitle,
            description = _activeChatDetails.value?.takeIf { it.chatId == chatId }?.description.orEmpty(),
            username = username,
            phoneNumber = phone,
            memberCount = memberCount,
            typeKind = kind,
            isMuted = isMuted,
            isVerified = isVerified,
            isOnline = isOnline,
            avatarPath = avatarPath,
        )
    }

    private suspend fun loadChatFullDetails(chatId: Long) {
        val chat = chatsMap[chatId] ?: return
        var description = ""
        when (val t = chat.type) {
            is TdApi.ChatTypePrivate -> {
                val info = sendSuspend(TdApi.GetUserFullInfo(t.userId))
                if (info is TdApi.UserFullInfo) description = info.bio?.text.orEmpty()
            }
            is TdApi.ChatTypeBasicGroup -> {
                val info = sendSuspend(TdApi.GetBasicGroupFullInfo(t.basicGroupId))
                if (info is TdApi.BasicGroupFullInfo) description = info.description.orEmpty()
            }
            is TdApi.ChatTypeSupergroup -> {
                val info = sendSuspend(TdApi.GetSupergroupFullInfo(t.supergroupId))
                if (info is TdApi.SupergroupFullInfo) description = info.description.orEmpty()
            }
            else -> Unit
        }
        if (activeChatId == chatId) {
            _activeChatDetails.value = _activeChatDetails.value?.copy(description = description)
        }
    }

    private fun resolveSenderName(senderId: TdApi.MessageSender?): String {
        return when (senderId) {
            is TdApi.MessageSenderUser -> {
                val u = usersMap[senderId.userId]
                if (u != null) {
                    listOf(u.firstName, u.lastName).filter { !it.isNullOrBlank() }.joinToString(" ")
                        .ifBlank { u.usernames?.activeUsernames?.firstOrNull().orEmpty().ifBlank { "User" } }
                } else {
                    "User"
                }
            }
            is TdApi.MessageSenderChat -> chatsMap[senderId.chatId]?.title.orEmpty().ifBlank { "Channel" }
            null -> ""
            else -> ""
        }
    }

    private fun requestAvatarDownload(file: TdApi.File?) {
        if (file == null || file.id == 0) return
        val existing = TdMessageMapper.validPath(file)
        if (existing != null) {
            filePaths[file.id] = existing
            return
        }
        if (requestedFileDownloads.add(file.id)) {
            client?.send(TdApi.DownloadFile(file.id, 1, 0, 0, false), null)
        }
    }

    private fun requestMessageMediaDownload(msg: TdApi.Message) {
        val extracted = TdMessageMapper.extractMedia(msg.content)
        if (extracted.fileId != 0 && extracted.kind in setOf(
                MessageMediaKind.PHOTO,
                MessageMediaKind.STICKER,
                MessageMediaKind.VIDEO,
                MessageMediaKind.ANIMATION,
            )
        ) {
            if (extracted.localPath != null) {
                filePaths[extracted.fileId] = extracted.localPath
            } else if (requestedFileDownloads.add(extracted.fileId)) {
                client?.send(TdApi.DownloadFile(extracted.fileId, 8, 0, 0, false), null)
            }
        }
    }

    private fun copyUriToCache(uri: Uri): File? {
        return try {
            val dir = File(context.cacheDir, "outgoing_media").apply { mkdirs() }
            val dest = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            dest
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun sendSuspend(function: TdApi.Function<*>): TdApi.Object? {
        val c = client ?: return TdApi.Error(500, "Telegram client is not initialized")
        return suspendCancellableCoroutine { cont ->
            c.send(function) { obj ->
                if (cont.isActive) cont.resume(obj)
            }
        }
    }

    private fun emitError(message: String) {
        if (message.isNotBlank()) _errorEvents.tryEmit(message)
    }

    private fun TdApi.User.toDomainUser(): TelegramUser {
        val avatarId = profilePhoto?.small?.id ?: 0
        val (online, statusText) = TdMessageMapper.mapUserStatus(status, type is TdApi.UserTypeBot)
        return TelegramUser(
            id = id,
            firstName = firstName.orEmpty(),
            lastName = lastName.orEmpty(),
            username = usernames?.activeUsernames?.firstOrNull().orEmpty(),
            phoneNumber = phoneNumber.orEmpty(),
            avatarFileId = avatarId,
            avatarPath = filePaths[avatarId] ?: TdMessageMapper.validPath(profilePhoto?.small),
            isOnline = online,
            lastSeenText = statusText,
            isVerified = TdMessageMapper.isVerified(this),
            isBot = type is TdApi.UserTypeBot,
            isContact = isContact,
        )
    }

    private fun clearSessionCaches() {
        usersMap.clear()
        chatsMap.clear()
        mainOrderMap.clear()
        pinnedChatIds.clear()
        filePaths.clear()
        requestedFileDownloads.clear()
        chatMessagesMap.clear()
        typingActionsMap.clear()
        typingClearJobs.values.forEach { it.cancel() }
        typingClearJobs.clear()
        basicGroupsMap.clear()
        supergroupsMap.clear()
        activeChatId = null
        currentUserId = 0L
        _currentUser.value = null
        _chats.value = emptyList()
        _contacts.value = emptyList()
        _searchResults.value = emptyList()
        _activeMessages.value = emptyList()
        _activeChatDetails.value = null
    }
}
