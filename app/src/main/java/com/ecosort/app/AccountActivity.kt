package com.ecosort.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import kotlinx.coroutines.delay
import android.util.Patterns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal fun accountError(error: Exception) = when (error) {
    is FirebaseNetworkException -> "No connection. Check your network and try again."
    is FirebaseTooManyRequestsException -> "Too many requests. Please wait and try again."
    is FirebaseAuthWeakPasswordException -> "Choose a stronger password with at least 8 characters."
    is FirebaseAuthUserCollisionException -> "Try logging in or resetting your password."
    is FirebaseAuthRecentLoginRequiredException -> "Log in again to continue."
    is FirebaseAuthException -> when (error.errorCode) {
        "ERROR_OPERATION_NOT_ALLOWED" -> "Email sign-in is unavailable. Contact the project team."
        "ERROR_USER_DISABLED" -> "This account is disabled."
        else -> "Check your email and password, then try again."
    }
    is com.google.firebase.firestore.FirebaseFirestoreException ->
        "Cloud access failed. Check your connection and the project's Firestore rules."
    else -> "Could not complete the request. Please try again."
}

@Composable
internal fun SecretField(label: String, value: String, enabled: Boolean, update: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(value, update, Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text(label) }, singleLine = true, shape = Eco.control,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { show = !show }, enabled = enabled) {
                Icon(
                    painter = painterResource(if (show) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                    contentDescription = if (show) "Hide password" else "Show password"
                )
            }
        })
}

@Composable
internal fun Strength(password: String) {
    if (password.isEmpty()) return
    val variety = listOf(password.any { it.isLowerCase() }, password.any { it.isUpperCase() },
        password.any { it.isDigit() }, password.any { !it.isLetterOrDigit() }).count { it }
    val level = when {
        password.length < 8 -> 0
        password.length >= 12 && variety >= 3 -> 2
        else -> 1
    }
    Text(listOf("Too short Â· Use at least 8 characters", "Try a longer mix of letters and numbers",
        "Good length and variety")[level], style = Eco.fonts.bodyMedium,
        color = if (level == 0) Eco.error else Eco.forest)
}

private enum class Entry(val title: String, val subtitle: String) {
    Start("EcoSort", "Sort everyday items, find recycling centres and track what you recycle."),
    Login("Welcome back", "Log in to your recycling journal."),
    Register("Create your account", "Choose a name and a recycling avatar."),
    Reset("Reset password", "Enter your account email to request a password reset link."),
    Verify("Check your inbox", "Open the verification link, then return here to continue.")
}

class AccountActivity : ComponentActivity() {
    private val intro = HugIntro()
    private var resumeCount by mutableIntStateOf(0)
    private val cooldowns by lazy { getSharedPreferences("verification_mail", MODE_PRIVATE) }

    override fun onResume() {
        super.onResume()
        resumeCount++
    }

    private fun openGmail(): Boolean {
        fun launch(intent: Intent): Boolean = try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
        return launch(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage("com.google.android.gm").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) ||
            launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://mail.google.com/")))
    }

    private fun secondsLeft(key: String): Int {
        val remaining = cooldowns.getLong(key, 0L) - System.currentTimeMillis()
        return if (remaining in 1L..60000L) ((remaining + 999L) / 1000L).toInt() else 0
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val showIntro = IntroLaunch.claim(savedInstanceState == null && !intent.getBooleanExtra("guestLogin", false))
        if (showIntro) IntroLaunch.nativeExit(this)
        val auth = AccountSession.auth(this)
        val active = AccountSession.active(this)
        val fromGuest = intent.getBooleanExtra("guestLogin", false) && active == ""
        if (!fromGuest && active != null && (active.isNotEmpty() || auth?.currentUser == null)) {
            IntroLaunch.pendingHome = showIntro
            AccountSession.restart(this, WelcomeActivity::class.java)
            return
        }
        val initial = when {
            auth?.currentUser != null -> Entry.Verify
            fromGuest -> Entry.Login
            else -> Entry.Start
        }
        setContent {
            MaterialTheme(colorScheme = Eco.palette, typography = Eco.fonts) {
                Surface(Modifier.fillMaxSize(), color = Eco.paper) {
                    EntryForm(auth, initial)
                }
            }
        }
        if (showIntro) intro.attach(this)
    }

