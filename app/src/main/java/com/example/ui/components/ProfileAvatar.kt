package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.SentimentSatisfiedAlt
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.ProfileAvatarIcon

fun ProfileAvatarIcon.toImageVector(): ImageVector = when (this) {
    ProfileAvatarIcon.BLOOM -> Icons.Outlined.Spa
    ProfileAvatarIcon.MOON -> Icons.Outlined.NightsStay
    ProfileAvatarIcon.HEART -> Icons.Outlined.FavoriteBorder
    ProfileAvatarIcon.SUN -> Icons.Outlined.WbSunny
    ProfileAvatarIcon.LEAF -> Icons.Outlined.Eco
    ProfileAvatarIcon.SPARKLE -> Icons.Outlined.AutoAwesome
    ProfileAvatarIcon.DROP -> Icons.Outlined.WaterDrop
    ProfileAvatarIcon.SMILE -> Icons.Outlined.SentimentSatisfiedAlt
}

@Composable
fun ProfileAvatar(
    profileIcon: ProfileAvatarIcon,
    profilePhotoUri: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    contentDescription: String? = stringResource(R.string.cd_profile_avatar),
    onClick: (() -> Unit)? = null,
) {
    var imageLoadFailed by remember(profilePhotoUri) { mutableStateOf(false) }
    val showPhoto = !profilePhotoUri.isNullOrBlank() && !imageLoadFailed
    val shape = CircleShape
    val border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))

    val avatarContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            if (showPhoto) {
                AsyncImage(
                    model = profilePhotoUri,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onError = { imageLoadFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = profileIcon.toImageVector(),
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(size * 0.52f),
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .size(size),
            shape = shape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = border,
        ) {
            avatarContent()
        }
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = shape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = border,
        ) {
            avatarContent()
        }
    }
}
