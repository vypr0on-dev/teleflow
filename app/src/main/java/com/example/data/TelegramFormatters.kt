package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AvatarPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object TelegramFormatters {
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dayOfWeekFormat = SimpleDateFormat("EEE", Locale.getDefault())
    private val monthDayFormat = SimpleDateFormat("MMM d", Locale.getDefault())
    private val fullDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    private val dateHeaderFormat = SimpleDateFormat("MMMM d", Locale.getDefault())

    fun formatChatListTime(epochSec: Int): String {
        if (epochSec <= 0) return ""
        val msgCal = Calendar.getInstance().apply { timeInMillis = epochSec * 1000L }
        val nowCal = Calendar.getInstance()
        return when {
            isSameDay(msgCal, nowCal) -> timeFormat.format(msgCal.time)
            isYesterday(msgCal, nowCal) -> "Yesterday"
            isWithinDays(msgCal, nowCal, 7) -> dayOfWeekFormat.format(msgCal.time)
            msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) -> monthDayFormat.format(msgCal.time)
            else -> fullDateFormat.format(msgCal.time)
        }
    }

    fun formatMessageTime(epochSec: Int): String {
        if (epochSec <= 0) return ""
        return timeFormat.format(Date(epochSec * 1000L))
    }

    fun formatDateHeader(epochSec: Int): String {
        if (epochSec <= 0) return ""
        val msgCal = Calendar.getInstance().apply { timeInMillis = epochSec * 1000L }
        val nowCal = Calendar.getInstance()
        return when {
            isSameDay(msgCal, nowCal) -> "Today"
            isYesterday(msgCal, nowCal) -> "Yesterday"
            msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) -> dateHeaderFormat.format(msgCal.time)
            else -> fullDateFormat.format(msgCal.time)
        }
    }

    fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return "0:00"
        val mins = seconds / 60
        val secs = seconds % 60
        return String.format(Locale.getDefault(), "%d:%02d", mins, secs)
    }

    fun formatLastSeen(wasOnlineEpochSec: Int): String {
        if (wasOnlineEpochSec <= 0) return "last seen recently"
        val nowSec = (System.currentTimeMillis() / 1000L).toInt()
        val diff = nowSec - wasOnlineEpochSec
        return when {
            diff < 60 -> "last seen just now"
            diff < 3600 -> "last seen ${diff / 60}m ago"
            diff < 86400 -> {
                val msgCal = Calendar.getInstance().apply { timeInMillis = wasOnlineEpochSec * 1000L }
                val nowCal = Calendar.getInstance()
                if (isSameDay(msgCal, nowCal)) {
                    "last seen today at ${timeFormat.format(msgCal.time)}"
                } else {
                    "last seen yesterday at ${timeFormat.format(msgCal.time)}"
                }
            }
            else -> "last seen ${monthDayFormat.format(Date(wasOnlineEpochSec * 1000L))}"
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb)
        return String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
    }

    fun dayKey(epochSec: Int): Int {
        if (epochSec <= 0) return 0
        val cal = Calendar.getInstance().apply { timeInMillis = epochSec * 1000L }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
            else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.getDefault())
        }
    }

    fun avatarColor(seedId: Long): Color {
        val index = abs(seedId.hashCode()) % AvatarPalette.size
        return AvatarPalette[index]
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun isYesterday(msg: Calendar, now: Calendar): Boolean {
        val y = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return isSameDay(msg, y)
    }

    private fun isWithinDays(msg: Calendar, now: Calendar, days: Int): Boolean {
        val cutoff = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -days) }
        return msg.after(cutoff)
    }
}
