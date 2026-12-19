package com.example.data

import androidx.compose.runtime.Immutable

sealed interface TelegramAuthState {
    data object Initializing : TelegramAuthState
    data object CredentialsMissing : TelegramAuthState
    data object WaitPhoneNumber : TelegramAuthState
    data class WaitCode(
        val phoneNumber: String,
        val deliveryDescription: String,
        val codeLength: Int,
        val canResend: Boolean,
    ) : TelegramAuthState
    data class WaitPassword(
        val passwordHint: String,
        val hasRecoveryEmail: Boolean,
    ) : TelegramAuthState
    data object WaitRegistration : TelegramAuthState
    data object Ready : TelegramAuthState
    data object LoggingOut : TelegramAuthState
    data object Closed : TelegramAuthState
    data class FatalError(val message: String) : TelegramAuthState
}

enum class TelegramConnectionState {
    CONNECTING,
    WAITING_NETWORK,
    UPDATING,
    READY,
}

enum class ChatTypeKind {
    PRIVATE,
    BASIC_GROUP,
    SUPERGROUP,
    CHANNEL,
    SECRET,
}

enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    PEOPLE("People"),
    GROUPS("Groups"),
    CHANNELS("Channels"),
}

enum class MessageMediaKind {
    NONE,
    PHOTO,
    VIDEO,
    VOICE,
    AUDIO,
    DOCUMENT,
    STICKER,
    ANIMATION,
    LOCATION,
    POLL,
    CALL,
    SERVICE,
}

enum class MessageSendState {
    SENT,
    PENDING,
    FAILED,
}

@Immutable
data class TelegramUser(
    val id: Long,
    val firstName: String,
    val lastName: String,
    val username: String,
    val phoneNumber: String,
    val bio: String = "",
    val avatarFileId: Int = 0,
    val avatarPath: String? = null,
    val isOnline: Boolean = false,
    val lastSeenEpochSec: Int = 0,
    val lastSeenText: String = "",
    val isVerified: Boolean = false,
    val isBot: Boolean = false,
    val isContact: Boolean = false,
) {
    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
            .ifBlank { username.ifBlank { "Telegram User" } }
}

@Immutable
data class ChatSummary(
    val id: Long,
    val title: String,
    val typeKind: ChatTypeKind,
    val otherUserId: Long = 0L,
    val avatarFileId: Int = 0,
    val avatarPath: String? = null,
    val lastMessageId: Long = 0L,
    val lastMessageText: String = "",
    val lastMessageDate: Int = 0,
    val lastMessageIsOutgoing: Boolean = false,
    val lastMessageIsRead: Boolean = false,
    val lastMessageSenderName: String = "",
    val unreadCount: Int = 0,
    val unreadMentionCount: Int = 0,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isVerified: Boolean = false,
    val isOnline: Boolean = false,
    val order: Long = 0L,
    val typingText: String = "",
)

@Immutable
data class ReplyPreview(
    val messageId: Long,
    val senderName: String,
    val text: String,
)

@Immutable
data class ChatMessage(
    val id: Long,
    val chatId: Long,
    val senderUserId: Long,
    val senderName: String,
    val isOutgoing: Boolean,
    val isRead: Boolean,
    val text: String,
    val mediaKind: MessageMediaKind = MessageMediaKind.NONE,
    val mediaFileId: Int = 0,
    val mediaLocalPath: String? = null,
    val mediaTitle: String = "",
    val mediaDurationSec: Int = 0,
    val mediaWidth: Int = 0,
    val mediaHeight: Int = 0,
    val date: Int = 0,
    val isEdited: Boolean = false,
    val replyPreview: ReplyPreview? = null,
    val sendState: MessageSendState = MessageSendState.SENT,
    val isService: Boolean = false,
)

@Immutable
data class ChatDetails(
    val chatId: Long,
    val title: String,
    val subtitle: String,
    val description: String = "",
    val username: String = "",
    val phoneNumber: String = "",
    val memberCount: Int = 0,
    val typeKind: ChatTypeKind = ChatTypeKind.PRIVATE,
    val isMuted: Boolean = false,
    val isVerified: Boolean = false,
    val isOnline: Boolean = false,
    val avatarPath: String? = null,
)

@Immutable
data class ComposerContext(
    val replyToMessage: ChatMessage? = null,
    val editingMessage: ChatMessage? = null,
)

@Immutable
data class CountryCode(
    val name: String,
    val dialCode: String,
    val iso: String,
    val flagEmoji: String,
)
