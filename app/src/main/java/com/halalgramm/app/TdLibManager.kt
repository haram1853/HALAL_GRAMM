package com.halalgramm.app

import android.content.Context
import android.os.Build
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap

data class TelegramChat(val id: Long, val title: String, val unreadCount: Int)

class TdLibManager(
    context: Context,
    private val onState: (String) -> Unit,
    private val onChats: (List<TelegramChat>) -> Unit,
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val chats = ConcurrentHashMap<Long, TelegramChat>()
    @Volatile private var client: Client? = null
    @Volatile private var ready = false

    init {
        if (BuildConfig.TELEGRAM_API_ID <= 0 || BuildConfig.TELEGRAM_API_HASH.isBlank()) {
            onState("Не настроены API credentials. Проверь GitHub Secrets.")
        } else {
            try {
                System.loadLibrary("tdjni")
                client = Client.create({ update -> handleUpdate(update) }, { error ->
                    onError(error.message ?: "Ошибка TDLib")
                }, { error ->
                    onError(error.message ?: "Ошибка TDLib")
                })
                onState("Подключение к Telegram…")
            } catch (error: Throwable) {
                onError("Не удалось запустить TDLib: ${error.message ?: error.javaClass.simpleName}")
            }
        }
    }

    private fun handleUpdate(update: TdApi.Object) {
        if (update is TdApi.UpdateAuthorizationState) {
            when (val state = update.authorizationState) {
                is TdApi.AuthorizationStateWaitTdlibParameters -> {
                    val parameters = TdApi.SetTdlibParameters()
                    parameters.databaseDirectory = appContext.filesDir.resolve("tdlib/database").absolutePath
                    parameters.filesDirectory = appContext.filesDir.resolve("tdlib/files").absolutePath
                    parameters.databaseEncryptionKey = ByteArray(0)
                    parameters.useFileDatabase = true
                    parameters.useChatInfoDatabase = true
                    parameters.useMessageDatabase = true
                    parameters.useSecretChats = false
                    parameters.apiId = BuildConfig.TELEGRAM_API_ID
                    parameters.apiHash = BuildConfig.TELEGRAM_API_HASH
                    parameters.systemLanguageCode = java.util.Locale.getDefault().toLanguageTag()
                    parameters.deviceModel = Build.MODEL ?: "Android"
                    parameters.systemVersion = Build.VERSION.RELEASE ?: "Android"
                    parameters.applicationVersion = BuildConfig.VERSION_NAME
                    client?.send(parameters) { result ->
                        if (result is TdApi.Error) onError(result.message)
                    }
                    onState("Инициализация Telegram…")
                }
                is TdApi.AuthorizationStateWaitPhoneNumber -> onState("WAIT_PHONE")
                is TdApi.AuthorizationStateWaitCode -> onState("WAIT_CODE")
                is TdApi.AuthorizationStateWaitPassword -> onState("WAIT_PASSWORD")
                is TdApi.AuthorizationStateReady -> {
                    ready = true
                    onState("READY")
                    client?.send(TdApi.LoadChats(null, 100)) { result ->
                        if (result is TdApi.Error && result.code != 404) onError(result.message)
                    }
                }
                is TdApi.AuthorizationStateClosing -> onState("Закрытие соединения…")
                is TdApi.AuthorizationStateClosed -> {
                    ready = false
                    onState("Сессия закрыта")
                }
                else -> onState("Ожидание авторизации Telegram…")
            }
        } else if (update is TdApi.UpdateNewChat) {
            putChat(update.chat)
        } else if (update is TdApi.UpdateChatTitle) {
            val old = chats[update.chatId]
            if (old != null) {
                chats[update.chatId] = old.copy(title = update.title)
                publishChats()
            }
        } else if (update is TdApi.UpdateChatUnreadMentionCount) {
            // Chat list refreshes are driven by TDLib chat updates.
        }
    }

    private fun putChat(chat: TdApi.Chat) {
        chats[chat.id] = TelegramChat(chat.id, chat.title, chat.unreadCount)
        publishChats()
    }

    private fun publishChats() {
        onChats(chats.values.sortedBy { it.title.lowercase() })
    }

    fun submitPhone(phone: String) {
        client?.send(TdApi.SetAuthenticationPhoneNumber(phone.trim(), null)) { result ->
            if (result is TdApi.Error) onError(result.message)
        } ?: onError("TDLib ещё не запущена")
    }

    fun submitCode(code: String) {
        client?.send(TdApi.CheckAuthenticationCode(code.trim())) { result ->
            if (result is TdApi.Error) onError(result.message)
        } ?: onError("TDLib ещё не запущена")
    }

    fun submitPassword(password: String) {
        client?.send(TdApi.CheckAuthenticationPassword(password)) { result ->
            if (result is TdApi.Error) onError(result.message)
        } ?: onError("TDLib ещё не запущена")
    }

    fun sendText(chatId: Long, text: String) {
        if (!ready) {
            onError("Сначала войди в Telegram")
            return
        }
        val content = TdApi.InputMessageText(TdApi.FormattedText(text, emptyArray()), null, false)
        client?.send(TdApi.SendMessage(chatId, null, null, null, null, content)) { result ->
            if (result is TdApi.Error) onError(result.message)
        }
    }

    fun isReady(): Boolean = ready
}
