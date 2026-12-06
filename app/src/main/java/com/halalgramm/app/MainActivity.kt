package com.halalgramm.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF17212B)
private val Muted = Color(0xFF8493A2)
private val Accent = Color(0xFF2AABEE)
private val Canvas = Color(0xFFF4F7FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HalalGrammApp() }
    }
}

private data class ChatPreview(
    val title: String,
    val message: String,
    val time: String,
    val initials: String,
    val color: Color,
    val unread: Int = 0
)

private val sampleChats = listOf(
    ChatPreview("Избранное", "Заметки и сохранённые сообщения", "10:42", "★", Color(0xFF6B9DE8)),
    ChatPreview("Команда HALAL_GRAMM", "Добро пожаловать в проект!", "09:18", "H", Color(0xFF26A69A), 2),
    ChatPreview("Новости", "Обновления будут здесь", "Вчера", "N", Color(0xFF9575CD)),
    ChatPreview("Поддержка", "Чем можем помочь?", "Пн", "?", Color(0xFFEF9A62))
)

@Composable
private fun HalalGrammApp() {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Accent,
            background = Canvas,
            surface = Color.White,
            onBackground = Ink,
            onSurface = Ink
        )
    ) {
        Scaffold(
            containerColor = Canvas,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {},
                    containerColor = Accent,
                    contentColor = Color.White
                ) { Icon(Icons.Default.Edit, contentDescription = "Новое сообщение") }
            },
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(
                        selected = true,
                        onClick = {},
                        icon = { Text("▤", fontSize = 21.sp) },
                        label = { Text("Чаты") }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = {},
                        icon = { Text("◉", fontSize = 21.sp) },
                        label = { Text("Контакты") }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = {},
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Настройки") }
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 17.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("HALAL GRAMM", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text("Твои разговоры. Твой стиль.", fontSize = 12.sp, color = Muted)
                    }
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Search, contentDescription = "Поиск", tint = Ink)
                    }
                }
                Text(
                    "Все чаты",
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 10.dp),
                    color = Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(sampleChats) { chat -> ChatRow(chat) }
                }
            }
        }
    }
}

@Composable
private fun ChatRow(chat: ChatPreview) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color.White)
            .clickable { }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(54.dp).clip(CircleShape).background(chat.color),
            contentAlignment = Alignment.Center
        ) {
            Text(chat.initials, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(chat.title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(chat.message, color = Muted, fontSize = 13.sp, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Center) {
            Text(chat.time, color = Muted, fontSize = 11.sp)
            if (chat.unread > 0) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Accent)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(chat.unread.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    HorizontalDivider(color = Color(0xFFEFF2F5), thickness = 0.7.dp, modifier = Modifier.padding(start = 85.dp))
}
