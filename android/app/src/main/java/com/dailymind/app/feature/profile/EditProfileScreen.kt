package com.dailymind.app.feature.profile

import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.UserRound
import com.dailymind.app.core.datastore.AppSessionPreferences
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.DailyMindTextField
import com.dailymind.app.designsystem.component.ProfileAvatar
import com.dailymind.app.designsystem.component.SettingsSectionTitle
import com.dailymind.app.designsystem.component.initialsFor
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProfileScreen(
    preferences: AppSessionPreferences,
    isSaving: Boolean,
    onSave: (fullName: String, roleTag: String, newPhoto: Uri?, removePhoto: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable(preferences.isLoaded) { mutableStateOf(preferences.fullName) }
    var roleTag by rememberSaveable(preferences.isLoaded) { mutableStateOf(preferences.role.tag) }
    var pickedPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }
    var removePhoto by rememberSaveable { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedPhoto = uri
            removePhoto = false
        }
    }
    val hasPhoto = pickedPhoto != null || (preferences.photoPath.isNotBlank() && !removePhoto)
    val nameError = if (name.isNotEmpty() && name.trim().length < 2) "Use at least 2 characters" else null
    val changed = name.trim() != preferences.fullName ||
        roleTag != preferences.role.tag || pickedPhoto != null || removePhoto
    val canSave = changed && name.trim().length >= 2 && !isSaving

    ScreenColumn(modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
        ) {
            Box {
                val pickPhoto = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (pickedPhoto != null) {
                    PickedPhoto(pickedPhoto!!, onClick = pickPhoto)
                } else {
                    ProfileAvatar(
                        initials = initialsFor(name, preferences.email),
                        photoPath = if (removePhoto) "" else preferences.photoPath,
                        size = 96.dp,
                        contentDescription = "Change photo",
                        onClick = pickPhoto
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                    modifier = Modifier.align(Alignment.BottomEnd).size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Lucide.Camera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)) {
                TextButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("Change photo") }
                if (hasPhoto) {
                    TextButton(onClick = {
                        pickedPhoto = null
                        removePhoto = true
                    }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        DailyMindTextField(
            value = name,
            onValueChange = { name = it.take(60) },
            label = "Name",
            leadingIcon = Lucide.UserRound,
            errorMessage = nameError
        )

        Column {
            SettingsSectionTitle("Work role")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
            ) {
                UserRole.entries.forEach { role ->
                    DailyMindFilterChip(
                        selected = roleTag == role.tag,
                        onClick = { roleTag = role.tag },
                        label = { Text(role.displayName) }
                    )
                }
            }
            Text(
                "Changes your Today layout. Your tasks stay the same.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        DailyMindPrimaryButton(
            text = "Save",
            onClick = { onSave(name.trim(), roleTag, pickedPhoto, removePhoto) },
            enabled = canSave,
            isLoading = isSaving,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Preview of a just-picked (not yet saved) photo. */
@Composable
private fun PickedPhoto(uri: Uri, onClick: () -> Unit) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                        val longest = maxOf(info.size.width, info.size.height)
                        if (longest > 400) {
                            val s = 400f / longest
                            d.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }.asImageBitmap()
            }.getOrNull()
        }
    }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(96.dp)
    ) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = "Change photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        }
    }
}
