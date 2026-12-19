package com.example.data

import org.drinkless.tdlib.TdApi

internal object TdMessageMapper {

    fun summarizeMessage(message: TdApi.Message?): String {
        if (message == null) return ""
        return summarizeContent(message.content)
    }

    fun summarizeContent(content: TdApi.MessageContent?): String {
        return when (content) {
            is TdApi.MessageText -> content.text?.text ?: ""
            is TdApi.MessagePhoto -> {
                val caption = content.caption?.text.orEmpty()
                if (caption.isNotBlank()) "Photo: $caption" else "Photo"
            }
            is TdApi.MessageVideo -> {
                val caption = content.caption?.text.orEmpty()
                if (caption.isNotBlank()) "Video: $caption" else "Video"
            }
            is TdApi.MessageVoiceNote -> "Voice message (${TelegramFormatters.formatDuration(content.voiceNote?.duration ?: 0)})"
            is TdApi.MessageAudio -> {
                val title = content.audio?.title.orEmpty().ifBlank { content.audio?.fileName.orEmpty() }
                if (title.isNotBlank()) "Audio: $title" else "Audio"
            }
            is TdApi.MessageDocument -> {
                val name = content.document?.fileName.orEmpty()
                if (name.isNotBlank()) "File: $name" else "Document"
            }
            is TdApi.MessageSticker -> {
                val emoji = content.sticker?.emoji.orEmpty()
                if (emoji.isNotBlank()) "$emoji Sticker" else "Sticker"
            }
            is TdApi.MessageAnimation -> "GIF"
            is TdApi.MessageLocation -> "Location"
            is TdApi.MessageVenue -> content.venue?.title?.takeIf { it.isNotBlank() } ?: "Location"
            is TdApi.MessageContact -> "Contact: ${content.contact?.firstName.orEmpty()}"
            is TdApi.MessagePoll -> "Poll: ${content.poll?.question?.text.orEmpty()}"
            is TdApi.MessageCall -> "Call"
            is TdApi.MessageChatAddMembers -> "Members added"
            is TdApi.MessageChatJoinByLink -> "Joined via invite link"
            is TdApi.MessageChatDeleteMember -> "Member left"
            is TdApi.MessageChatChangeTitle -> "Renamed to \"${content.title}\""
            is TdApi.MessagePinMessage -> "Pinned a message"
            is TdApi.MessageBasicGroupChatCreate -> "Group created"
            is TdApi.MessageSupergroupChatCreate -> "Channel created"
            is TdApi.MessageScreenshotTaken -> "Screenshot taken"
            null -> ""
            else -> "Message"
        }
    }

    fun mapChatType(type: TdApi.ChatType?): ChatTypeKind {
        return when (type) {
            is TdApi.ChatTypePrivate -> ChatTypeKind.PRIVATE
            is TdApi.ChatTypeBasicGroup -> ChatTypeKind.BASIC_GROUP
            is TdApi.ChatTypeSupergroup -> if (type.isChannel) ChatTypeKind.CHANNEL else ChatTypeKind.SUPERGROUP
            is TdApi.ChatTypeSecret -> ChatTypeKind.SECRET
            null -> ChatTypeKind.PRIVATE
            else -> ChatTypeKind.PRIVATE
        }
    }

    fun isVerified(user: TdApi.User?): Boolean =
        user?.verificationStatus?.isVerified == true

    fun mapUserStatus(status: TdApi.UserStatus?, isBot: Boolean): Pair<Boolean, String> {
        if (isBot) return false to "bot"
        return when (status) {
            is TdApi.UserStatusOnline -> true to "online"
            is TdApi.UserStatusOffline -> false to TelegramFormatters.formatLastSeen(status.wasOnline)
            is TdApi.UserStatusRecently -> false to "last seen recently"
            is TdApi.UserStatusLastWeek -> false to "last seen within a week"
            is TdApi.UserStatusLastMonth -> false to "last seen within a month"
            else -> false to ""
        }
    }

