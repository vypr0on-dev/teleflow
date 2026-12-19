package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ChatTypeKind
import com.example.data.TelegramFormatters
import com.example.ui.theme.LocalTeleFlowColors
import java.io.File

@Composable
fun TelegramAvatar(
    title: String,
    seedId: Long,
    avatarPath: String?,
    size: Dp = 52.dp,
    isOnline: Boolean = false,
    chatTypeKind: ChatTypeKind = ChatTypeKind.PRIVATE,
    showTypeBadge: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalTeleFlowColors.current
    val baseColor = TelegramFormatters.avatarColor(seedId)
    val validFile = avatarPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }

    Box(modifier = modifier.size(size)) {
        if (validFile != null) {
            AsyncImage(
                model = validFile,
                contentDescription = "$title avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(baseColor),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                baseColor.copy(alpha = 0.92f),
                                baseColor.copy(alpha = 0.72f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val fontSize = (size.value * 0.36f).sp
                Text(
                    text = TelegramFormatters.initials(title),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        if (isOnline && chatTypeKind == ChatTypeKind.PRIVATE) {
            val dotSize = (size * 0.27f).coerceIn(10.dp, 16.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(extColors.onlineDot)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        } else if (showTypeBadge && (chatTypeKind == ChatTypeKind.CHANNEL || chatTypeKind == ChatTypeKind.BASIC_GROUP || chatTypeKind == ChatTypeKind.SUPERGROUP)) {
            val badgeSize = (size * 0.34f).coerceIn(16.dp, 20.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (chatTypeKind == ChatTypeKind.CHANNEL) Icons.Filled.Campaign else Icons.Filled.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(badgeSize * 0.62f),
                )
            }
        }
    }
}
