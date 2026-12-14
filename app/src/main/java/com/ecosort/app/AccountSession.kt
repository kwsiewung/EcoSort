package com.ecosort.app

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

// Keep the original default Firebase installation intact for legacy anonymous backups.
internal object AccountSession {
    private const val MEMBERS = "EcoSortMembers"
    private const val GUEST = "guest"
    private fun session(context: Context) = context.getSharedPreferences("account_session", Context.MODE_PRIVATE)

    @Synchronized
    fun members(context: Context): FirebaseApp? {
        val app = context.applicationContext
        val configured = FirebaseApp.getApps(app)
        configured.firstOrNull { it.name == MEMBERS }?.let { return it }
        val base = configured.firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME } ?: return null
        return FirebaseApp.initializeApp(app, base.options, MEMBERS)
    }

    fun auth(context: Context): FirebaseAuth? = members(context)?.let { FirebaseAuth.getInstance(it) }
    fun cloud(context: Context) = FirebaseFirestore.getInstance(requireNotNull(members(context)))
    fun user(context: Context): FirebaseUser? = auth(context)?.currentUser
    fun owner(user: FirebaseUser): String = "_" + android.util.Base64.encodeToString(
        user.uid.toByteArray(Charsets.UTF_8),
        android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
    )

    // A missing session is different from an explicitly selected guest.
    fun active(context: Context): String? {
        val selected = session(context).getString("active", null) ?: return null
        if (selected == GUEST) return ""
        val member = user(context) ?: return null
        return selected.takeIf { member.isEmailVerified && owner(member) == it }
    }

    fun key(context: Context): String = (context as? EcoActivity)?.accountKey ?: active(context).orEmpty()

    fun photos(context: Context, key: String): File {
        val root = File(context.filesDir, "photos")
        return if (key.isEmpty()) root else File(root, key)
    }

    fun enter(activity: Activity, member: FirebaseUser?) {
        val key = member?.let { owner(it) } ?: ""
        if (member != null) {
            check(member.isEmailVerified && user(activity)?.uid == member.uid)
        } else auth(activity)?.signOut()
        val previous = session(activity).getString("active", null)
        val selected = key.ifEmpty { GUEST }
        session(activity).edit().putString("active", selected).apply()
        if (previous != selected) {
            stopReminders(activity)
            val settings = ReminderSettingsRepository(activity.applicationContext).read()
            if (settings.enabled) ReminderScheduler.schedule(activity.applicationContext, settings)
        }
        restart(activity, WelcomeActivity::class.java)
    }

    private fun stopReminders(context: Context) {
        ReminderScheduler.cancel(context)
        context.getSystemService(NotificationManager::class.java).cancel(1001)
    }

    fun leave(activity: Activity) {
        session(activity).edit().remove("active").apply()
        stopReminders(activity)
        auth(activity)?.signOut()
        restart(activity, AccountActivity::class.java)
    }

    fun restart(activity: Activity, target: Class<*>) {
        activity.startActivity(Intent(activity, target).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        activity.finish()
    }

    suspend fun publish(context: Context, user: FirebaseUser, profile: EcoProfile): Boolean {
        val store = context.getSharedPreferences("profile" + owner(user), Context.MODE_PRIVATE)
        store.edit().putBoolean("pending", true).apply()
        val result = withTimeoutOrNull(10000L) {
            cloud(context).collection("users").document(user.uid).set(mapOf(
                "displayName" to profile.nickname, "avatar" to profile.avatar,
                "favouriteCategory" to profile.favourite
            )).await()
            true
        } ?: false
        if (result) store.edit().putBoolean("pending", false).apply()
        return result
    }

    suspend fun loadProfile(context: Context, member: FirebaseUser) {
        val key = owner(member)
        val prefs = context.getSharedPreferences("profile" + key, Context.MODE_PRIVATE)
        val repository = UserProfileRepository(context, key)
        val cached = repository.read()
        if (prefs.getBoolean("pending", false) && cached.nickname.isNotBlank()) {
            check(publish(context, member, cached))
            return
        }
        val doc = cloud(context).collection("users").document(member.uid).get(Source.SERVER).await()
        if (doc.exists()) {
            repository.save(EcoProfile(doc.getString("displayName").orEmpty(),
                doc.getString("avatar") ?: "Leaf", doc.getString("favouriteCategory").orEmpty()))
        } else if (cached.nickname.isNotBlank()) check(publish(context, member, cached))
    }

    suspend fun remove(context: Context, member: FirebaseUser) {
        val key = owner(member)
        check(active(context) == key && key.isNotBlank())
        val db = cloud(context)
        db.batch().apply {
            delete(db.collection("users").document(member.uid))
            delete(db.collection("backups").document(member.uid))
        }.commit().await()
        kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + kotlinx.coroutines.Dispatchers.IO) {
            member.delete().await()
            session(context).edit().remove("active").apply()
            stopReminders(context)
            EcoDatabase.removeAccount(context, key)
            listOf("profile", "reminders", "imports").forEach {
                context.getSharedPreferences(it + key, Context.MODE_PRIVATE).edit().clear().commit()
            }
            photos(context, key).listFiles()?.filter { it.isFile }?.forEach { it.delete() }
        }
    }
}
