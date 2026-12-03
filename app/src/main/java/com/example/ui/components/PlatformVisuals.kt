package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.LinkPlatform

fun LinkPlatform.iconVector(): ImageVector = when (this) {
    LinkPlatform.TELEGRAM_CHANNEL -> Icons.AutoMirrored.Filled.Send
    LinkPlatform.TELEGRAM_INVITE -> Icons.Filled.VpnKey
    LinkPlatform.TELEGRAM_BOT -> Icons.Filled.SmartToy
    LinkPlatform.WHATSAPP_GROUP -> Icons.Filled.Groups
    LinkPlatform.WHATSAPP_DIRECT -> Icons.Filled.ChatBubble
    LinkPlatform.WHATSAPP_CHANNEL -> Icons.Filled.Campaign
    LinkPlatform.INSTAGRAM -> Icons.Filled.PhotoCamera
    LinkPlatform.TIKTOK -> Icons.Filled.MusicNote
    LinkPlatform.YOUTUBE -> Icons.Filled.PlayArrow
    LinkPlatform.X_TWITTER -> Icons.Filled.Tag
    LinkPlatform.FACEBOOK -> Icons.Filled.Public
    LinkPlatform.SNAPCHAT -> Icons.Filled.Share
    LinkPlatform.CUSTOM_HTTPS -> Icons.Filled.Link
    LinkPlatform.EMAIL_MAILTO -> Icons.Filled.AlternateEmail
}

@Composable
fun PlatformIconTile(
    platform: LinkPlatform,
    size: Dp = 44.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(platform.accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = platform.iconVector(),
            contentDescription = platform.arabicName,
            tint = platform.accentColor,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun PlatformPill(
    platform: LinkPlatform,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = platform.accentColor.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = platform.iconVector(),
                contentDescription = null,
                tint = platform.accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = platform.shortBadge,
                style = MaterialTheme.typography.labelSmall,
                color = platform.accentColor
            )
        }
    }
}
