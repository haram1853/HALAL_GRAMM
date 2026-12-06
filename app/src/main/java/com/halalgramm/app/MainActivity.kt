package com.halalgramm.app

import android.os.Bundle
import android.widget.VideoView
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import androidx.core.view.WindowCompat
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.content.Intent
import android.provider.Settings
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

private val Ink = Color(0xFF17212B)
private val Muted = Color(0xFF8493A2)
private val Accent = Color(0xFF2AABEE)
private val Canvas = Color(0xFFF4F7FA)

class MainActivity : FragmentActivity() {
    var isAppLocked by mutableStateOf(false)
        private set
    private var biometricPromptActive = false
    override fun onResume() {
        super.onResume()
        val enabled = getSharedPreferences("halalgramm_ui", Context.MODE_PRIVATE).getBoolean("biometric_enabled", false)
        if (enabled && isAppLocked && !biometricPromptActive) {
            biometricPromptActive = true
            showBiometricPrompt("Разблокировать HALAL GRAMM", { isAppLocked = false; biometricPromptActive = false }, { biometricPromptActive = false })
        }
    }
    override fun onPause() {
        if (getSharedPreferences("halalgramm_ui", Context.MODE_PRIVATE).getBoolean("biometric_enabled", false)) isAppLocked = true
        super.onPause()
    }
    fun disableBiometricProtection() {
        isAppLocked = false
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }
    fun requestUnlock() {
        if (!biometricPromptActive) {
            biometricPromptActive = true
            showBiometricPrompt("Разблокировать HALAL GRAMM", { isAppLocked = false; biometricPromptActive = false }, { biometricPromptActive = false })
        }
    }
    fun enrollBiometric(onSuccess: () -> Unit, onError: (String) -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onError("Настрой биометрию или блокировку экрана Android.")
            return
        }
        showBiometricPrompt("Включить защиту HALAL GRAMM", onSuccess, onError)
    }
    private fun showBiometricPrompt(title: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onSuccess() }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { onError(errString.toString()) }
        })
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle("Подтверди личность, чтобы продолжить")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL).build()
        prompt.authenticate(info)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.decorView.setBackgroundColor(android.graphics.Color.rgb(16, 24, 32))
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        isAppLocked = getSharedPreferences("halalgramm_ui", Context.MODE_PRIVATE).getBoolean("biometric_enabled", false)
        if (isAppLocked) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        setContent { HalalGrammApp() }
    }
}

private data class ChatPreview(
    val title: String,
    val message: String,
    val time: String,
    val initials: String,
    val color: Color,
    val unread: Int = 0,
    val chatId: Long? = null,
    val isArchived: Boolean = false,
    val isPinned: Boolean = false,
    val avatarPath: String? = null
)

private data class LocalMessage(val id: Long, val text: String, val mine: Boolean, val mediaType: String, val filePath: String?)

private val sampleChats = listOf(
    ChatPreview("Избранное", "Заметки и сохранённые сообщения", "10:42", "★", Color(0xFF6B9DE8)),
    ChatPreview("Команда HALAL_GRAMM", "Добро пожаловать в проект!", "09:18", "H", Color(0xFF26A69A), 2),
    ChatPreview("Новости", "Обновления будут здесь", "Вчера", "N", Color(0xFF9575CD)),
    ChatPreview("Поддержка", "Чем можем помочь?", "Пн", "?", Color(0xFFEF9A62))
)

private val sampleContacts = listOf("Александр", "Амина", "Данияр", "Команда HALAL_GRAMM")

