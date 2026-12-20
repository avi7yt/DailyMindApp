package com.dailymind.app.designsystem.component

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.UserRound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Up to two initials from a full name, falling back to the email's first letter. */
fun initialsFor(fullName: String, email: String = ""): String =
    fullName.trim().split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { email.take(1).uppercase() }

/**
 * Circular profile picture. Shows the stored photo when there is one, otherwise initials,
 * otherwise a person glyph.
 */
@Composable
fun ProfileAvatar(
    initials: String,
    photoPath: String,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null
) {
    val photo by produceState<ImageBitmap?>(initialValue = null, photoPath) {
        value = if (photoPath.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(photoPath)?.asImageBitmap() }.getOrNull()
        }
    }
    val described = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    val body: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            val image = photo
            when {
                image != null -> Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
                initials.isNotBlank() -> Text(
                    text = initials,
                    style = initialsStyle(size),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                else -> Icon(
                    Lucide.UserRound,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(size * 0.45f)
                )
            }
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = modifier.size(size).then(described),
            content = body
        )
    } else {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = modifier.size(size).then(described),
            content = body
        )
    }
}

@Composable
private fun initialsStyle(size: Dp): TextStyle = when {
    size >= 80.dp -> MaterialTheme.typography.headlineMedium
    size >= 56.dp -> MaterialTheme.typography.titleLarge
    else -> MaterialTheme.typography.titleSmall
}
