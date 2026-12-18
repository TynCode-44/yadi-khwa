package com.yadikhwa.app.overlay

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.yadikhwa.app.data.model.BannerStyle
import java.util.IdentityHashMap

class FloatingBannerController(private val context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var accessibilityServiceRef: AccessibilityService? = null

    private var cachedOverlayContext: Context? = null
    private val attachedViews = LinkedHashSet<BannerOverlayView>()
    private val viewManagers = IdentityHashMap<BannerOverlayView, WindowManager>()
    private var activeView: BannerOverlayView? = null
    private var activeWindowManager: WindowManager? = null
    private var activeParams: WindowManager.LayoutParams? = null
    private var activeStyle: BannerStyle? = null
    private var activeWindowType: Int = 0
    private var activeScreenWidthPx: Int = 0
    private var isDismissing: Boolean = false
    private var dismissRunnable: Runnable? = null
    private var forceDetachRunnable: Runnable? = null
    private var lastDismissAnimMs: Long = 200L

    fun attachAccessibilityService(service: AccessibilityService?) {
        val previous = accessibilityServiceRef
        accessibilityServiceRef = service
        if (service == null && previous != null) {
            mainHandler.post {
                if (activeWindowType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) {
                    cancelScheduledRunnables()
                    detachAllViews()
                }
            }
        }
    }

    fun canShowOverlay(): Boolean =
        accessibilityServiceRef != null || Settings.canDrawOverlays(appContext)

    private fun getOverlayWindowContext(forceRefresh: Boolean = false): Context {
        if (!forceRefresh) {
            cachedOverlayContext?.let { return it }
        }
        val created = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val dm = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                val defaultDisplay = dm?.getDisplay(Display.DEFAULT_DISPLAY)
                if (defaultDisplay != null) {
                    appContext
                        .createDisplayContext(defaultDisplay)
                        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
                } else {
                    appContext
                }
            }.getOrDefault(appContext)
        } else {
            appContext
        }
        cachedOverlayContext = created
        return created
    }

    private fun windowManagerFor(ctx: Context): WindowManager {
        return (ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?: (appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager)
    }

    @SuppressLint("RtlHardcoded")
    fun showBanner(
        promptText: String,
        durationMs: Long,
        style: BannerStyle = BannerStyle.FULL_TOP
    ) {
        mainHandler.post {
            val a11yService = accessibilityServiceRef
            val hasAppOverlay = Settings.canDrawOverlays(appContext)
            if (a11yService == null && !hasAppOverlay) {
                detachAllViews()
                return@post
            }
            cancelScheduledRunnables()

            val safeDuration = durationMs.coerceIn(300L, 4000L)
            val enterAnimMs = if (safeDuration < 1000L) 130L else 240L
            lastDismissAnimMs = if (safeDuration < 1000L) 120L else 200L

            val preferredWindowType = if (a11yService != null) {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            }
            val preferredCtx: Context = a11yService ?: getOverlayWindowContext()
            val preferredWm = windowManagerFor(preferredCtx)
            val screenWidthPx = getCurrentScreenWidthPx(preferredWm, preferredCtx)

            val view = activeView
            val existingWm = activeWindowManager
            val params = activeParams
            if (view != null &&
                existingWm != null &&
                !isDismissing &&
                view.isAttachedToWindow &&
                activeStyle == style &&
                activeWindowType == preferredWindowType &&
                activeScreenWidthPx == screenWidthPx &&
                params != null
            ) {
                attachedViews.filter { it !== view }.forEach { forceRemoveView(it) }
                if ((params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0) {
                    params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                    runCatching { existingWm.updateViewLayout(view, params) }
                }
                view.visibility = View.VISIBLE
                view.setupSwipeToDismiss()
                view.bind(promptText)
                scheduleAutoDismiss(safeDuration)
                return@post
            }

            detachAllViews()

            // 1. Prefer TYPE_ACCESSIBILITY_OVERLAY when AccessibilityService is bound by system_server
            if (a11yService != null) {
                val a11yWm = windowManagerFor(a11yService)
                val a11yWidth = getCurrentScreenWidthPx(a11yWm, a11yService)
                val a11yParams = buildLayoutParams(
                    style = style,
                    windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    screenWidthPx = a11yWidth,
                    overlayCtx = a11yService,
                    windowManager = a11yWm
                )
                if (tryAttachBanner(
                        overlayCtx = a11yService,
                        windowManager = a11yWm,
                        params = a11yParams,
                        windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        promptText = promptText,
                        style = style,
                        screenWidthPx = a11yWidth,
                        enterAnimMs = enterAnimMs,
                        safeDuration = safeDuration
                    )
                ) {
                    return@post
                }
            }

            // 2. Fallback to TYPE_APPLICATION_OVERLAY
            if (!hasAppOverlay) return@post

            val overlayCtx = getOverlayWindowContext()
            val overlayWm = windowManagerFor(overlayCtx)
            val overlayWidth = getCurrentScreenWidthPx(overlayWm, overlayCtx)
            val appParams = buildLayoutParams(
                style = style,
                windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                screenWidthPx = overlayWidth,
                overlayCtx = overlayCtx,
                windowManager = overlayWm
            )

            if (!tryAttachBanner(
                    overlayCtx = overlayCtx,
                    windowManager = overlayWm,
                    params = appParams,
                    windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    promptText = promptText,
                    style = style,
                    screenWidthPx = overlayWidth,
                    enterAnimMs = enterAnimMs,
                    safeDuration = safeDuration
                )
            ) {
                val refreshedCtx = getOverlayWindowContext(forceRefresh = true)
                val refreshedWm = windowManagerFor(refreshedCtx)
                val refreshedWidth = getCurrentScreenWidthPx(refreshedWm, refreshedCtx)
                val retryParams = buildLayoutParams(
                    style = style,
                    windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    screenWidthPx = refreshedWidth,
                    overlayCtx = refreshedCtx,
                    windowManager = refreshedWm
                )
                tryAttachBanner(
                    overlayCtx = refreshedCtx,
                    windowManager = refreshedWm,
                    params = retryParams,
                    windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    promptText = promptText,
                    style = style,
                    screenWidthPx = refreshedWidth,
                    enterAnimMs = enterAnimMs,
                    safeDuration = safeDuration
                )
            }
        }
    }

    @SuppressLint("RtlHardcoded")
    private fun buildLayoutParams(
        style: BannerStyle,
        windowType: Int,
        screenWidthPx: Int,
        overlayCtx: Context,
        windowManager: WindowManager
    ): WindowManager.LayoutParams {
        val maxBannerWidthPx = (480 * overlayCtx.resources.displayMetrics.density).toInt()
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

        return WindowManager.LayoutParams(
            layoutWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = windowGravity
            y = getTopOffsetPx(windowManager, overlayCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun tryAttachBanner(
        overlayCtx: Context,
        windowManager: WindowManager,
        params: WindowManager.LayoutParams,
        windowType: Int,
        promptText: String,
        style: BannerStyle,
        screenWidthPx: Int,
        enterAnimMs: Long,
        safeDuration: Long
    ): Boolean {
        val newView = BannerOverlayView(
            context = overlayCtx,
            style = style,
            onSwipeDismiss = { dismissWithAnimation() }
        ).apply {
            bind(promptText)
            if (ValueAnimator.areAnimatorsEnabled()) {
                prepareForEnter()
            }
        }
        return try {
            attachedViews.add(newView)
            viewManagers[newView] = windowManager
            windowManager.addView(newView, params)
            activeView = newView
            activeWindowManager = windowManager
            activeParams = params
            activeStyle = style
            activeWindowType = windowType
            activeScreenWidthPx = screenWidthPx
            isDismissing = false
            if (ValueAnimator.areAnimatorsEnabled()) {
                newView.animateEnter(enterAnimMs)
            }
            scheduleAutoDismiss(safeDuration)
            true
        } catch (_: Exception) {
            attachedViews.remove(newView)
            forceRemoveView(newView)
            false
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

        val wm = viewManagers[view] ?: activeWindowManager ?: windowManagerFor(getOverlayWindowContext())
        isDismissing = true
        view.disableTouchHandling()

        activeParams?.let { params ->
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            runCatching { wm.updateViewLayout(view, params) }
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

        val ownerWm = viewManagers.remove(view)
        val fallbackWm = windowManagerFor(getOverlayWindowContext())
        val appWm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val removedImmediate = (ownerWm != null && runCatching { ownerWm.removeViewImmediate(view) }.isSuccess) ||
            runCatching { fallbackWm.removeViewImmediate(view) }.isSuccess ||
            runCatching { appWm.removeViewImmediate(view) }.isSuccess
        if (!removedImmediate) {
            val removedAsync = (ownerWm != null && runCatching { ownerWm.removeView(view) }.isSuccess) ||
                runCatching { fallbackWm.removeView(view) }.isSuccess
            if (!removedAsync) {
                runCatching { appWm.removeView(view) }
            }
        }

        attachedViews.remove(view)
        if (activeView === view) {
            activeView = null
            activeWindowManager = null
            activeParams = null
            activeStyle = null
            activeWindowType = 0
            activeScreenWidthPx = 0
            isDismissing = false
        }
    }

    private fun detachAllViews() {
        attachedViews.toList().forEach { forceRemoveView(it) }
        activeView?.let { forceRemoveView(it) }
        attachedViews.clear()
        viewManagers.clear()
        activeView = null
        activeWindowManager = null
        activeParams = null
        activeStyle = null
        activeWindowType = 0
        activeScreenWidthPx = 0
        isDismissing = false
    }

    private fun getCurrentScreenWidthPx(windowManager: WindowManager, overlayCtx: Context): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { windowManager.currentWindowMetrics.bounds.width() }
                .getOrDefault(overlayCtx.resources.displayMetrics.widthPixels)
        } else {
            overlayCtx.resources.displayMetrics.widthPixels
        }
    }

    private fun getTopOffsetPx(windowManager: WindowManager, overlayCtx: Context): Int {
        val extraPadding = (8 * overlayCtx.resources.displayMetrics.density).toInt()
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
        val resId = overlayCtx.resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarHeight = if (resId > 0) overlayCtx.resources.getDimensionPixelSize(resId) else 0
        return statusBarHeight + extraPadding
    }
}
