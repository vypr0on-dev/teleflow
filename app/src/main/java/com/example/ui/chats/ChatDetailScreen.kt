package com.example.ui.chats

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatDetails
import com.example.data.ChatMessage
import com.example.data.ChatTypeKind
import com.example.data.ComposerContext
import com.example.data.TelegramFormatters
import com.example.ui.components.DateHeaderPill
import com.example.ui.components.MessageBubbleItem
import com.example.ui.components.TelegramAvatar
import com.example.ui.theme.LocalTeleFlowColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chatDetails: ChatDetails?,
    messages: List<ChatMessage>,
    typingText: String,
    composerContext: ComposerContext,
    isLoadingMore: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSendText: (String) -> Unit,
    onSendPhoto: (Uri, String) -> Unit,
    onTyping: () -> Unit,
    onLoadOlder: () -> Unit,
    onReply: (ChatMessage) -> Unit,
    onEdit: (ChatMessage) -> Unit,
    onClearComposerContext: () -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit,
    onToggleMute: () -> Unit,
    onMarkRead: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = showBackButton) {
        onBack()
    }

    val extColors = LocalTeleFlowColors.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var draftText by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ChatMessage?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onSendPhoto(uri, draftText)
            draftText = ""
        }
    }

    // Pre-fill input when entering edit mode
    LaunchedEffect(composerContext.editingMessage?.id) {
        composerContext.editingMessage?.let {
            draftText = it.text
        }
    }

    // Trigger pagination when scrolled near oldest loaded message
    val shouldLoadMore by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsInfoCountOrZero()
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 10 && lastVisible >= total - 5
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadOlder()
    }

    val showScrollToBottom by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 4 }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        TopAppBar(
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            navigationIcon = {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                }
            },
            title = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { if (chatDetails != null) showInfoSheet = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TelegramAvatar(
                        title = chatDetails?.title ?: "Chat",
                        seedId = chatDetails?.chatId ?: 0L,
                        avatarPath = chatDetails?.avatarPath,
                        size = 40.dp,
                        isOnline = chatDetails?.isOnline == true,
                        chatTypeKind = chatDetails?.typeKind ?: ChatTypeKind.PRIVATE,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = chatDetails?.title ?: "Loading…",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (chatDetails?.isVerified == true) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Verified",
                                    tint = extColors.verifiedBadge,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        val subtitle = typingText.ifBlank { chatDetails?.subtitle.orEmpty() }
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (typingText.isNotBlank() || chatDetails?.isOnline == true) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            actions = {
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("chat_overflow_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Chat options",
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (chatDetails?.isMuted == true) stringResource(R.string.action_unmute)
                                    else stringResource(R.string.action_mute),
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (chatDetails?.isMuted == true) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onToggleMute()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Mark as read") },
                            leadingIcon = { Icon(Icons.Filled.MarkChatRead, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onMarkRead()
                            },
                        )
                    }
                }
            },
        )

        // Messages area with atmospheric wallpaper
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_chat_wallpaper),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(extColors.chatWallpaperOverlay),
            )

            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = extColors.chatDatePill,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.empty_messages),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            } else {
                val isGroupChat = chatDetails?.typeKind == ChatTypeKind.BASIC_GROUP ||
                    chatDetails?.typeKind == ChatTypeKind.SUPERGROUP

                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    contentPadding = PaddingValues(vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("messages_list"),
                ) {
                    items(count = messages.size, key = { messages[it].id }) { index ->
                        val msg = messages[index]
                        val olderMsg = messages.getOrNull(index + 1)
                        val newerMsg = messages.getOrNull(index - 1)

                        val isFirstInGroup = olderMsg == null ||
                            olderMsg.isService ||
                            olderMsg.isOutgoing != msg.isOutgoing ||
                            olderMsg.senderUserId != msg.senderUserId ||
                            TelegramFormatters.dayKey(olderMsg.date) != TelegramFormatters.dayKey(msg.date)

                        val isLastInGroup = newerMsg == null ||
                            newerMsg.isService ||
                            newerMsg.isOutgoing != msg.isOutgoing ||
                            newerMsg.senderUserId != msg.senderUserId ||
                            TelegramFormatters.dayKey(newerMsg.date) != TelegramFormatters.dayKey(msg.date)

                        val showDateHeader = olderMsg == null ||
                            TelegramFormatters.dayKey(olderMsg.date) != TelegramFormatters.dayKey(msg.date)

                        Column {
                            if (showDateHeader && msg.date > 0) {
                                DateHeaderPill(text = TelegramFormatters.formatDateHeader(msg.date))
                            }
                            MessageBubbleItem(
                                message = msg,
                                showSenderName = isGroupChat,
                                isFirstInGroup = isFirstInGroup,
                                isLastInGroup = isLastInGroup,
                                onReply = onReply,
                                onCopy = { text -> clipboard.setText(AnnotatedString(text)) },
                                onEdit = onEdit,
                                onDelete = { pendingDelete = it },
                            )
                        }
                    }

                    if (isLoadingMore) {
                        item(key = "loading_more_spinner") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (showScrollToBottom) {
                SmallFloatingActionButton(
                    onClick = { scope.launch { listState.animateScrollToItem(0) } },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                        .testTag("scroll_to_bottom_fab"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Scroll to latest message",
                    )
                }
            }
        }

        // Composer area
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Column {
                AnimatedVisibility(visible = composerContext.replyToMessage != null || composerContext.editingMessage != null) {
                    val activeReply = composerContext.replyToMessage
                    val activeEdit = composerContext.editingMessage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (activeEdit != null) Icons.Filled.Edit else Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activeEdit != null) "Editing message" else "Reply to ${activeReply?.senderName.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = activeEdit?.text ?: activeReply?.text.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (activeEdit != null) draftText = ""
                                onClearComposerContext()
                            },
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.testTag("attach_photo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = stringResource(R.string.action_attach),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    TextField(
                        value = draftText,
                        onValueChange = {
                            draftText = it
                            if (it.isNotEmpty() && composerContext.editingMessage == null) onTyping()
                        },
                        placeholder = { Text(stringResource(R.string.message_placeholder)) },
                        maxLines = 5,
                        shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_composer_input"),
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            if (draftText.isNotBlank()) {
                                onSendText(draftText)
                                draftText = ""
                            }
                        },
                        enabled = draftText.isNotBlank(),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (draftText.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                            .testTag("send_message_button"),
                    ) {
                        Icon(
                            imageVector = if (composerContext.editingMessage != null) Icons.Filled.Edit else Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.action_send),
                            tint = if (draftText.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { msg ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete message?") },
            text = { Text("This message will be permanently deleted from the conversation.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMessage(msg)
                        pendingDelete = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showInfoSheet && chatDetails != null) {
        ModalBottomSheet(onDismissRequest = { showInfoSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TelegramAvatar(
                    title = chatDetails.title,
                    seedId = chatDetails.chatId,
                    avatarPath = chatDetails.avatarPath,
                    size = 84.dp,
                    isOnline = chatDetails.isOnline,
                    chatTypeKind = chatDetails.typeKind,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = chatDetails.title,
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (chatDetails.subtitle.isNotBlank()) {
                    Text(
                        text = chatDetails.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (chatDetails.isOnline) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (chatDetails.username.isNotBlank()) {
                    DetailInfoRow("Username", "@${chatDetails.username}")
                }
                if (chatDetails.phoneNumber.isNotBlank()) {
                    DetailInfoRow("Phone", "+${chatDetails.phoneNumber.trimStart('+')}")
                }
                if (chatDetails.description.isNotBlank()) {
                    DetailInfoRow("About", chatDetails.description)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListLayoutInfo.totalItemsInfoCountOrZero(): Int =
    totalItemsCount
