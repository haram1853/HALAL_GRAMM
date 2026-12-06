package com.halalgramm.app

import android.content.Context
import android.os.Build
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class TelegramChat(
    val id: Long,
    val title: String,
    val unreadCount: Int,
    val lastMessage: String,
    val lastMessageDate: Int,
    val isArchived: Boolean = false,
    val isPinned: Boolean = false,
    val avatarPath: String? = null
)

data class TelegramMessage(val id: Long, val text: String, val mine: Boolean, val date: Int, val mediaType: String = "text", val filePath: String? = null, val fileId: Int = 0)
data class TelegramContact(val userId: Long, val name: String, val username: String, val phone: String)
data class TelegramProfile(val name: String, val username: String, val phone: String, val avatarPath: String? = null)

class TdLibManager(
    context: Context,
    private val onState: (String) -> Unit,
    private val onChats: (List<TelegramChat>) -> Unit,
    private val onError: (String) -> Unit,
    private val onMessages: (Long, List<TelegramMessage>) -> Unit = { _, _ -> },
    private val onProfile: (TelegramProfile) -> Unit = {},
    private val onContacts: (List<TelegramContact>) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val chats = ConcurrentHashMap<Long, TelegramChat>()
    private val messageCache = ConcurrentHashMap<Long, MutableList<TelegramMessage>>()
    private val photoFiles = ConcurrentHashMap<Int, Long>()
    private val messageFiles = ConcurrentHashMap<Int, Pair<Long, Long>>()
    private val membership = ConcurrentHashMap<Long, Boolean>()
    @Volatile private var profilePhotoFileId: Int = 0
    @Volatile private var client: Client? = null
    @Volatile private var ready = false
    @Volatile private var initialized = false
    @Volatile private var authState = "CONNECTING"

    init {
        val apiId = BuildConfig.TELEGRAM_API_ID
        val apiHash = BuildConfig.TELEGRAM_API_HASH.trim()
        if (apiId <= 0 || apiHash.isBlank()) {
            setState("MISSING_CREDENTIALS")
            onError("В APK не попали Telegram API ID/API Hash. Проверь GitHub Secrets и пересобери APK.")
        } else {
            try {
                System.loadLibrary("tdjni")
                client = Client.create(
                    { update -> handleUpdate(update) },
                    { error -> onError("TDLib: ${error.message ?: "неизвестная ошибка"}") },
                    { error -> onError("TDLib: ${error.message ?: "ошибка сети"}") }
                )
                setState("CONNECTING")
            } catch (error: Throwable) {
                setState("INIT_FAILED")
                onError("Не удалось запустить TDLib: ${error.message ?: error.javaClass.simpleName}")
            }
        }
    }

    private fun setState(value: String) {
        authState = value
        onState(value)
    }

    private fun messagePreview(message: TdApi.Message?): String {
        if (message == null) return "Нет сообщений"
        return when (val content = message.content) {
            is TdApi.MessageText -> content.text.text
            is TdApi.MessagePhoto -> "📷 Фото"
            is TdApi.MessageVideo -> "🎥 Видео"
            is TdApi.MessageAnimation -> "GIF"
            is TdApi.MessageSticker -> "Стикер"
            is TdApi.MessageVoiceNote -> "🎤 Голосовое сообщение"
            is TdApi.MessageAudio -> "🎵 Аудио"
            is TdApi.MessageDocument -> "📎 Файл"
            is TdApi.MessageLocation -> "📍 Геопозиция"
            is TdApi.MessageContact -> "Контакт"
            is TdApi.MessagePoll -> "Опрос"
            is TdApi.MessageVideoNote -> "Видеосообщение"
            else -> "Сообщение"
        }.replace("\n", " ").trim().take(180)
    }

    private fun messageMedia(message: TdApi.Message): Pair<String, Int> {
        return when (val content = message.content) {
            is TdApi.MessagePhoto -> "photo" to (content.photo.sizes.lastOrNull()?.photo?.id ?: 0)
            is TdApi.MessageVideo -> "video" to content.video.video.id
            is TdApi.MessageAnimation -> "animation" to content.animation.animation.id
            is TdApi.MessageSticker -> "sticker" to content.sticker.sticker.id
            is TdApi.MessageDocument -> "document" to content.document.document.id
            is TdApi.MessageVideoNote -> "video_note" to content.videoNote.video.id
            is TdApi.MessageAudio -> "audio" to content.audio.audio.id
            is TdApi.MessageVoiceNote -> "voice" to content.voiceNote.voice.id
            else -> "text" to 0
        }
    }

    private fun mapMessage(message: TdApi.Message): TelegramMessage {
        val (kind, fileId) = messageMedia(message)
        val mapped = TelegramMessage(message.id, messagePreview(message), message.isOutgoing, message.date, kind, null, fileId)
        if (fileId != 0) {
            messageFiles[fileId] = message.chatId to message.id
            client?.send(TdApi.DownloadFile(fileId, 16, 0, 0, true)) { result ->
                if (result is TdApi.File && result.local.isDownloadingCompleted && result.local.path.isNotBlank()) {
                    applyMessageFile(message.chatId, message.id, result.local.path)
                }
            }
        }
        return mapped
    }

    private fun applyMessageFile(chatId: Long, messageId: Long, path: String) {
        val list = messageCache[chatId] ?: return
        synchronized(list) {
            val index = list.indexOfFirst { it.id == messageId }
            if (index >= 0 && list[index].filePath != path) {
                list[index] = list[index].copy(filePath = path)
                onMessages(chatId, list.toList())
            }
        }
    }

    private fun putChat(chat: TdApi.Chat) {
        val last = chat.lastMessage
        val existingAvatar = chats[chat.id]?.avatarPath
        chats[chat.id] = TelegramChat(
            id = chat.id,
            title = chat.title,
            unreadCount = chat.unreadCount,
            lastMessage = messagePreview(last),
            lastMessageDate = last?.date ?: 0,
            isArchived = chat.positions.any { it.list is TdApi.ChatListArchive },
            isPinned = chat.positions.any { it.list is TdApi.ChatListMain && it.isPinned },
            avatarPath = existingAvatar
        )
        val photoId = chat.photo?.small?.id ?: 0
        if (photoId != 0) downloadChatPhoto(chat.id, photoId)
        checkMembership(chat)
        publishChats()
    }

    private fun downloadChatPhoto(chatId: Long, fileId: Int) {
        photoFiles[fileId] = chatId
        client?.send(TdApi.DownloadFile(fileId, 16, 0, 0, true)) { result ->
            if (result is TdApi.File && result.local.isDownloadingCompleted && result.local.path.isNotBlank()) {
                applyChatAvatar(chatId, result.local.path)
            }
        }
    }

    private fun applyChatAvatar(chatId: Long, path: String) {
        val old = chats[chatId] ?: return
        if (old.avatarPath != path) {
            chats[chatId] = old.copy(avatarPath = path)
            publishChats()
        }
    }

    fun refreshChats() {
        if (!ready) return
        client?.send(TdApi.LoadChats(null, 100)) { result ->
            if (result is TdApi.Error && result.code != 404) onError("Не удалось обновить чаты (${result.code}): ${result.message}")
        }
        client?.send(TdApi.LoadChats(TdApi.ChatListArchive(), 100)) { result ->
            if (result is TdApi.Error && result.code != 404) onError("Не удалось обновить архив (${result.code}): ${result.message}")
        }
        loadContacts()
    }

    fun loadContacts() {
        if (!ready) return
        client?.send(TdApi.GetContacts()) { result ->
            if (result is TdApi.Users) {
                val ids = result.userIds
                if (ids.isEmpty()) {
                    onContacts(emptyList())
                    return@send
                }
                val loaded = ConcurrentHashMap<Long, TelegramContact>()
                val completed = java.util.concurrent.atomic.AtomicInteger(0)
                ids.forEach { userId ->
                    client?.send(TdApi.GetUser(userId)) { userResult ->
                        if (userResult is TdApi.User) {
                            loaded[userId] = TelegramContact(
                                userId = userResult.id,
                                name = listOf(userResult.firstName, userResult.lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Пользователь Telegram" },
                                username = userResult.usernames?.activeUsernames?.firstOrNull() ?: "",
                                phone = userResult.phoneNumber ?: ""
                            )
                        }
                        if (completed.incrementAndGet() == ids.size) {
                            onContacts(loaded.values.sortedBy { it.name.lowercase(Locale.getDefault()) })
                        }
                    }
                }
            } else if (result is TdApi.Error) {
                onError("Не удалось загрузить контакты (${result.code}): ${result.message}")
            }
        }
    }

    fun openContact(userId: Long, onReady: (Long) -> Unit) {
        if (!ready) {
            onError("Подключение к Telegram ещё не готово.")
            return
        }
        client?.send(TdApi.CreatePrivateChat(userId, false)) { result ->
            if (result is TdApi.Chat) {
                putChat(result)
                onReady(result.id)
            } else if (result is TdApi.Error) {
                onError("Не удалось открыть диалог (${result.code}): ${result.message}")
            }
        }
    }

    private fun checkMembership(chat: TdApi.Chat) {
        when (val type = chat.type) {
            is TdApi.ChatTypeSupergroup -> client?.send(TdApi.GetSupergroup(type.supergroupId)) { result ->
                val allowed = result is TdApi.Supergroup &&
                    result.status !is TdApi.ChatMemberStatusLeft &&
                    result.status !is TdApi.ChatMemberStatusBanned
                membership[chat.id] = allowed
                publishChats()
            }
            is TdApi.ChatTypeBasicGroup -> client?.send(TdApi.GetBasicGroup(type.basicGroupId)) { result ->
                val allowed = result is TdApi.BasicGroup &&
                    result.status !is TdApi.ChatMemberStatusLeft &&
                    result.status !is TdApi.ChatMemberStatusBanned
                membership[chat.id] = allowed
                publishChats()
            }
            else -> {
                membership[chat.id] = true
                publishChats()
            }
        }
    }

    private fun updateLastMessage(chatId: Long, message: TdApi.Message?) {
        val old = chats[chatId] ?: return
        chats[chatId] = old.copy(
            lastMessage = messagePreview(message),
            lastMessageDate = message?.date ?: old.lastMessageDate
        )
        publishChats()
    }

    private fun handleUpdate(update: TdApi.Object) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> when (update.authorizationState) {
                is TdApi.AuthorizationStateWaitTdlibParameters -> {
                    if (initialized) return
                    initialized = true
                    val databaseDir = appContext.filesDir.resolve("tdlib/database")
                    val filesDir = appContext.filesDir.resolve("tdlib/files")
                    databaseDir.mkdirs()
                    filesDir.mkdirs()

                    val parameters = TdApi.SetTdlibParameters()
                    parameters.databaseDirectory = databaseDir.absolutePath
                    parameters.filesDirectory = filesDir.absolutePath
                    parameters.databaseEncryptionKey = ByteArray(0)
                    parameters.useFileDatabase = true
                    parameters.useChatInfoDatabase = true
                    parameters.useMessageDatabase = true
                    parameters.useSecretChats = false
                    parameters.apiId = BuildConfig.TELEGRAM_API_ID
                    parameters.apiHash = BuildConfig.TELEGRAM_API_HASH.trim()
                    parameters.systemLanguageCode = Locale.getDefault().language.ifBlank { "en" }
                    parameters.deviceModel = Build.MODEL ?: "Android"
                    parameters.systemVersion = Build.VERSION.RELEASE ?: "Android"
                    parameters.applicationVersion = BuildConfig.VERSION_NAME
                    setState("CONFIGURING")
                    client?.send(parameters) { result ->
                        if (result is TdApi.Error) {
                            initialized = false
                            setState("INIT_FAILED")
                            onError("Telegram не принял параметры (${result.code}): ${result.message}")
                        }
                    }
                }
                is TdApi.AuthorizationStateWaitPhoneNumber -> setState("WAIT_PHONE")
                is TdApi.AuthorizationStateWaitCode -> setState("WAIT_CODE")
                is TdApi.AuthorizationStateWaitPassword -> setState("WAIT_PASSWORD")
                is TdApi.AuthorizationStateReady -> {
                    ready = true
                    setState("READY")
                    client?.send(TdApi.GetMe()) { result ->
                        if (result is TdApi.User) {
                            val fullName = listOf(result.firstName, result.lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Telegram" }
                            val username = result.usernames?.activeUsernames?.firstOrNull() ?: ""
                            val photoId = result.profilePhoto?.small?.id ?: 0
                            profilePhotoFileId = photoId
                            onProfile(TelegramProfile(fullName, username ?: "", result.phoneNumber ?: ""))
                            if (photoId != 0) client?.send(TdApi.DownloadFile(photoId, 16, 0, 0, true)) { }
                        } else if (result is TdApi.Error) onError("Не удалось загрузить профиль (${result.code}): ${result.message}")
                    }
                    client?.send(TdApi.LoadChats(null, 100)) { result ->
                        if (result is TdApi.Error && result.code != 404) {
                            onError("Не удалось загрузить список чатов (${result.code}): ${result.message}")
                        }
                    }
                    client?.send(TdApi.LoadChats(TdApi.ChatListArchive(), 100)) { result ->
                        if (result is TdApi.Error && result.code != 404) onError("Не удалось загрузить архив (${result.code}): ${result.message}")
                    }
                    loadContacts()
                }
                is TdApi.AuthorizationStateClosing -> {
                    ready = false
                    setState("CLOSING")
                }
                is TdApi.AuthorizationStateClosed -> {
                    ready = false
                    initialized = false
                    setState("CLOSED")
                }
                else -> setState("WAITING")
            }
            is TdApi.UpdateNewChat -> putChat(update.chat)
            is TdApi.UpdateChatTitle -> {
                val old = chats[update.chatId]
                if (old != null) {
                    chats[update.chatId] = old.copy(title = update.title)
                    publishChats()
                }
            }
            is TdApi.UpdateChatLastMessage -> updateLastMessage(update.chatId, update.lastMessage)
            is TdApi.UpdateChatPhoto -> {
                val photoId = update.photo?.small?.id ?: 0
                if (photoId != 0) downloadChatPhoto(update.chatId, photoId)
                else {
                    val old = chats[update.chatId]
                    if (old != null) { chats[update.chatId] = old.copy(avatarPath = null); publishChats() }
                }
            }
            is TdApi.UpdateChatPosition -> {
                val old = chats[update.chatId]
                if (old != null) {
                    val isArchive = update.position.list is TdApi.ChatListArchive
                    val isMain = update.position.list is TdApi.ChatListMain
                    chats[update.chatId] = old.copy(
                        isArchived = if (isArchive) update.position.order > 0 else if (isMain) false else old.isArchived,
                        isPinned = if (isMain) update.position.isPinned else old.isPinned
                    )
                    publishChats()
                }
            }
            is TdApi.UpdateNewMessage -> {
                updateLastMessage(update.message.chatId, update.message)
                val list = messageCache.getOrPut(update.message.chatId) { mutableListOf() }
                synchronized(list) {
                    if (list.none { it.id == update.message.id }) {
                        list.add(mapMessage(update.message))
                        onMessages(update.message.chatId, list.toList())
                    }
                }
            }
            is TdApi.UpdateFile -> {
                val file = update.file
                val messageRef = messageFiles[file.id]
                if (messageRef != null && file.local.isDownloadingCompleted && file.local.path.isNotBlank()) {
                    applyMessageFile(messageRef.first, messageRef.second, file.local.path)
                }
                val chatId = photoFiles[file.id]
                if (chatId != null && file.local.isDownloadingCompleted && file.local.path.isNotBlank()) {
                    applyChatAvatar(chatId, file.local.path)
                }
                if (file.id == profilePhotoFileId && file.local.isDownloadingCompleted && file.local.path.isNotBlank()) {
                    client?.send(TdApi.GetMe()) { result ->
                        if (result is TdApi.User) {
                            val fullName = listOf(result.firstName, result.lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Telegram" }
                            val username = result.usernames?.activeUsernames?.firstOrNull() ?: ""
                            onProfile(TelegramProfile(fullName, username ?: "", result.phoneNumber ?: "", file.local.path))
                        }
                    }
                }
            }
        }
    }

    private fun publishChats() {
        onChats(chats.values.filter { membership[it.id] == true }.sortedWith(
            compareByDescending<TelegramChat> { it.isPinned }
                .thenByDescending { it.lastMessageDate }
                .thenBy { it.title.lowercase(Locale.getDefault()) }
        ))
    }

    fun submitPhone(phone: String) {
        val normalized = phone.trim().replace(" ", "").replace("-", "").replace("(", "").replace(")", "")
        if (!normalized.startsWith("+") || normalized.length !in 9..16 || normalized.drop(1).any { !it.isDigit() }) {
            onError("Укажи номер в международном формате, например +7XXXXXXXXXX.")
            return
        }
        val activeClient = client
        if (activeClient == null) {
            onError("TDLib не запущена. Проверь API credentials и повтори запуск.")
            return
        }
        onError("")
        setState("SENDING_PHONE")
        activeClient.send(TdApi.SetAuthenticationPhoneNumber(normalized, null)) { result ->
            if (result is TdApi.Error) {
                onError("Telegram отклонил номер (${result.code}): ${result.message}")
                if (result.code == 401) setState("INIT_FAILED")
            }
        }
    }

    fun submitCode(code: String) {
        val value = code.trim().replace(" ", "")
        if (value.isBlank()) {
            onError("Введи код подтверждения.")
            return
        }
        val activeClient = client ?: run {
            onError("Соединение с Telegram потеряно. Нажми «Войти в Telegram» ещё раз.")
            return
        }
        onError("")
        setState("CHECKING_CODE")
        activeClient.send(TdApi.CheckAuthenticationCode(value)) { result ->
            if (result is TdApi.Error) {
                setState("WAIT_CODE")
                onError("Telegram не принял код (${result.code}): ${result.message}. Проверь последний код из официального Telegram.")
            }
        }
    }

    fun submitPassword(password: String) {
        if (password.isBlank()) {
            onError("Введи пароль двухэтапной проверки.")
            return
        }
        val activeClient = client ?: run {
            onError("Соединение с Telegram потеряно. Начни вход заново.")
            return
        }
        onError("")
        setState("CHECKING_PASSWORD")
        activeClient.send(TdApi.CheckAuthenticationPassword(password)) { result ->
            if (result is TdApi.Error) {
                setState("WAIT_PASSWORD")
                onError("Ошибка пароля 2FA (${result.code}): ${result.message}")
            }
        }
    }

    fun loadMessages(chatId: Long) {
        if (!ready) return
        client?.send(TdApi.GetChatHistory(chatId, 0, 0, 60, false)) { result ->
            if (result is TdApi.Messages) {
                val mapped = result.messages.map { message -> mapMessage(message) }.reversed()
                val list = messageCache.getOrPut(chatId) { mutableListOf() }
                synchronized(list) {
                    list.clear()
                    list.addAll(mapped)
                    onMessages(chatId, list.toList())
                }
            } else if (result is TdApi.Error) {
                onError("Не удалось загрузить переписку (${result.code}): ${result.message}")
            }
        }
    }

    fun loadOlderMessages(chatId: Long) {
        if (!ready) return
        val list = messageCache[chatId] ?: return
        val oldestId = synchronized(list) { list.firstOrNull()?.id ?: 0L }
        if (oldestId == 0L) return
        client?.send(TdApi.GetChatHistory(chatId, oldestId, 0, 50, false)) { result ->
            if (result is TdApi.Messages) {
                val older = result.messages.map { message -> mapMessage(message) }.reversed()
                synchronized(list) {
                    val known = list.map { it.id }.toHashSet()
                    list.addAll(0, older.filterNot { it.id in known })
                    onMessages(chatId, list.toList())
                }
            } else if (result is TdApi.Error) {
                onError("Не удалось загрузить старые сообщения (${result.code}): ${result.message}")
            }
        }
    }

    fun sendText(chatId: Long, text: String) {
        if (!ready) {
            onError("Сначала войди в Telegram.")
            return
        }
        val content = TdApi.InputMessageText(TdApi.FormattedText(text, emptyArray()), null, false)
        client?.send(TdApi.SendMessage(chatId, null, null, null, null, content)) { result ->
            if (result is TdApi.Error) onError("Не удалось отправить сообщение (${result.code}): ${result.message}")
        }
    }

    fun addMtprotoProxy(server: String, portText: String, secret: String, onResult: (String) -> Unit = {}) {
        val host = server.trim()
        val port = portText.trim().toIntOrNull()
        val key = secret.trim()
        if (host.isBlank() || port == null || port !in 1..65535 || key.isBlank()) {
            onResult("Проверь адрес, порт (1–65535) и секрет прокси.")
            return
        }
        val activeClient = client
        if (activeClient == null) {
            onResult("TDLib ещё не запущена.")
            return
        }
        activeClient.send(TdApi.AddProxy(host, port, true, TdApi.ProxyTypeMtproto(key))) { result ->
            when (result) {
                is TdApi.Proxy -> onResult("MTProto-прокси добавлен и включён.")
                is TdApi.Error -> onResult("Не удалось добавить прокси (${result.code}): ${result.message}")
                else -> onResult("Неожиданный ответ TDLib при добавлении прокси.")
            }
        }
    }

    fun disableProxy(onResult: (String) -> Unit = {}) {
        client?.send(TdApi.DisableProxy()) { result ->
            if (result is TdApi.Error) onResult("Не удалось отключить прокси: ${result.message}")
            else onResult("Прокси отключён. Используется обычное подключение.")
        } ?: onResult("TDLib ещё не запущена.")
    }

    fun isReady(): Boolean = ready
}