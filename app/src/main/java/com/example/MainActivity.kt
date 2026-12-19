package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.TelegramAuthState
import com.example.data.ThemeMode
import com.example.ui.MainTab
import com.example.ui.MainViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.chats.ChatDetailScreen
import com.example.ui.chats.ChatsScreen
import com.example.ui.contacts.ContactsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.TeleFlowTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as TeleFlowApplication
        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(
                    repository = app.telegramRepository,
                    themePreferences = app.themePreferences,
                ),
            )
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            TeleFlowTheme(darkTheme = darkTheme) {
                TeleFlowRoot(viewModel = viewModel, themeMode = themeMode)
            }
        }
    }
}

@Composable
private fun TeleFlowRoot(viewModel: MainViewModel, themeMode: ThemeMode) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val authBusy by viewModel.authBusy.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (authState != TelegramAuthState.Ready) {
        AuthScreen(
            authState = authState,
            isBusy = authBusy,
            errorMessage = authError,
            onClearError = viewModel::clearAuthError,
            onRetryInit = viewModel::retryInitialize,
            onSubmitPhone = viewModel::submitPhone,
            onSubmitCode = viewModel::submitCode,
            onResendCode = viewModel::resendCode,
            onSubmitPassword = viewModel::submitPassword,
            onSubmitRegistration = viewModel::submitRegistration,
            onEditPhone = viewModel::editPhoneNumber,
        )
        return
    }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val chats by viewModel.filteredChats.collectAsStateWithLifecycle()
    val chatFilter by viewModel.chatFilter.collectAsStateWithLifecycle()
    val chatSearchQuery by viewModel.chatSearchQuery.collectAsStateWithLifecycle()
    val contacts by viewModel.filteredContacts.collectAsStateWithLifecycle()
    val contactsSearchQuery by viewModel.contactsSearchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val activeChatDetails by viewModel.activeChatDetails.collectAsStateWithLifecycle()
    val activeTypingText by viewModel.activeTypingText.collectAsStateWithLifecycle()
    val composerContext by viewModel.composerContext.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMoreMessages.collectAsStateWithLifecycle()
    val storageSummary by viewModel.storageSummary.collectAsStateWithLifecycle()
    val totalUnread by viewModel.totalUnreadCount.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        if (isExpanded) {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    NavigationRail {
                        Spacer(modifier = Modifier.weight(0.2f))
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { TabIcon(tab = tab, selected = selected, unreadCount = totalUnread) },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                        when (selectedTab) {
                            MainTab.CHATS -> ChatsScreen(
                                chats = chats,
                                searchResults = searchResults,
                                selectedChatId = selectedChatId,
                                selectedFilter = chatFilter,
                                searchQuery = chatSearchQuery,
                                connectionState = connectionState,
                                onSelectFilter = viewModel::setChatFilter,
                                onSearchQueryChange = viewModel::setChatSearchQuery,
                                onChatClick = viewModel::openChat,
                                onNewChatClick = { viewModel.selectTab(MainTab.CONTACTS) },
                                onRefresh = viewModel::refreshChats,
                            )
                            MainTab.CONTACTS -> ContactsScreen(
                                contacts = contacts,
                                globalSearchResults = searchResults,
                                searchQuery = contactsSearchQuery,
                                onSearchQueryChange = viewModel::setContactsSearchQuery,
                                onUserClick = viewModel::openChatWithUser,
                                onChatClick = viewModel::openChat,
                                onAddContact = viewModel::addContact,
                            )
                            MainTab.SETTINGS -> SettingsScreen(
                                currentUser = currentUser,
                                themeMode = themeMode,
                                storageSummary = storageSummary,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onUpdateProfile = viewModel::updateProfile,
                                onClearCache = viewModel::clearCache,
                                onLogOut = viewModel::logOut,
                            )
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (selectedChatId != null) {
                            ChatDetailScreen(
                                chatDetails = activeChatDetails,
                                messages = activeMessages,
                                typingText = activeTypingText,
                                composerContext = composerContext,
                                isLoadingMore = isLoadingMore,
                                showBackButton = false,
                                onBack = viewModel::closeChat,
                                onSendText = viewModel::sendText,
                                onSendPhoto = viewModel::sendPhoto,
                                onTyping = viewModel::notifyTyping,
                                onLoadOlder = viewModel::loadOlderMessages,
                                onReply = viewModel::startReply,
                                onEdit = viewModel::startEdit,
                                onClearComposerContext = viewModel::clearComposerContext,
                                onDeleteMessage = viewModel::deleteMessage,
                                onToggleMute = { selectedChatId?.let(viewModel::toggleMute) },
                                onMarkRead = { selectedChatId?.let(viewModel::markChatRead) },
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    modifier = Modifier.size(84.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (selectedChatId != null) {
                Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                    ChatDetailScreen(
                        chatDetails = activeChatDetails,
                        messages = activeMessages,
                        typingText = activeTypingText,
                        composerContext = composerContext,
                        isLoadingMore = isLoadingMore,
                        showBackButton = true,
                        onBack = viewModel::closeChat,
                        onSendText = viewModel::sendText,
                        onSendPhoto = viewModel::sendPhoto,
                        onTyping = viewModel::notifyTyping,
                        onLoadOlder = viewModel::loadOlderMessages,
                        onReply = viewModel::startReply,
                        onEdit = viewModel::startEdit,
                        onClearComposerContext = viewModel::clearComposerContext,
                        onDeleteMessage = viewModel::deleteMessage,
                        onToggleMute = { selectedChatId?.let(viewModel::toggleMute) },
                        onMarkRead = { selectedChatId?.let(viewModel::markChatRead) },
                        modifier = Modifier.padding(top = padding.calculateTopPadding()),
                    )
                }
            } else {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            MainTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { TabIcon(tab = tab, selected = selected, unreadCount = totalUnread) },
                                    label = { Text(tabLabel(tab)) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) {
                        when (selectedTab) {
                            MainTab.CHATS -> ChatsScreen(
                                chats = chats,
                                searchResults = searchResults,
                                selectedChatId = selectedChatId,
                                selectedFilter = chatFilter,
                                searchQuery = chatSearchQuery,
                                connectionState = connectionState,
                                onSelectFilter = viewModel::setChatFilter,
                                onSearchQueryChange = viewModel::setChatSearchQuery,
                                onChatClick = viewModel::openChat,
                                onNewChatClick = { viewModel.selectTab(MainTab.CONTACTS) },
                                onRefresh = viewModel::refreshChats,
                            )
                            MainTab.CONTACTS -> ContactsScreen(
                                contacts = contacts,
                                globalSearchResults = searchResults,
                                searchQuery = contactsSearchQuery,
                                onSearchQueryChange = viewModel::setContactsSearchQuery,
                                onUserClick = viewModel::openChatWithUser,
                                onChatClick = viewModel::openChat,
                                onAddContact = viewModel::addContact,
                            )
                            MainTab.SETTINGS -> SettingsScreen(
                                currentUser = currentUser,
                                themeMode = themeMode,
                                storageSummary = storageSummary,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onUpdateProfile = viewModel::updateProfile,
                                onClearCache = viewModel::clearCache,
                                onLogOut = viewModel::logOut,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean, unreadCount: Int) {
    when (tab) {
        MainTab.CHATS -> BadgedBox(
            badge = {
                if (unreadCount > 0) {
                    Badge { Text(if (unreadCount > 99) "99+" else unreadCount.toString()) }
                }
            },
        ) {
            Icon(
                imageVector = if (selected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                contentDescription = tabLabel(tab),
            )
        }
        MainTab.CONTACTS -> Icon(
            imageVector = if (selected) Icons.Filled.Contacts else Icons.Outlined.Contacts,
            contentDescription = tabLabel(tab),
        )
        MainTab.SETTINGS -> Icon(
            imageVector = if (selected) Icons.Filled.Settings else Icons.Outlined.Settings,
            contentDescription = tabLabel(tab),
        )
    }
}

@Composable
private fun tabLabel(tab: MainTab): String = when (tab) {
    MainTab.CHATS -> stringResource(R.string.nav_chats)
    MainTab.CONTACTS -> stringResource(R.string.nav_contacts)
    MainTab.SETTINGS -> stringResource(R.string.nav_settings)
}
