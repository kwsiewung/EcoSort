package com.ecosort.app

import android.content.Context
import androidx.core.content.edit

class UserProfileRepository(context: Context, key: String = AccountSession.key(context)) {
    private val preferences = context.getSharedPreferences("profile" + key, Context.MODE_PRIVATE)

    fun read() = EcoProfile(
        preferences.getString("nickname", "").orEmpty(),
        preferences.getString("avatar", "Leaf").orEmpty(),
        preferences.getString("favourite_category", "").orEmpty()
    )

    fun save(profile: EcoProfile): EcoProfile {
        val name = profile.nickname.trim()
        require(name.length in 1..30) { "Enter a nickname of 1–30 characters." }
        require(profile.avatar == "Leaf" || profile.avatar in categories) { "Choose an avatar." }
        require(profile.favourite.isBlank() || profile.favourite in categories) { "Choose a valid category." }

        preferences.edit {
            putString("nickname", name)
                .putString("avatar", profile.avatar)
                .putString("favourite_category", profile.favourite)
        }

        return profile.copy(nickname = name)
    }
}