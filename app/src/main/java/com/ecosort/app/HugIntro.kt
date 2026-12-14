package com.ecosort.app

import android.animation.ValueAnimator
import android.graphics.BitmapFactory
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

// The launcher may immediately route to Home. Transfer only the presentation flag.
internal object IntroLaunch {
    private val claimed = AtomicBoolean()
    var pendingHome = false
    fun claim(fresh: Boolean): Boolean =
        claimed.compareAndSet(false, true) && fresh && ValueAnimator.areAnimatorsEnabled()

    fun takeHome(): Boolean = pendingHome.also { pendingHome = false }

    fun nativeExit(activity: ComponentActivity) {
        if (Build.VERSION.SDK_INT >= 31) {
            activity.splashScreen.setOnExitAnimationListener { it.remove() }
        }
    }
}

internal const val INTRO_DURATION = 3.6f
internal const val INTRO_EXIT = 3.04f

internal class HugIntro {
    var playing by mutableStateOf(false)
        private set
    private var target = Rect.Zero

    fun anchor(modifier: Modifier) = modifier.onGloballyPositioned { target = it.boundsInWindow() }

    fun attach(activity: ComponentActivity) {
        playing = true
        // Keep destination layout and hero measurement alive, but avoid drawing a second
        // full screen beneath the opaque stage. Restore before the first reveal frame.
        val content = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        val importance = content.importantForAccessibility
        val originalAlpha = content.alpha
        content.alpha = 0f
        content.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val overlay = ComposeView(activity)
        fun finish() {
            if (!playing) return
            content.alpha = originalAlpha
            content.importantForAccessibility = importance
            playing = false
            overlay.post { (overlay.parent as? ViewGroup)?.removeView(overlay) }
        }
        overlay.setContent {
            BackHandler { finish() }
            var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
            val elapsed = remember { mutableFloatStateOf(0f) }
            var scene by remember { mutableStateOf<HugScene?>(null) }
            LaunchedEffect(Unit) {
                val resources = activity.resources
                val loaded = withContext(Dispatchers.Default) {
                    val options = BitmapFactory.Options().apply { inScaled = false }
                    val frames = HugFrame.entries.map {
                        BitmapFactory.decodeResource(resources, it.resource, options)
                    }
                    if (frames.any { it == null }) null else HugScene(frames.requireNoNulls())
                }
                if (loaded == null || !playing) {
                    finish()
                    return@LaunchedEffect
                }
                scene = loaded
                val start = withFrameNanos { it }
                var revealed = false
                while (playing && elapsed.floatValue < INTRO_DURATION && ValueAnimator.areAnimatorsEnabled()) {
                    elapsed.floatValue = withFrameNanos { (it - start) / 1_000_000_000f }
                    if (!revealed && elapsed.floatValue >= INTRO_EXIT - .05f) {
                        content.alpha = originalAlpha
                        revealed = true
                    }
                }
                finish()
            }
            val skip = stringResource(R.string.hug_skip)
            Box(Modifier.fillMaxSize().onGloballyPositioned { offset = it.boundsInWindow().topLeft }
                .clickable(remember { MutableInteractionSource() }, indication = null,
                    role = Role.Button, onClickLabel = skip) { finish() }) {
                Canvas(Modifier.fillMaxSize()) {
                    val movie = scene
                    if (movie == null) drawRect(Color(0xFFFFF4DD))
                    else movie.render(drawContext.canvas.nativeCanvas, size.width, size.height,
                        elapsed.floatValue, target, offset)
                }
                if (scene == null) Image(painterResource(R.drawable.intro_sprout), null,
                    Modifier.align(Alignment.Center).size(57.dp))
                Text(skip, color = Eco.pine, style = Eco.fonts.labelLarge,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                        .graphicsLayer { alpha = 1f - smooth(elapsed.floatValue, 2.72f, INTRO_EXIT) }
                        .padding(18.dp))
            }
        }
        activity.addContentView(overlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }
}
