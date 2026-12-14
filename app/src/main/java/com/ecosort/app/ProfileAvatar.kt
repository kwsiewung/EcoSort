package com.ecosort.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource

// Keep the stored keys compatible with existing profiles and Firestore rules.
private enum class Avatar(val key: String, val label: String, val image: Int) {
    Earth("Leaf", "Little Earth", R.drawable.avatar_earth),
    Sprout("Paper", "Sprout", R.drawable.avatar_sprout),
    Frog("Plastic", "Frog", R.drawable.avatar_frog),
    Otter("Metal", "Otter", R.drawable.avatar_otter),
    Turtle("Glass", "Turtle", R.drawable.avatar_turtle),
    Robot("E-waste", "Robot", R.drawable.avatar_robot),
    Rabbit("Textiles", "Rabbit", R.drawable.avatar_rabbit)
}

@Composable
internal fun ProfileAvatar(key: String, modifier: Modifier = Modifier) {
    val avatar = Avatar.entries.firstOrNull { it.key == key } ?: Avatar.Earth
    Image(painterResource(avatar.image), contentDescription = null, modifier = modifier.clip(CircleShape))
}

internal fun avatarLabel(key: String): String =
    Avatar.entries.firstOrNull { it.key == key }?.label ?: Avatar.Earth.label

@Composable
internal fun AvatarChoice(key: String, onSelect: (String) -> Unit) {
    RecordChoice("Avatar", key, Avatar.entries.map { it.key }, choose = onSelect)
}