    fun describeCodeType(type: TdApi.AuthenticationCodeType?): String {
        return when (type) {
            is TdApi.AuthenticationCodeTypeTelegramMessage ->
                "We sent the code to the Telegram app on your other device."
            is TdApi.AuthenticationCodeTypeSms ->
                "We sent an SMS with the verification code to your phone."
            is TdApi.AuthenticationCodeTypeCall ->
                "Telegram is calling your phone to dictate the code."
            is TdApi.AuthenticationCodeTypeFlashCall ->
                "Enter the digits from the incoming flash call."
            is TdApi.AuthenticationCodeTypeMissedCall ->
                "Enter the last digits from the missed call."
            is TdApi.AuthenticationCodeTypeFragment ->
                "We sent the code via Fragment anonymous number."
            is TdApi.AuthenticationCodeTypeFirebaseAndroid ->
                "Waiting for SMS verification code."
            else -> "Enter the verification code sent by Telegram."
        }
    }

    fun extractCodeLength(type: TdApi.AuthenticationCodeType?): Int {
        return when (type) {
            is TdApi.AuthenticationCodeTypeTelegramMessage -> type.length
            is TdApi.AuthenticationCodeTypeSms -> type.length
            is TdApi.AuthenticationCodeTypeCall -> type.length
            is TdApi.AuthenticationCodeTypeMissedCall -> type.length
            is TdApi.AuthenticationCodeTypeFragment -> type.length
            else -> 5
        }
    }

    fun describeChatAction(action: TdApi.ChatAction?, senderName: String, isGroup: Boolean): String {
        val verb = when (action) {
            is TdApi.ChatActionTyping -> "typing…"
            is TdApi.ChatActionRecordingVideo -> "recording video…"
            is TdApi.ChatActionUploadingVideo -> "sending video…"
            is TdApi.ChatActionRecordingVoiceNote -> "recording voice…"
            is TdApi.ChatActionUploadingVoiceNote -> "sending voice…"
            is TdApi.ChatActionUploadingPhoto -> "sending photo…"
            is TdApi.ChatActionUploadingDocument -> "sending file…"
            is TdApi.ChatActionChoosingSticker -> "choosing sticker…"
            is TdApi.ChatActionCancel, null -> return ""
            else -> "typing…"
        }
        return if (isGroup && senderName.isNotBlank()) "$senderName is $verb" else verb
    }

    data class ExtractedMedia(
        val text: String,
        val kind: MessageMediaKind,
        val fileId: Int = 0,
        val localPath: String? = null,
        val title: String = "",
        val durationSec: Int = 0,
        val width: Int = 0,
        val height: Int = 0,
        val isService: Boolean = false,
    )

