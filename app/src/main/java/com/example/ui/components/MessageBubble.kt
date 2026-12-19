package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ChatMessage
import com.example.data.MessageMediaKind
import com.example.data.MessageSendState
import com.example.data.TelegramFormatters
import com.example.ui.theme.LocalTeleFlowColors
import java.io.File

@Composable
fun DateHeaderPill(text: String, modifier: Modifier = Modifier) {
    val extColors = LocalTeleFlowColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = extColors.chatDatePill,
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun ServiceMessagePill(text: String, modifier: Modifier = Modifier) {
    val extColors = LocalTeleFlowColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = extColors.chatDatePill,
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubbleItem(
    message: ChatMessage,
    showSenderName: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    onReply: (ChatMessage) -> Unit,
    onCopy: (String) -> Unit,
    onEdit: (ChatMessage) -> Unit,
    onDelete: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (message.isService) {
        ServiceMessagePill(text = message.text, modifier = modifier)
        return
    }

    val extColors = LocalTeleFlowColors.current
    var showMenu by remember { mutableStateOf(false) }

    val bubbleColor = if (message.isOutgoing) extColors.outgoingBubble else extColors.incomingBubble
    val textColor = if (message.isOutgoing) extColors.onOutgoingBubble else extColors.onIncomingBubble
    val metaColor = textColor.copy(alpha = 0.65f)

    val topStart = if (!message.isOutgoing && !isFirstInGroup) 6.dp else 18.dp
    val bottomStart = if (!message.isOutgoing && !isLastInGroup) 6.dp else if (!message.isOutgoing) 5.dp else 18.dp
    val topEnd = if (message.isOutgoing && !isFirstInGroup) 6.dp else 18.dp
    val bottomEnd = if (message.isOutgoing && !isLastInGroup) 6.dp else if (message.isOutgoing) 5.dp else 18.dp

    val bubbleShape = RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
    )

    val arrangement = if (message.isOutgoing) Arrangement.End else Arrangement.Start
    val isPureSticker = message.mediaKind == MessageMediaKind.STICKER

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (message.isOutgoing) 56.dp else 10.dp,
                end = if (message.isOutgoing) 10.dp else 56.dp,
                top = if (isFirstInGroup) 4.dp else 1.5.dp,
                bottom = if (isLastInGroup) 4.dp else 1.5.dp,
            ),
        horizontalArrangement = arrangement,
    ) {
        Box {
            Surface(
                color = if (isPureSticker) Color.Transparent else bubbleColor,
                shape = bubbleShape,
                tonalElevation = if (isPureSticker) 0.dp else 1.dp,
                modifier = Modifier
                    .widthIn(min = 76.dp, max = 310.dp)
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = { showMenu = true },
                        onLongClick = { showMenu = true },
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (isPureSticker) 4.dp else if (message.mediaKind == MessageMediaKind.PHOTO && message.text.isEmpty() && message.replyPreview == null && !showSenderName) 4.dp else 11.dp,
                        vertical = if (isPureSticker) 2.dp else if (message.mediaKind == MessageMediaKind.PHOTO && message.text.isEmpty() && message.replyPreview == null && !showSenderName) 4.dp else 7.dp,
                    ),
                ) {
                    if (showSenderName && !message.isOutgoing && isFirstInGroup && !isPureSticker) {
                        Text(
                            text = message.senderName,
                            color = TelegramFormatters.avatarColor(message.senderUserId),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }

                    message.replyPreview?.let { reply ->
                        Row(
                            modifier = Modifier
                                .padding(bottom = 5.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(34.dp)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.padding(vertical = 3.dp)) {
                                Text(
                                    text = reply.senderName,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = reply.text,
                                    color = textColor.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    when (message.mediaKind) {
                        MessageMediaKind.PHOTO -> PhotoMediaContent(message)
                        MessageMediaKind.STICKER -> StickerMediaContent(message)
                        MessageMediaKind.VIDEO,
                        MessageMediaKind.ANIMATION -> RichMediaRow(
                            icon = if (message.mediaKind == MessageMediaKind.ANIMATION) Icons.Filled.Gif else Icons.Filled.PlayArrow,
                            title = if (message.mediaKind == MessageMediaKind.ANIMATION) "GIF" else (message.mediaTitle.ifBlank { "Video" }),
                            subtitle = TelegramFormatters.formatDuration(message.mediaDurationSec),
                            tint = textColor,
                        )
                        MessageMediaKind.VOICE -> RichMediaRow(
                            icon = Icons.Filled.GraphicEq,
                            title = "Voice message",
                            subtitle = TelegramFormatters.formatDuration(message.mediaDurationSec),
                            tint = textColor,
                        )
                        MessageMediaKind.AUDIO -> RichMediaRow(
                            icon = Icons.Filled.MusicNote,
                            title = message.mediaTitle.ifBlank { "Audio" },
                            subtitle = TelegramFormatters.formatDuration(message.mediaDurationSec),
                            tint = textColor,
                        )
                        MessageMediaKind.DOCUMENT -> RichMediaRow(
                            icon = Icons.Filled.Description,
                            title = message.mediaTitle.ifBlank { "Document" },
                            subtitle = "File attachment",
                            tint = textColor,
                        )
                        MessageMediaKind.LOCATION -> RichMediaRow(
                            icon = Icons.Filled.LocationOn,
                            title = "Location",
                            subtitle = message.mediaTitle,
                            tint = textColor,
                        )
                        MessageMediaKind.POLL -> RichMediaRow(
                            icon = Icons.Filled.Poll,
                            title = "Poll",
                            subtitle = message.mediaTitle,
                            tint = textColor,
                        )
                        else -> Unit
                    }

                    if (message.text.isNotBlank() && !isPureSticker) {
                        if (message.mediaKind != MessageMediaKind.NONE) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = message.text,
                            color = textColor,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(
                                top = if (isPureSticker) 4.dp else 2.dp,
                                end = if (message.mediaKind == MessageMediaKind.PHOTO && message.text.isEmpty()) 6.dp else 0.dp,
                                bottom = if (message.mediaKind == MessageMediaKind.PHOTO && message.text.isEmpty()) 2.dp else 0.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (message.isEdited) {
                            Text(
                                text = "edited",
                                color = if (isPureSticker) Color.White else metaColor,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(
                            text = TelegramFormatters.formatMessageTime(message.date),
                            color = if (isPureSticker) Color.White else metaColor,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        if (message.isOutgoing) {
                            val (statusIcon, tint) = when (message.sendState) {
                                MessageSendState.PENDING -> Icons.Filled.Schedule to metaColor
                                MessageSendState.FAILED -> Icons.Filled.ErrorOutline to MaterialTheme.colorScheme.error
                                MessageSendState.SENT -> if (message.isRead) {
                                    Icons.Filled.DoneAll to extColors.readCheck
                                } else {
                                    Icons.Filled.Done to metaColor
                                }
                            }
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = when (message.sendState) {
                                    MessageSendState.PENDING -> "Sending"
                                    MessageSendState.FAILED -> "Failed"
                                    MessageSendState.SENT -> if (message.isRead) "Read" else "Sent"
                                },
                                tint = tint,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Reply") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onReply(message)
                    },
                )
                if (message.text.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text("Copy text") },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onCopy(message.text)
                        },
                    )
                }
                if (message.isOutgoing && message.mediaKind == MessageMediaKind.NONE) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onEdit(message)
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    },
                    onClick = {
                        showMenu = false
                        onDelete(message)
                    },
                )
            }
        }
    }
}

@Composable
private fun PhotoMediaContent(message: ChatMessage) {
    val file = message.mediaLocalPath?.let { File(it) }?.takeIf { it.exists() }
    val aspect = if (message.mediaWidth > 0 && message.mediaHeight > 0) {
        (message.mediaWidth.toFloat() / message.mediaHeight.toFloat()).coerceIn(0.7f, 1.8f)
    } else {
        1.3f
    }
    if (file != null) {
        AsyncImage(
            model = file,
            contentDescription = message.text.ifBlank { "Photo message" },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(14.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.4f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Loading photo…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StickerMediaContent(message: ChatMessage) {
    val file = message.mediaLocalPath?.let { File(it) }?.takeIf { it.exists() }
    if (file != null) {
        AsyncImage(
            model = file,
            contentDescription = message.text.ifBlank { "Sticker" },
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(144.dp),
        )
    } else {
        Text(
            text = message.text.ifBlank { "✨" },
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Composable
private fun RichMediaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                color = tint,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = tint.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
