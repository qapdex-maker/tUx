package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppPreferences
import com.example.core.model.CursorStyle
import com.example.core.model.EnvStatus
import com.example.core.model.LineType
import com.example.core.model.TerminalSessionState
import com.example.ui.components.StatusDot
import com.example.ui.components.parseAnsiString
import com.example.ui.components.stripAnsi
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalColorScheme
import com.example.ui.theme.toScheme
import kotlinx.coroutines.delay

@Composable
fun TerminalScreen(
    preferences: AppPreferences,
    envStatus: EnvStatus,
    sessions: List<TerminalSessionState>,
    activeSession: TerminalSessionState?,
    toastMessage: String?,
    onShowToast: (String) -> Unit,
    onClearToast: () -> Unit,
    onExecuteCommand: (String) -> Unit,
    onInterruptCommand: () -> Unit,
    onClearScreen: () -> Unit,
    onNewTab: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onStartEnv: () -> Unit,
    onStopEnv: () -> Unit,
    onRestartEnv: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLimitations: () -> Unit
) {
    val strings = LocalAppStrings.current
    val scheme = preferences.terminalScheme.toScheme()
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var inputText by remember(activeSession?.id) { mutableStateOf("") }
    var historyIndex by remember(activeSession?.id) { mutableIntStateOf(-1) }
    var ctrlActive by remember { mutableStateOf(false) }
    var altActive by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showZoomBadge by remember { mutableStateOf(false) }
    var liveFontSize by remember(preferences.fontSizeSp) { mutableStateOf(preferences.fontSizeSp) }

    val listState = rememberLazyListState()

    LaunchedEffect(toastMessage) {
        if (!toastMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMessage)
            onClearToast()
        }
    }

    LaunchedEffect(showZoomBadge) {
        if (showZoomBadge) {
            delay(1400)
            showZoomBadge = false
        }
    }

    LaunchedEffect(activeSession?.lines?.size, activeSession?.id) {
        val count = activeSession?.lines?.size ?: 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    fun copyFullOutput() {
        val text = activeSession?.lines.orEmpty().joinToString("\n") { stripAnsi(it.text) }
        if (text.isNotBlank()) {
            clipboard.setText(AnnotatedString(text))
        }
    }

    fun pasteFromClipboard() {
        val clip = clipboard.getText()?.text
        if (!clip.isNullOrEmpty()) {
            inputText += clip
        }
    }

    fun submitInput() {
        val cmd = inputText
        inputText = ""
        historyIndex = -1
        ctrlActive = false
        altActive = false
        onExecuteCommand(cmd)
    }

    fun handleHistory(up: Boolean) {
        val history = activeSession?.commandHistory.orEmpty()
        if (history.isEmpty()) return
        if (up) {
            val next = if (historyIndex == -1) history.lastIndex else (historyIndex - 1).coerceAtLeast(0)
            historyIndex = next
            inputText = history[next]
        } else {
            if (historyIndex == -1) return
            val next = historyIndex + 1
            if (next > history.lastIndex) {
                historyIndex = -1
                inputText = ""
            } else {
                historyIndex = next
                inputText = history[next]
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = scheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            val isExpandedTablet = maxWidth >= 840.dp

            Row(modifier = Modifier.fillMaxSize()) {
                // Optional adaptive side panel on tablets
                if (isExpandedTablet) {
                    TabletSessionSidebar(
                        scheme = scheme,
                        envStatus = envStatus,
                        username = preferences.linuxUsername,
                        sessions = sessions,
                        activeSessionId = activeSession?.id,
                        onSelectTab = onSelectTab,
                        onCloseTab = onCloseTab,
                        onNewTab = onNewTab,
                        onStartEnv = onStartEnv,
                        onStopEnv = onStopEnv,
                        onRestartEnv = onRestartEnv,
                        onOpenLimitations = onOpenLimitations,
                        onOpenSettings = onOpenSettings
                    )
                    VerticalDivider(color = scheme.foreground.copy(alpha = 0.12f))
                }

                // Main terminal workspace column
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Compact Top Header + Tab Bar
                    Surface(color = scheme.barBackground, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Brand + Status pill
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .weight(1f)
                                ) {
                                    StatusDot(envStatus)
                                    Text(
                                        text = "tUx",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = scheme.foreground
                                    )
                                    Text(
                                        text = "ubuntu 24.04",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = scheme.systemText.copy(alpha = 0.8f)
                                    )
                                }

                                IconButton(
                                    onClick = { onNewTab() },
                                    modifier = Modifier.testTag("terminal_new_tab_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.Add,
                                        contentDescription = strings.newTab,
                                        tint = scheme.foreground
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (envStatus == EnvStatus.RUNNING) onRestartEnv() else onStartEnv()
                                    },
                                    modifier = Modifier.testTag("terminal_env_quick_button")
                                ) {
                                    Icon(
                                        if (envStatus == EnvStatus.RUNNING) Icons.Outlined.Refresh else Icons.Outlined.PlayArrow,
                                        contentDescription = if (envStatus == EnvStatus.RUNNING) strings.restart else strings.start,
                                        tint = if (envStatus == EnvStatus.RUNNING) scheme.promptUser else scheme.cursorColor
                                    )
                                }
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.testTag("terminal_settings_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.Settings,
                                        contentDescription = strings.settings,
                                        tint = scheme.foreground
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { showMenu = true },
                                        modifier = Modifier.testTag("terminal_menu_button")
                                    ) {
                                        Icon(
                                            Icons.Outlined.MoreVert,
                                            contentDescription = strings.envControl,
                                            tint = scheme.foreground
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showMenu,
                                        onDismissRequest = { showMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(strings.copyOutput) },
                                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                            onClick = {
                                                copyFullOutput()
                                                showMenu = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.pasteClipboard) },
                                            leadingIcon = { Icon(Icons.Outlined.ContentPaste, null) },
                                            onClick = {
                                                pasteFromClipboard()
                                                showMenu = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.clearScreen) },
                                            leadingIcon = { Icon(Icons.Outlined.DeleteSweep, null) },
                                            onClick = {
                                                onClearScreen()
                                                showMenu = false
                                            }
                                        )
                                        HorizontalDivider()
                                        if (envStatus == EnvStatus.RUNNING) {
                                            DropdownMenuItem(
                                                text = { Text(strings.stop) },
                                                leadingIcon = { Icon(Icons.Outlined.Stop, null) },
                                                onClick = {
                                                    onStopEnv()
                                                    showMenu = false
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.restart) },
                                                leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                                                onClick = {
                                                    onRestartEnv()
                                                    showMenu = false
                                                }
                                            )
                                        } else {
                                            DropdownMenuItem(
                                                text = { Text(strings.start) },
                                                leadingIcon = { Icon(Icons.Outlined.PlayArrow, null) },
                                                onClick = {
                                                    onStartEnv()
                                                    showMenu = false
                                                }
                                            )
                                        }
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(strings.limitsScreenTitle) },
                                            leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                            onClick = {
                                                onOpenLimitations()
                                                showMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Horizontal tab strip on compact/medium devices
                            if (!isExpandedTablet) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    sessions.forEach { session ->
                                        val selected = session.id == activeSession?.id
                                        TerminalTabChip(
                                            title = session.title,
                                            selected = selected,
                                            scheme = scheme,
                                            closeContentDesc = strings.closeTab,
                                            onSelect = { onSelectTab(session.id) },
                                            onClose = { onCloseTab(session.id) }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = scheme.foreground.copy(alpha = 0.1f))
                        }
                    }

                    // Stopped Banner
                    AnimatedVisibility(visible = envStatus == EnvStatus.STOPPED) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.envStoppedBanner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = onStartEnv,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("terminal_restart_banner_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Text(strings.startEnvironment)
                                }
                            }
                        }
                    }

                    // Scrollable ANSI Terminal Output Canvas with Pinch-to-Zoom
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, _, zoom, _ ->
                                    if (zoom != 1f) {
                                        val next = (liveFontSize * zoom).coerceIn(11f, 22f)
                                        liveFontSize = next
                                        onFontSizeChange(next)
                                        showZoomBadge = true
                                    }
                                }
                            }
                    ) {
                        SelectionContainer {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(
                                    items = activeSession?.lines.orEmpty(),
                                    key = { it.id }
                                ) { line ->
                                    val defaultColor = when (line.type) {
                                        LineType.COMMAND -> scheme.commandText
                                        LineType.STDERR -> scheme.errorText
                                        LineType.SYSTEM -> scheme.systemText
                                        LineType.PROMPT_INFO -> scheme.promptUser
                                        LineType.STDOUT -> scheme.foreground
                                    }
                                    val annotated = remember(line.text, defaultColor, scheme.id) {
                                        parseAnsiString(line.text, defaultColor, scheme)
                                    }
                                    Text(
                                        text = annotated,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = liveFontSize.sp,
                                        lineHeight = (liveFontSize * 1.42f).sp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        // Floating zoom pill
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showZoomBadge,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = scheme.barBackground.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, scheme.cursorColor.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = strings.fontSizeIndicator(liveFontSize.toInt()),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = scheme.foreground,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Active Prompt Input Bar
                    Surface(
                        color = scheme.barBackground,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            HorizontalDivider(color = scheme.foreground.copy(alpha = 0.1f))
                            val promptPrefix = "${preferences.linuxUsername}@tux-ubuntu:${activeSession?.workingDirDisplay ?: "~"}$"
                            val cursorChar = when (preferences.cursorStyle) {
                                CursorStyle.BLOCK -> "▌"
                                CursorStyle.UNDERLINE -> "_"
                                CursorStyle.BAR -> "|"
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (activeSession?.isCommandRunning == true) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = scheme.cursorColor
                                    )
                                    Spacer(Modifier.width(8.dp))
                                } else {
                                    Text(
                                        text = promptPrefix,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = (liveFontSize * 0.9f).coerceAtLeast(10.5f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.promptUser,
                                        modifier = Modifier.padding(end = 6.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            text = "$cursorChar ${strings.commandPlaceholder}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = liveFontSize.sp,
                                            color = scheme.foreground.copy(alpha = 0.35f),
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { updated ->
                                            if (ctrlActive && updated.length == inputText.length + 1) {
                                                val lastChar = updated.last().lowercaseChar()
                                                when (lastChar) {
                                                    'c' -> onInterruptCommand()
                                                    'l' -> onClearScreen()
                                                    'd' -> onExecuteCommand("exit")
                                                    else -> inputText = updated
                                                }
                                                ctrlActive = false
                                            } else {
                                                inputText = updated
                                            }
                                        },
                                        textStyle = TextStyle(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = liveFontSize.sp,
                                            color = scheme.commandText
                                        ),
                                        cursorBrush = SolidColor(scheme.cursorColor),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.None,
                                            autoCorrectEnabled = false,
                                            imeAction = ImeAction.Send
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onSend = { submitInput() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("terminal_command_input")
                                            .onPreviewKeyEvent { event ->
                                                if (event.type == KeyEventType.KeyDown) {
                                                    when (event.key) {
                                                        Key.DirectionUp -> {
                                                            handleHistory(up = true)
                                                            true
                                                        }
                                                        Key.DirectionDown -> {
                                                            handleHistory(up = false)
                                                            true
                                                        }
                                                        Key.Enter -> {
                                                            submitInput()
                                                            true
                                                        }
                                                        else -> false
                                                    }
                                                } else false
                                            }
                                    )
                                }

                                if (activeSession?.isCommandRunning == true) {
                                    IconButton(
                                        onClick = onInterruptCommand,
                                        modifier = Modifier.testTag("terminal_interrupt_button")
                                    ) {
                                        Icon(
                                            Icons.Outlined.Stop,
                                            contentDescription = strings.interruptProcess,
                                            tint = scheme.errorText
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { submitInput() },
                                        modifier = Modifier.testTag("terminal_send_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Send,
                                            contentDescription = strings.send,
                                            tint = scheme.cursorColor
                                        )
                                    }
                                }
                            }

                            // Termux-style Extra Keys Bar
                            AnimatedVisibility(visible = preferences.showExtraKeys) {
                                ExtraKeysBar(
                                    scheme = scheme,
                                    ctrlActive = ctrlActive,
                                    altActive = altActive,
                                    onKey = { key ->
                                        if (preferences.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        when (key) {
                                            "ESC" -> {
                                                ctrlActive = false
                                                altActive = false
                                                inputText = ""
                                            }
                                            "TAB" -> inputText += "  "
                                            "CTRL" -> ctrlActive = !ctrlActive
                                            "ALT" -> altActive = !altActive
                                            "↑" -> handleHistory(up = true)
                                            "↓" -> handleHistory(up = false)
                                            "^C" -> onInterruptCommand()
                                            "^D" -> onExecuteCommand("exit")
                                            "^L" -> onClearScreen()
                                            "PASTE" -> pasteFromClipboard()
                                            "COPY" -> copyFullOutput()
                                            else -> inputText += key
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalTabChip(
    title: String,
    selected: Boolean,
    scheme: TerminalColorScheme,
    closeContentDesc: String,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) scheme.background else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, scheme.cursorColor.copy(alpha = 0.6f)) else null
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(onClick = onSelect)
                .padding(start = 12.dp, end = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Terminal,
                contentDescription = null,
                tint = if (selected) scheme.cursorColor else scheme.foreground.copy(alpha = 0.55f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) scheme.foreground else scheme.foreground.copy(alpha = 0.65f)
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_tab_$title")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = closeContentDesc,
                    tint = scheme.foreground.copy(alpha = 0.55f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun ExtraKeysBar(
    scheme: TerminalColorScheme,
    ctrlActive: Boolean,
    altActive: Boolean,
    onKey: (String) -> Unit
) {
    val keys = remember {
        listOf("ESC", "TAB", "CTRL", "ALT", "↑", "↓", "^C", "^L", "/", "-", "~", "|", "PASTE", "COPY")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.barBackground)
            .horizontalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        keys.forEach { key ->
            val isActive = (key == "CTRL" && ctrlActive) || (key == "ALT" && altActive)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(40.dp)
                    .widthIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isActive) scheme.keyBgActive else scheme.keyBg)
                    .clickable { onKey(key) }
                    .padding(horizontal = 10.dp)
                    .testTag("extra_key_$key"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = key,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) Color.White else scheme.keyFg
                )
            }
        }
    }
}

@Composable
private fun TabletSessionSidebar(
    scheme: TerminalColorScheme,
    envStatus: EnvStatus,
    username: String,
    sessions: List<TerminalSessionState>,
    activeSessionId: String?,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onStartEnv: () -> Unit,
    onStopEnv: () -> Unit,
    onRestartEnv: () -> Unit,
    onOpenLimitations: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .width(248.dp)
            .fillMaxHeight()
            .background(scheme.barBackground)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = strings.sessionPanelTitle.uppercase(),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = scheme.systemText.copy(alpha = 0.75f)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sessions.forEach { session ->
                val selected = session.id == activeSessionId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) scheme.background else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, scheme.cursorColor.copy(alpha = 0.5f)) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelectTab(session.id) }
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusDot(if (envStatus == EnvStatus.RUNNING) EnvStatus.RUNNING else EnvStatus.STOPPED)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.title,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.foreground
                            )
                            Text(
                                text = "$username:${session.workingDirDisplay}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = scheme.systemText.copy(alpha = 0.75f)
                            )
                        }
                        IconButton(onClick = { onCloseTab(session.id) }) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = strings.closeTab,
                                tint = scheme.foreground.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onNewTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(strings.newTab)
            }
        }

        HorizontalDivider(color = scheme.foreground.copy(alpha = 0.12f))
        Text(
            text = strings.quickActionsTitle.uppercase(),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = scheme.systemText.copy(alpha = 0.75f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { if (envStatus == EnvStatus.RUNNING) onStopEnv() else onStartEnv() },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(if (envStatus == EnvStatus.RUNNING) strings.stop else strings.start, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onRestartEnv,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(strings.restart, fontSize = 12.sp)
            }
        }
        OutlinedButton(
            onClick = onOpenLimitations,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.limitsScreenTitle, fontSize = 12.sp)
        }
        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.settings, fontSize = 12.sp)
        }
    }
}