@Composable
private fun HalalGrammApp() {
    var tab by remember { mutableStateOf("Чаты") }
    var selectedChat by remember { mutableStateOf<ChatPreview?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var chatFilter by remember { mutableStateOf("Все") }
    var authScreen by remember { mutableStateOf("connecting") }
    var countryCode by remember { mutableStateOf("+7") }
    var countryName by remember { mutableStateOf("Казахстан") }
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var telegramState by remember { mutableStateOf("Не подключено") }
    var telegramError by remember { mutableStateOf("") }
    var tdManager by remember { mutableStateOf<TdLibManager?>(null) }
    val telegramChats = remember { mutableStateListOf<TelegramChat>() }
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("halalgramm_ui", Context.MODE_PRIVATE) }
    var accentArgb by remember { mutableIntStateOf(preferences.getInt("accent", 0xFF2AABEE.toInt())) }
    var darkTheme by remember { mutableStateOf(preferences.getBoolean("dark_theme", true)) }
    var compactChats by remember { mutableStateOf(preferences.getBoolean("compact_chats", false)) }
    var showAvatars by remember { mutableStateOf(preferences.getBoolean("show_avatars", true)) }
    var showPreviews by remember { mutableStateOf(preferences.getBoolean("show_previews", true)) }
    var cornerRadius by remember { mutableFloatStateOf(preferences.getFloat("corner_radius", 22f)) }
    var messageFontSize by remember { mutableFloatStateOf(preferences.getFloat("message_font_size", 15f)) }
    var chatWallpaperArgb by remember { mutableIntStateOf(preferences.getInt("chat_wallpaper", 0xFF101010.toInt())) }
    var avatarSize by remember { mutableFloatStateOf(preferences.getFloat("avatar_size", 54f)) }
    var rowSpacing by remember { mutableFloatStateOf(preferences.getFloat("row_spacing", 5f)) }
    var messageRadius by remember { mutableFloatStateOf(preferences.getFloat("message_radius", 18f)) }
    var biometricEnabled by remember { mutableStateOf(preferences.getBoolean("biometric_enabled", false)) }
    var myBubbleArgb by remember { mutableIntStateOf(preferences.getInt("my_bubble", 0xFF174D2A.toInt())) }
    var otherBubbleArgb by remember { mutableIntStateOf(preferences.getInt("other_bubble", 0xFF252525.toInt())) }
    var uiStyle by remember { mutableStateOf(preferences.getString("ui_style", "ios") ?: "ios") }
    val accentColor = Color(accentArgb)
    val chatMessages = remember { mutableStateMapOf<Long, List<LocalMessage>>() }
    var telegramContacts by remember { mutableStateOf<List<TelegramContact>>(emptyList()) }
    var telegramProfile by remember { mutableStateOf<TelegramProfile?>(null) }
    val connectTelegram: () -> Unit = {
        telegramError = ""
        if (tdManager == null) {
            authScreen = "connecting"
            tdManager = TdLibManager(
                context,
                onState = { value -> Handler(Looper.getMainLooper()).post {
                    telegramState = value
                    when (value) {
                        "WAIT_PHONE" -> authScreen = "phone"
                        "WAIT_CODE" -> authScreen = "code"
                        "WAIT_PASSWORD" -> authScreen = "password"
                        "READY" -> { authScreen = "none"; tab = "Чаты" }
                        "MISSING_CREDENTIALS", "INIT_FAILED" -> authScreen = "phone"
                    }
                } },
                onChats = { items -> Handler(Looper.getMainLooper()).post { telegramChats.clear(); telegramChats.addAll(items) } },
                onError = { value -> Handler(Looper.getMainLooper()).post { telegramError = value } },
                onMessages = { chatId, items -> Handler(Looper.getMainLooper()).post { chatMessages[chatId] = items.map { LocalMessage(it.id, it.text, it.mine, it.mediaType, it.filePath) } } },
                onProfile = { value -> Handler(Looper.getMainLooper()).post { telegramProfile = value } },
                onContacts = { value -> Handler(Looper.getMainLooper()).post { telegramContacts = value } }
            )
        } else {
            authScreen = when (telegramState) {
                "WAIT_CODE" -> "code"
                "WAIT_PASSWORD" -> "password"
                "READY" -> "none"
                "WAIT_PHONE" -> "phone"
                else -> "connecting"
            }
        }
    }
    LaunchedEffect(Unit) { connectTelegram() }

    val activity = context as? MainActivity
    MaterialTheme(
        shapes = Shapes(small = RoundedCornerShape(22.dp), medium = RoundedCornerShape(26.dp), large = RoundedCornerShape(32.dp)),
        colorScheme = if (darkTheme) darkColorScheme(
            primary = accentColor,
            background = Color(0xFF090B10),
            surface = Color(0xC91B2029),
            surfaceVariant = Color(0xA62C3440),
            onBackground = Color(0xFFEAF0F6),
            onSurface = Color(0xFFEAF0F6),
            onSurfaceVariant = Color(0xFFAAB7C4)
        ) else lightColorScheme(
            primary = accentColor,
            background = Canvas,
            surface = Color(0xDFFFFFFF),
            surfaceVariant = Color(0xBFFFFFFF),
            onBackground = Ink,
            onSurface = Ink,
            onSurfaceVariant = Muted
        )
    ) {
        if (activity?.isAppLocked == true && biometricEnabled) {
            BiometricLockScreen(onUnlock = { activity.requestUnlock() })
            return@MaterialTheme
        }
        BackHandler(enabled = authScreen != "none" || selectedChat != null) {
            if (authScreen != "none") {
                authScreen = if (authScreen == "code") "phone" else "none"
            } else {
                selectedChat = null
            }
        }
        if (authScreen != "none") {
            AuthScreen(
                screen = authScreen,
                phone = phone,
                countryCode = countryCode,
                countryName = countryName,
                code = code,
                password = password,
                telegramState = telegramState,
                telegramError = telegramError,
                onPhoneChange = { phone = it },
                onCountryChange = { name, dial -> countryName = name; countryCode = dial },
                onCodeChange = { code = it },
                onPasswordChange = { password = it },
                onContinue = {
                    when (authScreen) {
                        "phone" -> tdManager?.submitPhone(if (phone.trim().startsWith("+")) phone.trim() else countryCode + phone.filter { it.isDigit() })
                        "code" -> tdManager?.submitCode(code)
                        "password" -> tdManager?.submitPassword(password)
                    }
                },
                onBack = { authScreen = if (authScreen == "code") "phone" else "none" },
                onFinish = { authScreen = "none"; tab = "Настройки" }
            )
        } else if (selectedChat != null) {
            ChatScreen(
                chat = selectedChat!!,
                accent = accentColor,
                cornerRadius = messageRadius,
                messageFontSize = messageFontSize,
                wallpaper = Color(chatWallpaperArgb),
                myBubble = Color(myBubbleArgb),
                otherBubble = Color(otherBubbleArgb),
                uiStyle = uiStyle,
                messages = selectedChat!!.chatId?.let { chatMessages[it] } ?: emptyList(),
                onBack = { selectedChat = null },
                onLoadOlder = { selectedChat?.chatId?.let { tdManager?.loadOlderMessages(it) } },
                onSend = { message ->
                    val id = selectedChat?.chatId
                    if (id != null) tdManager?.sendText(id, message)
                    else telegramError = "Этот диалог не связан с Telegram."
                }
            )
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize().safeDrawingPadding()
                    .background(Brush.verticalGradient(listOf(Color(0xFF0A0D13), Color(0xFF111923), Color(0xFF080A0F)))),
                containerColor = Color.Transparent,
                floatingActionButton = {
                    if (tab == "Чаты") {
                        FloatingActionButton(
                            onClick = { tab = "Контакты"; tdManager?.loadContacts() },
                            containerColor = accentColor,
                            contentColor = Color.White
                        ) { Icon(Icons.Default.Edit, contentDescription = "Новое сообщение") }
                    }
                },
                bottomBar = {
                    if (uiStyle == "ios") {
                        val tabs = listOf("Чаты", "Контакты", "Настройки", "Профиль")
                        val selectedIndex = tabs.indexOf(tab).coerceAtLeast(0)
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp)
                                .height(66.dp).clip(CircleShape)
                                .background(Color(0xA8222A35))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                .padding(5.dp)
                        ) {
                            val segmentWidth = maxWidth / 4
                            val indicatorOffset by animateDpAsState(
                                targetValue = segmentWidth * selectedIndex,
                                animationSpec = tween(280),
                                label = "ios_tab_indicator"
                            )
                            Box(
                                Modifier.offset(x = indicatorOffset).width(segmentWidth).fillMaxHeight()
                                    .clip(CircleShape).background(accentColor.copy(alpha = 0.88f))
                                    .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            )
                            Row(Modifier.fillMaxSize()) {
                                tabs.forEachIndexed { index, title ->
                                    val selected = selectedIndex == index
                                    Column(
                                        modifier = Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable {
                                            when (title) {
                                                "Чаты" -> { tab = title; tdManager?.refreshChats() }
                                                "Контакты" -> { tab = title; tdManager?.loadContacts() }
                                                else -> tab = title
                                            }
                                        },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        when (index) {
                                            0 -> Text("▤", fontSize = 20.sp, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                                            1 -> Text("◉", fontSize = 20.sp, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                                            2 -> Icon(Icons.Default.Settings, contentDescription = null, tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                            else -> Text("●", fontSize = 19.sp, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(title, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    } else {
                        NavigationBar(
                            modifier = Modifier.clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                            modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        ) {
                            NavigationBarItem(selected = tab == "Чаты", onClick = { tab = "Чаты"; tdManager?.refreshChats() },
                                icon = { Text("▤", fontSize = 21.sp) }, label = { Text("Чаты") })
                            NavigationBarItem(selected = tab == "Контакты", onClick = { tab = "Контакты"; tdManager?.loadContacts() },
                                icon = { Text("◉", fontSize = 21.sp) }, label = { Text("Контакты") })
                            NavigationBarItem(selected = tab == "Настройки", onClick = { tab = "Настройки" },
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) }, label = { Text("Настройки") })
                            NavigationBarItem(selected = tab == "Профиль", onClick = { tab = "Профиль" },
                                icon = { Text("●", fontSize = 20.sp) }, label = { Text("Профиль") })
                        }
                    }
                }
            ) { padding ->
                Column(
                    Modifier.fillMaxSize().padding(padding).animateContentSize(tween(220)).pointerInput(tab) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, amount -> totalDrag += amount },
                            onDragEnd = {
                                if (totalDrag < -80f) tab = when (tab) {
                                    "Чаты" -> "Контакты"
                                    "Контакты" -> "Настройки"
                                    else -> tab
                                }
                                if (totalDrag > 80f) tab = when (tab) {
                                    "Настройки" -> "Контакты"
                                    "Контакты" -> "Чаты"
                                    else -> tab
                                }
                                totalDrag = 0f
                            }
                        )
                    }
                ) {
                    Header(
                        title = when (tab) {
                            "Контакты" -> "Контакты"
                            "Настройки" -> "Настройки"
                            "Профиль" -> "Профиль"
                            else -> "Telegram"
                        },
                        subtitle = when (tab) {
                            "Контакты" -> "Люди, с которыми можно связаться"
                            "Настройки" -> "Настрой приложение под себя"
                            "Профиль" -> "Информация об аккаунте"
                            else -> "Твои сообщения"
                        },
                        showSearch = tab == "Чаты",
                        cornerRadius = if (uiStyle == "ios") maxOf(cornerRadius, 28f) else minOf(cornerRadius, 18f),
                        searching = showSearch,
                        search = search,
                        onSearchClick = { showSearch = !showSearch; search = "" },
                        onSearchChange = { search = it }
                    )
                    when (tab) {
                        "Чаты" -> {
                            Text(
                                "Все чаты",
                                Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                            )
                            val realChats = if (telegramState == "READY") telegramChats.map { item ->
                                ChatPreview(
                                    title = item.title,
                                    message = item.lastMessage,
                                    time = if (item.lastMessageDate > 0) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.lastMessageDate * 1000L)) else "",
                                    initials = item.title.take(1).ifBlank { "?" },
                                    color = Color((0xFF000000L or (item.title.hashCode().toLong() and 0x00FFFFFFL)).toLong()),
                                    avatarPath = item.avatarPath,
                                    unread = item.unreadCount,
                                    chatId = item.id,
                                    isArchived = item.isArchived,
                                    isPinned = item.isPinned
                                )
                            } else emptyList()
                            val filtered = realChats.filter { chat ->
                                (when (chatFilter) {
                                    "Архив" -> chat.isArchived
                                    "Закреплённые" -> chat.isPinned && !chat.isArchived
                                    else -> !chat.isArchived
                                }) && (chat.title.contains(search, ignoreCase = true) || chat.message.contains(search, ignoreCase = true))
                            }
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Все", "Закреплённые", "Архив").forEach { filter ->
                                    FilterChip(selected = chatFilter == filter, onClick = { chatFilter = filter }, label = { Text(filter) }, shape = RoundedCornerShape(18.dp))
                                }
                            }
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                items(filtered, key = { it.chatId ?: it.title.hashCode().toLong() }) { chat ->
                                    ChatRow(chat, compactChats, showAvatars, showPreviews, accentColor, if (uiStyle == "ios") maxOf(cornerRadius, 26f) else minOf(cornerRadius, 16f), avatarSize, rowSpacing) {
                                        selectedChat = chat
                                        chat.chatId?.let { tdManager?.loadMessages(it) }
                                    }
                                }
                                if (filtered.isEmpty()) item {
                                    if (telegramState == "READY") {
                                        EmptyState("Чатов пока нет", "Telegram пока не передал диалоги. Потяни список вниз или подожди загрузки.")
                                    } else {
                                        EmptyState("Подключи Telegram", "Войди в аккаунт в настройках — здесь появятся настоящие чаты.")
                                    }
                                }
                            }
                        }
                        "Контакты" -> {
                            if (telegramState != "READY") {
                                EmptyState("Подключи Telegram", "После входа здесь появятся контакты, сохранённые в твоём аккаунте.")
                            } else if (telegramContacts.isEmpty()) {
                                EmptyState("Контактов пока нет", "Telegram не передал сохранённые контакты. Нажми вкладку ещё раз, чтобы обновить список.")
                            } else {
                                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
                                    items(telegramContacts, key = { it.userId }) { contact ->
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp)
                                                .clip(RoundedCornerShape(if (uiStyle == "ios") 28.dp else 18.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .clickable {
                                                    tdManager?.openContact(contact.userId) { chatId ->
                                                        Handler(Looper.getMainLooper()).post {
                                                            selectedChat = ChatPreview(
                                                                title = contact.name,
                                                                message = "",
                                                                time = "",
                                                                initials = contact.name.take(1),
                                                                color = accentColor,
                                                                chatId = chatId
                                                            )
                                                            tdManager?.loadMessages(chatId)
                                                        }
                                                    }
                                                }
                                                .animateContentSize(tween(180))
                                                .padding(horizontal = 17.dp, vertical = 15.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Avatar(contact.name.take(1), accentColor, size = 48f)
                                            Spacer(Modifier.width(14.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(contact.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                                if (contact.username.isNotBlank()) Text("@${contact.username}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                                else if (contact.phone.isNotBlank()) Text(contact.phone, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "Профиль" -> ProfileScreen(
                            profile = telegramProfile,
                            telegramState = telegramState,
                            onSettings = { tab = "Настройки" }
                        )
                        else -> SettingsScreen(
                            accentArgb = accentArgb,
                            darkTheme = darkTheme,
                            compactChats = compactChats,
                            showAvatars = showAvatars,
                            showPreviews = showPreviews,
                            cornerRadius = cornerRadius,
                            messageFontSize = messageFontSize,
                            chatWallpaperArgb = chatWallpaperArgb,
                            avatarSize = avatarSize,
                            rowSpacing = rowSpacing,
                            messageRadius = messageRadius,
                            biometricEnabled = biometricEnabled,
                            uiStyle = uiStyle,
                            myBubbleArgb = myBubbleArgb,
                            otherBubbleArgb = otherBubbleArgb,
                            onUiStyleChange = { value -> uiStyle = value; preferences.edit().putString("ui_style", value).apply() },
                            onMyBubbleChange = { value -> myBubbleArgb = value; preferences.edit().putInt("my_bubble", value).apply() },
                            onOtherBubbleChange = { value -> otherBubbleArgb = value; preferences.edit().putInt("other_bubble", value).apply() },
                            onAvatarSizeChange = { value -> avatarSize = value; preferences.edit().putFloat("avatar_size", value).apply() },
                            onRowSpacingChange = { value -> rowSpacing = value; preferences.edit().putFloat("row_spacing", value).apply() },
                            onMessageRadiusChange = { value -> messageRadius = value; preferences.edit().putFloat("message_radius", value).apply() },
                            onBiometricClick = {
                                (context as? MainActivity)?.enrollBiometric(
                                    onSuccess = {
                                        biometricEnabled = true
                                        preferences.edit().putBoolean("biometric_enabled", true).apply()
                                        (context as? MainActivity)?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                                    },
                                    onError = { telegramError = it }
                                )
                            },
                            onBiometricDisable = {
                                biometricEnabled = false
                                preferences.edit().putBoolean("biometric_enabled", false).apply()
                                (context as? MainActivity)?.disableBiometricProtection()
                            },
                            onCornerRadiusChange = { value -> cornerRadius = value; preferences.edit().putFloat("corner_radius", value).apply() },
                            onMessageFontSizeChange = { value -> messageFontSize = value; preferences.edit().putFloat("message_font_size", value).apply() },
                            onChatWallpaperChange = { value -> chatWallpaperArgb = value; preferences.edit().putInt("chat_wallpaper", value).apply() },
                            onAccentChange = { value -> accentArgb = value; preferences.edit().putInt("accent", value).apply() },
                            onDarkThemeChange = { value -> darkTheme = value; preferences.edit().putBoolean("dark_theme", value).apply() },
                            onCompactChange = { value -> compactChats = value; preferences.edit().putBoolean("compact_chats", value).apply() },
                            onAvatarsChange = { value -> showAvatars = value; preferences.edit().putBoolean("show_avatars", value).apply() },
                            onPreviewsChange = { value -> showPreviews = value; preferences.edit().putBoolean("show_previews", value).apply() },
                            telegramState = telegramState,
                            telegramError = telegramError,
                            telegramProfile = telegramProfile,
                            tdManager = tdManager,
                            onLogin = connectTelegram
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BiometricLockScreen(onUnlock: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(112.dp).clip(RoundedCornerShape(36.dp)).background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text("◎", color = MaterialTheme.colorScheme.primary, fontSize = 62.sp)
            }
            Spacer(Modifier.height(24.dp))
            Text("HALAL GRAMM", color = MaterialTheme.colorScheme.onBackground, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Приложение заблокировано", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            Spacer(Modifier.height(22.dp))
            Button(onClick = onUnlock, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Сканировать отпечаток")
            }
            Spacer(Modifier.height(8.dp))
            Text("Содержимое чатов скрыто до подтверждения личности.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Header(
    title: String,
    subtitle: String,
    showSearch: Boolean,
    cornerRadius: Float,
    searching: Boolean,
    search: String,
    onSearchClick: () -> Unit,
    onSearchChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = cornerRadius.dp, bottomEnd = cornerRadius.dp))
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(bottomStart = cornerRadius.dp, bottomEnd = cornerRadius.dp))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (showSearch) IconButton(onClick = onSearchClick) {
                Icon(Icons.Default.Search, contentDescription = "Поиск", tint = Ink)
            }
        }
        if (showSearch && searching) {
            OutlinedTextField(
                value = search,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                singleLine = true,
                placeholder = { Text("Поиск по чатам") },
                shape = RoundedCornerShape(24.dp)
            )
        }
    }
}

@Composable
private fun ChatRow(
    chat: ChatPreview,
    compact: Boolean,
    showAvatars: Boolean,
    showPreviews: Boolean,
    accent: Color,
    cornerRadius: Float,
    avatarSize: Float = 54f,
    rowSpacing: Float = 5f,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = rowSpacing.dp).animateContentSize(tween(200)).clip(RoundedCornerShape(cornerRadius.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.62f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(cornerRadius.dp)).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (compact) 9.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showAvatars) {
            Avatar(chat.initials, chat.color, chat.avatarPath, avatarSize)
            Spacer(Modifier.width(13.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(chat.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (chat.isPinned) { Spacer(Modifier.width(5.dp)); Text("📌", fontSize = 11.sp) }
            }
            Spacer(Modifier.height(4.dp))
            if (showPreviews) Text(chat.message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(chat.time, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            if (chat.unread > 0) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(accent).padding(horizontal = 7.dp, vertical = 2.dp)) {
                    Text(chat.unread.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Avatar(initials: String, color: Color, imagePath: String? = null, size: Float = 54f) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, imagePath) {
        value = imagePath?.let { path -> withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull() } }
    }
    val loadedBitmap = bitmap
    Box(Modifier.size(size.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        if (loadedBitmap != null) Image(loadedBitmap, contentDescription = "Аватар чата", modifier = Modifier.fillMaxSize())
        else Text(initials, color = Color.White, fontSize = (size * 0.4f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ChatScreen(
    chat: ChatPreview,
    accent: Color,
    cornerRadius: Float,
    messageFontSize: Float,
    wallpaper: Color,
    myBubble: Color,
    otherBubble: Color,
    uiStyle: String,
    messages: List<LocalMessage>,
    onBack: () -> Unit,
    onLoadOlder: () -> Unit,
    onSend: (String) -> Unit
) {
    var draft by remember(chat.title) { mutableStateOf("") }
    val listState = rememberLazyListState()
    var lastPaginationSize by remember(chat.chatId) { mutableIntStateOf(0) }
    LaunchedEffect(listState, messages.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { index ->
                if (messages.size >= 50 && index >= messages.size - 4 && messages.size > lastPaginationSize) {
                    lastPaginationSize = messages.size
                    onLoadOlder()
                }
            }
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().background(MaterialTheme.colorScheme.background).pointerInput(onBack) {
            var totalDrag = 0f
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, amount -> totalDrag += amount },
                onDragEnd = { if (totalDrag > 90f) onBack(); totalDrag = 0f }
            )
        }
    ) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.76f))
                .border(1.dp, Color.White.copy(alpha = 0.10f)).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("‹", Modifier.clickable(onClick = onBack).padding(horizontal = 10.dp), fontSize = 32.sp, color = accent)
            Column(Modifier.weight(1f)) {
                Text(chat.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Telegram • переписка", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(wallpaper)) {
            LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(messages.asReversed(), key = { it.id }) { message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.mine) Arrangement.End else Arrangement.Start) {
                        Surface(
                            color = if (message.mediaType == "sticker") Color.Transparent else if (message.mine) myBubble else otherBubble,
                            shape = RoundedCornerShape(if (uiStyle == "ios") maxOf(cornerRadius, 24f).dp else cornerRadius.dp),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Column(Modifier.padding(if (message.mediaType == "sticker") 2.dp else 9.dp)) {
                                if (message.filePath != null && message.mediaType in listOf("photo", "sticker")) {
                                    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, message.filePath) {
                                        value = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(message.filePath)?.asImageBitmap() }.getOrNull() }
                                    }
                                    val loaded = bitmap
                                    if (loaded != null) Image(loaded, contentDescription = message.mediaType, modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp), contentScale = ContentScale.Fit)
                                    else Text(if (message.mediaType == "sticker") "Загружаю стикер…" else "Загружаю фото…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else if (message.filePath != null && message.mediaType in listOf("video", "animation", "video_note")) {
                                    AndroidView(
                                        factory = { context -> VideoView(context).apply { setVideoPath(message.filePath); setOnPreparedListener { player -> player.isLooping = message.mediaType == "animation"; player.start() } } },
                                        update = { view -> if (view.tag != message.filePath) { view.tag = message.filePath; view.setVideoPath(message.filePath); view.setOnPreparedListener { player -> player.isLooping = message.mediaType == "animation"; player.start() } } },
                                        modifier = Modifier.fillMaxWidth().height(190.dp)
                                    )
                                } else if (message.mediaType != "text") {
                                    Text(when(message.mediaType) {
                                        "photo" -> "📷 Загружаю фото…"
                                        "video" -> "🎥 Загружаю видео…"
                                        "animation" -> "GIF загружается…"
                                        "sticker" -> "Стикер загружается…"
                                        "audio" -> "🎵 Аудио"
                                        "voice" -> "🎤 Голосовое сообщение"
                                        "document" -> "📎 Файл"
                                        else -> "Вложение"
                                    }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                }
                                if (message.text.isNotBlank() && (message.mediaType == "text" || !message.text.startsWith("📷") && !message.text.startsWith("🎥") && message.text != "GIF" && message.text != "Стикер")) {
                                    Text(message.text, color = MaterialTheme.colorScheme.onSurface, fontSize = messageFontSize.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = if (uiStyle == "ios") 26.dp else 16.dp, topEnd = if (uiStyle == "ios") 26.dp else 16.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = if (uiStyle == "ios") 26.dp else 16.dp, topEnd = if (uiStyle == "ios") 26.dp else 16.dp)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it },
                modifier = Modifier.weight(1f), placeholder = { Text("Сообщение") },
                shape = RoundedCornerShape(if (uiStyle == "ios") 28.dp else 16.dp), maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { val value = draft.trim(); if (value.isNotEmpty()) { onSend(value); draft = "" } },
                enabled = draft.isNotBlank(),
                shape = RoundedCornerShape(if (uiStyle == "ios") 26.dp else 14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) { Text("➤") }
        }
    }
}

@Composable
private fun telegramStateLabel(state: String): String = when (state) {
    "Не подключено" -> "не подключено"
    "CONNECTING" -> "подключаем TDLib…"
    "CONFIGURING" -> "настраиваем подключение…"
    "WAIT_PHONE" -> "ожидается номер телефона"
    "WAIT_CODE" -> "ожидается код Telegram"
    "WAIT_PASSWORD" -> "ожидается пароль 2FA"
    "READY" -> "аккаунт подключён"
    "MISSING_CREDENTIALS" -> "не заданы API-ключи"
    "INIT_FAILED" -> "ошибка запуска TDLib"
    "SENDING_PHONE" -> "отправляем запрос кода…"
    "CHECKING_CODE" -> "проверяем код…"
    "CHECKING_PASSWORD" -> "проверяем пароль…"
    else -> state
}


@Composable
private fun ProfileScreen(profile: TelegramProfile?, telegramState: String, onSettings: () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.74f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val path = profile?.avatarPath
                val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, path) {
                    value = path?.let { p -> withContext(Dispatchers.IO) {
                        runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull()
                    } }
                }
                if (bitmap != null) Image(bitmap!!, contentDescription = "Аватар профиля", modifier = Modifier.size(88.dp).clip(CircleShape))
                else Avatar(profile?.name?.take(1) ?: "?", MaterialTheme.colorScheme.primary, size = 88f)
                Spacer(Modifier.height(12.dp))
                Text(profile?.name ?: "Профиль Telegram", color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(profile?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: telegramStateLabel(telegramState),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                if (!profile?.phone.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(profile!!.phone, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
        item { ProfileCategory("Мой аккаунт", "Номер телефона, имя пользователя и информация") }
        item { ProfileCategory("Уведомления", "Звуки, вибрация и уведомления чатов") }
        item { ProfileCategory("Данные и память", "Использование сети и хранилище") }
        item { ProfileCategory("Папки с чатами", "Управление папками и фильтрами") }
        item { ProfileCategory("Устройства", "Активные сеансы Telegram") }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface).clickable(onClick = onSettings).padding(16.dp)) {
                Text("Настройки HALAL GRAMM", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text("Оформление, конфиденциальность и параметры интерфейса", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ProfileCategory(title: String, description: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 24.sp)
    }
}

@Composable
private fun SettingsScreen(
    accentArgb: Int,
    darkTheme: Boolean,
    compactChats: Boolean,
    showAvatars: Boolean,
    showPreviews: Boolean,
    cornerRadius: Float,
    messageFontSize: Float,
    chatWallpaperArgb: Int,
    avatarSize: Float,
    rowSpacing: Float,
    messageRadius: Float,
    biometricEnabled: Boolean,
    uiStyle: String,
    myBubbleArgb: Int,
    otherBubbleArgb: Int,
    onUiStyleChange: (String) -> Unit,
    onMyBubbleChange: (Int) -> Unit,
    onOtherBubbleChange: (Int) -> Unit,
    onAvatarSizeChange: (Float) -> Unit,
    onRowSpacingChange: (Float) -> Unit,
    onMessageRadiusChange: (Float) -> Unit,
    onBiometricClick: () -> Unit,
    onBiometricDisable: () -> Unit,
    onCornerRadiusChange: (Float) -> Unit,
    onMessageFontSizeChange: (Float) -> Unit,
    onChatWallpaperChange: (Int) -> Unit,
    onAccentChange: (Int) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onCompactChange: (Boolean) -> Unit,
    onAvatarsChange: (Boolean) -> Unit,
    onPreviewsChange: (Boolean) -> Unit,
    telegramState: String,
    telegramError: String,
    telegramProfile: TelegramProfile?,
    tdManager: TdLibManager?,
    onLogin: () -> Unit
) {
    val context = LocalContext.current
    var dnsPrimary by remember { mutableStateOf("8.8.8.8") }
    var dnsBackup by remember { mutableStateOf("8.8.4.4") }
    var proxyHost by remember { mutableStateOf("") }
    var proxyPort by remember { mutableStateOf("443") }
    var proxySecret by remember { mutableStateOf("") }
    var networkMessage by remember { mutableStateOf("") }
    val context = LocalContext.current
    var dnsPrimary by remember { mutableStateOf("8.8.8.8") }
    var dnsBackup by remember { mutableStateOf("8.8.4.4") }
    val bubbleColors = listOf(0xFFD9FDD3.toInt(), 0xFFBDE3FF.toInt(), 0xFFE7D9FF.toInt(), 0xFFFFE0B2.toInt(), 0xFFFFD8E5.toInt(), 0xFFFFFFFF.toInt(), 0xFF263746.toInt(), 0xFF353044.toInt())
    val presets = listOf(
        0xFF2AABEE.toInt(), 0xFF6C63FF.toInt(), 0xFF18A879.toInt(),
        0xFFFF8A45.toInt(), 0xFFE05283.toInt(), 0xFF202A35.toInt()
    )
    val wallpaperPresets = listOf(
        0xFFF4F7FA.toInt(), 0xFFEAF4F8.toInt(), 0xFFF4F0E8.toInt(),
        0xFFEDE9F8.toInt(), 0xFF18232D.toInt(), 0xFF000000.toInt()
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Аккаунт Telegram", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    if (telegramProfile != null) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val avatarBitmap = remember(telegramProfile.avatarPath) {
                                telegramProfile.avatarPath?.let { path -> BitmapFactory.decodeFile(path)?.asImageBitmap() }
                            }
                            if (avatarBitmap != null) {
                                Image(avatarBitmap, contentDescription = "Аватар профиля", modifier = Modifier.size(68.dp).clip(CircleShape))
                            } else {
                                Avatar(telegramProfile.name.take(1).ifBlank { "?" }, Color(0xFF2AABEE))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(telegramProfile.name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Text(if (telegramProfile.username.isNotBlank()) "@${telegramProfile.username}" else "Без username", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                Text(if (telegramProfile.phone.isNotBlank()) "+${telegramProfile.phone}" else "Номер скрыт", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                        }
                    } else {
                        Text("Подключи свой Telegram, чтобы загрузить профиль и диалоги.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Состояние: ${telegramStateLabel(telegramState)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    if (telegramError.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(telegramError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("Войти в Telegram") }
                    Spacer(Modifier.height(4.dp))
                    Text("Код обычно приходит в официальный Telegram. Вводи номер с кодом страны.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Сеть и подключение", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("DNS-серверы", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    OutlinedTextField(value = dnsPrimary, onValueChange = { dnsPrimary = it }, label = { Text("Основной DNS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dnsBackup, onValueChange = { dnsBackup = it }, label = { Text("Резервный DNS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Пример: 8.8.8.8 и 8.8.4.4. Android не позволяет обычному приложению менять системный DNS только для себя. Для применения DNS открой системные настройки сети и настрой его там.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    OutlinedButton(onClick = {
                        try { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                        catch (_: Exception) { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Открыть настройки сети Android") }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f))
                    Text("MTProto Proxy", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    OutlinedTextField(value = proxyHost, onValueChange = { proxyHost = it }, label = { Text("Сервер / IP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = proxyPort, onValueChange = { proxyPort = it.filter(Char::isDigit).take(5) }, label = { Text("Порт") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = proxySecret, onValueChange = { proxySecret = it }, label = { Text("Секрет MTProto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        tdManager?.addMtprotoProxy(proxyHost, proxyPort, proxySecret) { result ->
                            Handler(Looper.getMainLooper()).post { networkMessage = result }
                        } ?: run { networkMessage = "Сначала запусти подключение Telegram." }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Добавить и включить прокси") }
                    OutlinedButton(onClick = {
                        tdManager?.disableProxy { result -> Handler(Looper.getMainLooper()).post { networkMessage = result } }
                            ?: run { networkMessage = "TDLib ещё не запущена." }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Отключить прокси") }
                    if (networkMessage.isNotBlank()) Text(networkMessage, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    Text("Прокси должен быть предоставлен доверенным источником. Не публикуй секрет.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("DNS и сеть", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = dnsPrimary, onValueChange = { dnsPrimary = it }, label = { Text("Основной DNS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dnsBackup, onValueChange = { dnsBackup = it }, label = { Text("Резервный DNS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Пример Google DNS: 8.8.8.8 и 8.8.4.4. Это адреса DNS, не прокси. Приложение не может само изменить системный DNS Android — настрой его в параметрах Wi‑Fi вручную.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Button(onClick = {
                        try { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                        catch (_: Exception) { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Открыть настройки Wi‑Fi") }
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Защита приложения", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(if (biometricEnabled) "Защита включена: при возвращении в приложение потребуется подтверждение." else "Используй отпечаток пальца или системную блокировку Android.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    if (biometricEnabled) OutlinedButton(onClick = onBiometricDisable, modifier = Modifier.fillMaxWidth()) { Text("Отключить биометрию") }
                    else Button(onClick = onBiometricClick, modifier = Modifier.fillMaxWidth()) { Text("Включить биометрию") }
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Стиль интерфейса", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(selected = uiStyle == "ios", onClick = { onUiStyleChange("ios") }, label = { Text("iOS") })
                        FilterChip(selected = uiStyle == "android", onClick = { onUiStyleChange("android") }, label = { Text("Android") })
                    }
                    Text(if (uiStyle == "ios") "Округлённые панели и карточки в стиле iOS." else "Более строгие поверхности и стандартные Android-формы.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Оформление", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    Text("Выбери акцентный цвет приложения", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    PreferenceSwitch("Тёмная тема", "Включить тёмное оформление приложения", darkTheme, onDarkThemeChange)
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f))
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        presets.forEach { colorValue ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(Color(colorValue))
                                    .clickable { onAccentChange(colorValue) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (accentArgb == colorValue) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Цвет сохраняется на устройстве.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Гибкая настройка", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("Настрой внешний вид под себя — изменения сохраняются автоматически.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Скругление карточек", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Text("${cornerRadius.toInt()} dp", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(value = cornerRadius, onValueChange = onCornerRadiusChange, valueRange = 10f..30f)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Размер текста сообщений", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Text("${messageFontSize.toInt()} sp", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(value = messageFontSize, onValueChange = onMessageFontSizeChange, valueRange = 12f..20f)
                    Spacer(Modifier.height(8.dp))
                    Text("Фон переписки", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        wallpaperPresets.forEach { colorValue ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(Color(colorValue))
                                    .clickable { onChatWallpaperChange(colorValue) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (chatWallpaperArgb == colorValue) Text("✓", color = if (colorValue == 0xFF18232D.toInt()) Color.White else Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text("Цвет моих сообщений", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        bubbleColors.forEach { colorValue -> Box(Modifier.size(28.dp).clip(CircleShape).background(Color(colorValue)).clickable { onMyBubbleChange(colorValue) }, contentAlignment = Alignment.Center) { if (myBubbleArgb == colorValue) Text("✓", color = Color.Black, fontSize = 11.sp) } }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Цвет входящих сообщений", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        bubbleColors.forEach { colorValue -> Box(Modifier.size(28.dp).clip(CircleShape).background(Color(colorValue)).clickable { onOtherBubbleChange(colorValue) }, contentAlignment = Alignment.Center) { if (otherBubbleArgb == colorValue) Text("✓", color = Color.Black, fontSize = 11.sp) } }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Размер аватара", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Text("${avatarSize.toInt()} dp", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    }
                    Slider(value = avatarSize, onValueChange = onAvatarSizeChange, valueRange = 40f..68f)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Отступы между чатами", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Text("${rowSpacing.toInt()} dp", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    }
                    Slider(value = rowSpacing, onValueChange = onRowSpacingChange, valueRange = 0f..12f)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Скругление сообщений", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Text("${messageRadius.toInt()} dp", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    }
                    Slider(value = messageRadius, onValueChange = onMessageRadiusChange, valueRange = 8f..30f)
                    Spacer(Modifier.height(8.dp))
                    Text("Обои, цвета сообщений и стиль интерфейса сохраняются на устройстве.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    Text("Список чатов", Modifier.padding(top = 10.dp, bottom = 8.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    PreferenceSwitch("Компактный список", "Больше диалогов помещается на экране", compactChats, onCompactChange)
                    HorizontalDivider(color = Color(0xFFEFF2F5))
                    PreferenceSwitch("Показывать аватары", "Круглые изображения рядом с чатами", showAvatars, onAvatarsChange)
                    HorizontalDivider(color = Color(0xFFEFF2F5))
                    PreferenceSwitch("Предпросмотр сообщений", "Показывать текст последнего сообщения", showPreviews, onPreviewsChange)
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("О приложении", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("HALAL GRAMM • ранняя версия 0.2.0", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Text("Настройки интерфейса и тема сохраняются после перезапуска.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun PreferenceSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AuthScreen(
    screen: String,
    phone: String,
    countryCode: String,
    countryName: String,
    code: String,
    password: String,
    telegramState: String,
    telegramError: String,
    onPhoneChange: (String) -> Unit,
    onCountryChange: (String, String) -> Unit,
    onCodeChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(MaterialTheme.colorScheme.surface).padding(horizontal = 24.dp, vertical = 20.dp)) {
        Text("‹ Назад", Modifier.clickable(onClick = onBack), color = Accent, fontSize = 16.sp)
        Spacer(Modifier.height(42.dp))
        Text("HALAL GRAMM", color = MaterialTheme.colorScheme.onSurface, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (telegramError.isNotBlank()) {
            Text(telegramError, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
        }
        when (screen) {
            "phone" -> {
                var countryMenu by remember { mutableStateOf(false) }
                val countries = listOf("Казахстан" to "+7", "Россия" to "+7", "Украина" to "+380", "Беларусь" to "+375", "Узбекистан" to "+998", "Кыргызстан" to "+996", "Таджикистан" to "+992", "Германия" to "+49", "Нидерланды" to "+31", "США" to "+1", "Великобритания" to "+44", "Турция" to "+90")
                Text("Вход по номеру", color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Выбери страну и введи номер без кода страны. Состояние: $telegramState", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                Box {
                    OutlinedButton(onClick = { countryMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("$countryName  $countryCode  ▾") }
                    DropdownMenu(expanded = countryMenu, onDismissRequest = { countryMenu = false }) {
                        countries.forEach { item ->
                            DropdownMenuItem(text = { Text("${item.first} (${item.second})") }, onClick = { onCountryChange(item.first, item.second); countryMenu = false })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone, onValueChange = onPhoneChange,
                    modifier = Modifier.fillMaxWidth(), label = { Text("Номер телефона") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onContinue, enabled = phone.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text("Продолжить")
                }
            }
            "code" -> {
                Text("Подтверждение", color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Введи код, который Telegram отправил в приложение или SMS.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = code, onValueChange = onCodeChange,
                    modifier = Modifier.fillMaxWidth(), label = { Text("Код подтверждения") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onContinue, enabled = code.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text("Продолжить")
                }
            }
            "password" -> {
                Text("Двухэтапная проверка", color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text("Введи пароль двухэтапной проверки Telegram.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(value = password, onValueChange = onPasswordChange, modifier = Modifier.fillMaxWidth(), label = { Text("Пароль 2FA") }, singleLine = true)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onContinue, enabled = password.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Подтвердить") }
            }
            else -> {
                Text("Подключение…", color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text(telegramState, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}
