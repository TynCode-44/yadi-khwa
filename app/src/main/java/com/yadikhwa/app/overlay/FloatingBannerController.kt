package com.yadikhwa.app.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.yadikhwa.app.data.model.BannerStyle

class FloatingBannerController(private val context: Context) {

    private val appContext = context.applicationContext
    private val windowManager: WindowManager by lazy {
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    private val attachedViews = LinkedHashSet<BannerOverlayView>()
    private var activeView: BannerOverlayView? = null
    private var activeParams: WindowManager.LayoutParams? = null
    private var activeStyle: BannerStyle? = null
    private var activeScreenWidthPx: Int = 0
    private var isDismissing: Boolean = false
    private var dismissRunnable: Runnable? = null
    private var forceDetachRunnable: Runnable? = null
    private var lastDismissAnimMs: Long = 200L

    fun canShowOverlay(): Boolean = Settings.canDrawOverlays(appContext)

    @SuppressLint("RtlHardcoded")
    fun showBanner(
        promptText: String,
        durationMs: Long,
        style: BannerStyle = BannerStyle.FULL_TOP
    ) {
        mainHandler.post {
            if (!canShowOverlay()) {
                detachAllViews()
                return@post
            }
            cancelScheduledRunnables()

            val safeDuration = durationMs.coerceIn(300L, 4000L)
            val enterAnimMs = if (safeDuration < 1000L) 130L else 240L
            lastDismissAnimMs = if (safeDuration < 1000L) 120L else 200L
            val screenWidthPx = getCurrentScreenWidthPx()

            val view = activeView
            val params = activeParams
            if (view != null &&
                !isDismissing &&
                view.isAttachedToWindow &&
                activeStyle == style &&
                activeScreenWidthPx == screenWidthPx &&
                params != null
            ) {
                // Sweep any stale orphaned overlays if any ever existed
                attachedViews.filter { it !== view }.forEach { forceRemoveView(it) }
                if ((params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0) {
                    params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                    runCatching { windowManager.updateViewLayout(view, params) }
                }
                view.visibility = View.VISIBLE
                view.setupSwipeToDismiss()
                view.bind(promptText)
                scheduleAutoDismiss(safeDuration)
                return@post
            }

            detachAllViews()

            val newView = BannerOverlayView(
                context = appContext,
                style = style,
                onSwipeDismiss = { dismissWithAnimation() }
            ).apply {
                bind(promptText)
                if (ValueAnimator.areAnimatorsEnabled()) {
                    prepareForEnter()
                }
            }

            val maxBannerWidthPx = (480 * appContext.resources.displayMetrics.density).toInt()

            val (layoutWidth, windowGravity) = when (style) {
                BannerStyle.FULL_TOP, BannerStyle.DARK_COPPER ->
                    minOf(screenWidthPx, maxBannerWidthPx) to (Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                BannerStyle.COMPACT_PILL ->
                    WindowManager.LayoutParams.WRAP_CONTENT to (Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                BannerStyle.TOP_RIGHT_CARD ->
                    WindowManager.LayoutParams.WRAP_CONTENT to (Gravity.TOP or Gravity.RIGHT)
                BannerStyle.TOP_LEFT_CARD ->
                    WindowManager.LayoutParams.WRAP_CONTENT to (Gravity.TOP or Gravity.LEFT)
            }

            val newParams = WindowManager.LayoutParams(
                layoutWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = windowGravity
                y = getTopOffsetPx()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            try {
                attachedViews.add(newView)
                windowManager.addView(newView, newParams)
                activeView = newView
                activeParams = newParams
                activeStyle = style
                activeScreenWidthPx = screenWidthPx
                isDismissing = false
                if (ValueAnimator.areAnimatorsEnabled()) {
                    newView.animateEnter(enterAnimMs)
                }
                scheduleAutoDismiss(safeDuration)
            } catch (_: Exception) {
                attachedViews.remove(newView)
                forceRemoveView(newView)
            }
        }
    }

    fun dismissNow() {
        mainHandler.post {
            cancelScheduledRunnables()
            detachAllViews()
        }
    }

    private fun scheduleAutoDismiss(durationMs: Long) {
        val safeDuration = durationMs.coerceIn(300L, 4000L)
        val runnable = Runnable { dismissWithAnimation() }
        dismissRunnable = runnable
        mainHandler.postDelayed(runnable, safeDuration)
    }

    private fun dismissWithAnimation() {
        cancelScheduledRunnables()
        val view = activeView
        if (view == null) {
            detachAllViews()
            return
        }

        isDismissing = true
        view.disableTouchHandling()

        // Immediately stop intercepting any touch events on all OEMs even before exit animation completes
        activeParams?.let { params ->
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            runCatching { windowManager.updateViewLayout(view, params) }
        }

        if (!ValueAnimator.areAnimatorsEnabled()) {
            detachAllViews()
            return
        }

        val deadline = Runnable {
            forceRemoveView(view)
            detachAllViews()
        }
        forceDetachRunnable = deadline
        mainHandler.postDelayed(deadline, lastDismissAnimMs + 60L)

        view.animateExit(lastDismissAnimMs) {
            mainHandler.removeCallbacks(deadline)
            if (forceDetachRunnable === deadline) {
                forceDetachRunnable = null
            }
            forceRemoveView(view)
            detachAllViews()
        }
    }

    private fun cancelScheduledRunnables() {
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        dismissRunnable = null
        forceDetachRunnable?.let { mainHandler.removeCallbacks(it) }
        forceDetachRunnable = null
    }

    private fun forceRemoveView(view: BannerOverlayView) {
        view.cancelAnimationsAndReset()
        view.disableTouchHandling()
        view.visibility = View.GONE

        // Always attempt removal regardless of isAttachedToWindow so pre-layout views never leak
        val removedImmediate = runCatching { windowManager.removeViewImmediate(view) }.isSuccess
        if (!removedImmediate) {
            runCatching { windowManager.removeView(view) }
        }

        attachedViews.remove(view)
        if (activeView === view) {
            activeView = null
            activeParams = null
            activeStyle = null
            activeScreenWidthPx = 0
            isDismissing = false
        }
    }

    private fun detachAllViews() {
        attachedViews.toList().forEach { forceRemoveView(it) }
        activeView?.let { forceRemoveView(it) }
        attachedViews.clear()
        activeView = null
        activeParams = null
        activeStyle = null
        activeScreenWidthPx = 0
        isDismissing = false
    }

    private fun getCurrentScreenWidthPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { windowManager.currentWindowMetrics.bounds.width() }
                .getOrDefault(appContext.resources.displayMetrics.widthPixels)
        } else {
            appContext.resources.displayMetrics.widthPixels
        }
    }

    private fun getTopOffsetPx(): Int {
        val extraPadding = (8 * appContext.resources.displayMetrics.density).toInt()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val topInset = runCatching {
                windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
                ).top
            }.getOrDefault(0)
            if (topInset > 0) {
                return topInset + extraPadding
            }
        }
        val resId = appContext.resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarHeight = if (resId > 0) appContext.resources.getDimensionPixelSize(resId) else 0
        return statusBarHeight + extraPadding
    }
}