    @Composable
    private fun EntryForm(auth: FirebaseAuth?, initial: Entry) {
        val scope = rememberCoroutineScope()
        var page by rememberSaveable { mutableStateOf(initial) }
        var name by rememberSaveable { mutableStateOf("") }
        var avatar by rememberSaveable { mutableStateOf("Leaf") }
        var email by rememberSaveable { mutableStateOf(auth?.currentUser?.email.orEmpty()) }
        var password by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        var notice by rememberSaveable { mutableStateOf("") }
        val verificationKey = if (page == Entry.Verify) auth?.currentUser?.uid else null
        var remaining by remember(verificationKey) {
            mutableIntStateOf(verificationKey?.let { secondsLeft(it) } ?: 0)
        }
        val resumed = resumeCount
        var lastChecked by remember { mutableIntStateOf(0) }

        suspend fun sendVerification(user: FirebaseUser) {
            if (secondsLeft(user.uid) > 0) return
            user.sendEmailVerification().await()
            cooldowns.edit().putLong(user.uid, System.currentTimeMillis() + 60000L).apply()
            notice = "Verification email requested. Open the latest link in your inbox."
        }

        LaunchedEffect(verificationKey, resumed, busy) {
            if (verificationKey != null) {
                do {
                    remaining = secondsLeft(verificationKey)
                    if (remaining > 0) delay(1000L)
                } while (remaining > 0)
            }
        }

        fun move(next: Entry) {
            lastChecked = resumeCount
            password = ""
            confirm = ""
            error = ""
            notice = ""
            page = next
        }
        fun back() {
            if (busy) return
            when (page) {
                Entry.Start -> finish()
                Entry.Reset -> move(Entry.Login)
                Entry.Verify -> { auth?.signOut(); move(Entry.Login) }
                else -> move(Entry.Start)
            }
        }
        BackHandler { back() }

        suspend fun finishLogin(user: FirebaseUser) {
            if (!user.isEmailVerified) {
                move(Entry.Verify)
                return
            }
            val repo = UserProfileRepository(this@AccountActivity, AccountSession.owner(user))
            if (repo.read().nickname.isBlank() && !user.displayName.isNullOrBlank()) {
                repo.save(EcoProfile(user.displayName.orEmpty().take(30), "Leaf", ""))
            }
            val synced = try {
                withTimeoutOrNull(12000L) {
                    AccountSession.loadProfile(this@AccountActivity, user)
                    true
                } ?: false
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { false }
            if (!synced) android.widget.Toast.makeText(this@AccountActivity,
                "Profile sync unavailable. Using local details.", android.widget.Toast.LENGTH_LONG).show()
            AccountSession.enter(this@AccountActivity, user)
        }

        fun submit(resend: Boolean = false, automatic: Boolean = false) {
            if (busy) return
            if (resend && verificationKey != null && secondsLeft(verificationKey) > 0) return
            error = ""
            notice = ""
            val service = auth ?: run { error = "Sign-in is unavailable in this build. Continue as guest."; return }
            val address = email.trim()
            val nickname = name.trim()
            error = when {
                page != Entry.Verify && !Patterns.EMAIL_ADDRESS.matcher(address).matches() -> "Enter a valid email address."
                page == Entry.Register && nickname.length !in 1..30 -> "Enter a display name of 1â€“30 characters."
                page == Entry.Register && (password.length < 8 || password.isBlank()) -> "Use at least 8 characters."
                page == Entry.Register && password != confirm -> "Passwords do not match."
                page == Entry.Login && password.isEmpty() -> "Enter your password."
                else -> ""
            }
            if (error.isNotEmpty()) return
            busy = true
            scope.launch {
                try {
                    when (page) {
                        Entry.Login -> {
                            val user = requireNotNull(service.signInWithEmailAndPassword(address, password).await().user)
                            password = ""
                            finishLogin(user)
                        }
                        Entry.Register -> {
                            val user = requireNotNull(service.createUserWithEmailAndPassword(address, password).await().user)
                            val key = AccountSession.owner(user)
                            UserProfileRepository(this@AccountActivity, key).save(EcoProfile(nickname, avatar, ""))
                            getSharedPreferences("profile" + key, MODE_PRIVATE).edit().putBoolean("pending", true).apply()
                            move(Entry.Verify)
                            sendVerification(user)
                        }
                        Entry.Reset -> {
                            try { service.sendPasswordResetEmail(address).await() }
                            catch (e: FirebaseAuthInvalidUserException) { /* Same response for unknown email. */ }
                            notice = "If an account exists, check your inbox for a reset link."
                        }
                        Entry.Verify -> {
                            val user = service.currentUser
                            if (user == null) {
                                move(Entry.Login)
                                error = "Log in again to continue."
                            } else if (resend) {
                                sendVerification(user)
                            } else {
                                user.reload().await()
                                val refreshed = requireNotNull(service.currentUser)
                                if (!refreshed.isEmailVerified) {
                                    if (automatic) notice = "Still waiting for verification. Open the latest email link."
                                    else error = "Email not verified yet. Open the latest link first."
                                } else {
                                    refreshed.getIdToken(true).await()
                                    finishLogin(refreshed)
                                }
                            }
                        }
                        Entry.Start -> Unit
                    }
                } catch (cancel: CancellationException) { throw cancel }
                catch (e: Exception) { error = accountError(e) }
                finally { busy = false }
            }
        }

        // One refresh per return, even if a send was still in flight when we resumed.
        LaunchedEffect(resumed, page, busy) {
            if (page == Entry.Verify && resumed > lastChecked && !busy && !isFinishing) {
                lastChecked = resumed
                submit(automatic = true)
            }
        }

        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            if (page != Entry.Start) Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { back() }, enabled = !busy) {
                    Icon(painterResource(R.drawable.ic_back), "Back", tint = Eco.forest)
                }
                Text("EcoSort", style = Eco.fonts.titleLarge, color = Eco.pine)
            }
            SimplePage(horizontalPadding = 24.dp) {
                if (page == Entry.Start) {
                    Spacer(Modifier.height(22.dp))
                    Surface(shape = Eco.hero, color = Eco.mint, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Image(painterResource(R.drawable.welcome_earth_hug), null,
                                intro.anchor(Modifier.size(176.dp).clip(CircleShape)))
                            Text("EcoSort", style = Eco.fonts.displaySmall, color = Eco.pine)
                            Text(page.subtitle, textAlign = TextAlign.Center, color = Eco.pine)
                        }
                    }
                    Button({ move(Entry.Register) }, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        enabled = auth != null, shape = Eco.control) { Text("Get started") }
                    OutlinedButton({ move(Entry.Login) }, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        enabled = auth != null, shape = Eco.control) { Text("Log in") }
                    if (auth == null) Caption("Cloud accounts are unavailable in this build.")
                    TextButton({ AccountSession.enter(this@AccountActivity, null) }, Modifier.fillMaxWidth()) {
                        Text("Continue as guest")
                    }
                    Caption("Guest records stay on this device and are visible to anyone using guest mode.")
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ProfileAvatar(if (page == Entry.Register) avatar else "Leaf", Modifier.size(68.dp))
                        Column(Modifier.weight(1f)) {
                            Text(page.title, style = Eco.fonts.headlineMedium, color = Eco.pine)
                            Caption(page.subtitle)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (page == Entry.Register) {
                            EcoField(name, { name = it }, { Text("Display name") }, Modifier.fillMaxWidth(),
                                singleLine = true, enabled = !busy)
                            if (!busy) AvatarChoice(avatar) { avatar = it }
                        }
                        if (page != Entry.Verify) {
                            EcoField(email, { email = it; notice = ""; error = "" }, { Text("Email address") }, Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true, enabled = !busy)
                        } else Text(auth?.currentUser?.email.orEmpty(), style = Eco.fonts.titleMedium)
                        if (page == Entry.Login || page == Entry.Register) {
                            SecretField("Password", password, !busy) { password = it }
                            if (page == Entry.Register) {
                                Strength(password)
                                SecretField("Confirm password", confirm, !busy) { confirm = it }
                            } else TextButton({ move(Entry.Reset) }, Modifier.align(Alignment.End), enabled = !busy) {
                                Text("Forgot password?")
                            }
                        }
                        if (page == Entry.Verify || page == Entry.Reset) {
                            Surface(color = Eco.tint("Plastic").second, shape = Eco.control) {
                                Column(Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Check Spam or Junk", style = Eco.fonts.titleMedium, color = Eco.pine)
                                    Text("Can't find the EcoSort email? Check your Spam or Junk folder. " +
                                        "If you recognise the sender, mark it as Not spam.",
                                        style = Eco.fonts.bodyMedium, color = Eco.ink)
                                }
                            }
                        }
                        if (notice.isNotEmpty()) Text(notice, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = Eco.forest)
                        if (error.isNotEmpty()) FieldError(error)
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Button({ submit() }, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            enabled = !busy, shape = Eco.control) {
                            Text(when (page) {
                                Entry.Register -> "Create account"
                                Entry.Reset -> "Send reset link"
                                Entry.Verify -> "I've verified my email"
                                else -> "Log in"
                            })
                        }
                        if (page == Entry.Verify || (page == Entry.Reset && notice.isNotEmpty())) {
                            OutlinedButton(onClick = {
                                if (!openGmail()) error = "Open your email app manually to check your inbox."
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                enabled = !busy, shape = Eco.control) { Text("Open Gmail") }
                        }
                        if (page == Entry.Verify) {
                            TextButton(onClick = { submit(resend = true) },
                                modifier = Modifier.fillMaxWidth(), enabled = !busy && remaining == 0) {
                                Text(if (remaining > 0) "Resend in $remaining s" else "Resend verification email")
                            }
                        }
                        TextButton({ if (page == Entry.Login) move(Entry.Register) else { auth?.signOut(); move(Entry.Login) } },
                            Modifier.fillMaxWidth(), enabled = !busy) {
                            Text(if (page == Entry.Login) "New to EcoSort? Sign up" else "Back to login")
                        }
                    }
                }
            }
        }
    }
}