    fun extractMedia(content: TdApi.MessageContent?): ExtractedMedia {
        return when (content) {
            is TdApi.MessageText -> ExtractedMedia(
                text = content.text?.text.orEmpty(),
                kind = MessageMediaKind.NONE,
            )
            is TdApi.MessagePhoto -> {
                val sizes = content.photo?.sizes
                val best = sizes?.lastOrNull { it.type == "y" }
                    ?: sizes?.lastOrNull { it.type == "x" }
                    ?: sizes?.lastOrNull()
                val file = best?.photo
                ExtractedMedia(
                    text = content.caption?.text.orEmpty(),
                    kind = MessageMediaKind.PHOTO,
                    fileId = file?.id ?: 0,
                    localPath = validPath(file),
                    width = best?.width ?: 0,
                    height = best?.height ?: 0,
                )
            }
            is TdApi.MessageVideo -> {
                val video = content.video
                val file = video?.thumbnail?.file
                ExtractedMedia(
                    text = content.caption?.text.orEmpty(),
                    kind = MessageMediaKind.VIDEO,
                    fileId = file?.id ?: 0,
                    localPath = validPath(file),
                    title = video?.fileName.orEmpty(),
                    durationSec = video?.duration ?: 0,
                    width = video?.width ?: 0,
                    height = video?.height ?: 0,
                )
            }
            is TdApi.MessageVoiceNote -> {
                val vn = content.voiceNote
                ExtractedMedia(
                    text = content.caption?.text.orEmpty(),
                    kind = MessageMediaKind.VOICE,
                    fileId = vn?.voice?.id ?: 0,
                    localPath = validPath(vn?.voice),
                    durationSec = vn?.duration ?: 0,
                )
            }
            is TdApi.MessageAudio -> {
                val audio = content.audio
                val title = listOfNotNull(
                    audio?.performer?.takeIf { it.isNotBlank() },
                    audio?.title?.takeIf { it.isNotBlank() },
                ).joinToString(" — ").ifBlank { audio?.fileName.orEmpty().ifBlank { "Audio" } }
                ExtractedMedia(
                    text = content.caption?.text.orEmpty(),
                    kind = MessageMediaKind.AUDIO,
                    fileId = audio?.audio?.id ?: 0,
                    localPath = validPath(audio?.audio),
                    title = title,
                    durationSec = audio?.duration ?: 0,
                )
            }
            is TdApi.MessageDocument -> {
                val doc = content.document
                val sizeText = doc?.document?.expectedSize?.let {
                    if (it > 0) TelegramFormatters.formatFileSize(it) else ""
                }.orEmpty()
                val label = doc?.fileName.orEmpty().ifBlank { "Document" }
                ExtractedMedia(
                    text = content.caption?.text.orEmpty(),
                    kind = MessageMediaKind.DOCUMENT,
                    fileId = doc?.document?.id ?: 0,
                    localPath = validPath(doc?.document),
                    title = if (sizeText.isNotEmpty()) "$label • $sizeText" else label,
                )
            }
            is TdApi.MessageSticker -> {
                val sticker = content.sticker
                val file = sticker?.thumbnail?.file ?: sticker?.sticker
                ExtractedMedia(
                    text = sticker?.emoji.orEmpty(),
                    kind = MessageMediaKind.STICKER,
                    fileId = file?.id ?: 0,
                    localPath = validPath(file),
                    width = sticker?.width ?: 120,
                    height = sticker?.height ?: 120,
                )
            }
            is TdApi.MessageAnimation -> {
                val anim = content.animation
                val file = anim?.thumbnail?.file
                ExtractedMedia(
                    text = content.caption?.text.orEmpty(),
                    kind = MessageMediaKind.ANIMATION,
                    fileId = file?.id ?: 0,
                    localPath = validPath(file),
                    title = "GIF",
                    durationSec = anim?.duration ?: 0,
                )
            }
            is TdApi.MessageLocation -> ExtractedMedia(
                text = "Shared location",
                kind = MessageMediaKind.LOCATION,
                title = String.format(
                    java.util.Locale.US,
                    "%.4f, %.4f",
                    content.location?.latitude ?: 0.0,
                    content.location?.longitude ?: 0.0,
                ),
            )
            is TdApi.MessagePoll -> ExtractedMedia(
                text = content.poll?.question?.text.orEmpty(),
                kind = MessageMediaKind.POLL,
                title = "${content.poll?.totalVoterCount ?: 0} votes",
            )
            is TdApi.MessageCall -> ExtractedMedia(
                text = "Call (${TelegramFormatters.formatDuration(content.duration)})",
                kind = MessageMediaKind.CALL,
                isService = true,
            )
            is TdApi.MessageChatAddMembers,
            is TdApi.MessageChatJoinByLink,
            is TdApi.MessageChatDeleteMember,
            is TdApi.MessageChatChangeTitle,
            is TdApi.MessagePinMessage,
            is TdApi.MessageBasicGroupChatCreate,
            is TdApi.MessageSupergroupChatCreate,
            is TdApi.MessageScreenshotTaken -> ExtractedMedia(
                text = summarizeContent(content),
                kind = MessageMediaKind.SERVICE,
                isService = true,
            )
            else -> ExtractedMedia(
                text = summarizeContent(content),
                kind = MessageMediaKind.NONE,
            )
        }
    }

    fun validPath(file: TdApi.File?): String? {
        val local = file?.local ?: return null
        return if (local.isDownloadingCompleted && local.path.isNotBlank()) local.path else null
    }
}
