package com.yadikhwa.app.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.yadikhwa.app.R
import com.yadikhwa.app.data.model.BannerStyle
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

@SuppressLint("ViewConstructor")
class BannerOverlayView(
    context: Context,
    private val style: BannerStyle = BannerStyle.FULL_TOP,
    private val onSwipeDismiss: () -> Unit
) : FrameLayout(context) {

    private val cardContainer: LinearLayout
    private val titleView: TextView
    private val iconView: ImageView

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downRawX = 0f
    private var downRawY = 0f
    private var isDragging = false

    init {
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        clipChildren = false
        clipToPadding = false

        val isCornerCard = style == BannerStyle.TOP_RIGHT_CARD || style == BannerStyle.TOP_LEFT_CARD
        val isCompactPill = style == BannerStyle.COMPACT_PILL
        val isDarkCopper = style == BannerStyle.DARK_COPPER

        val outerHorizPad = when {
            isCornerCard -> dp(12)
            isCompactPill -> dp(20)
            else -> dp(16)
        }
        val padTop = dp(10)
        val padBottom = dp(8)
        setPadding(outerHorizPad, padTop, outerHorizPad, padBottom)

        val bgColor = if (isDarkCopper) Color.parseColor("#2B211B") else Color.parseColor("#FBF8F3")
        val strokeColor = when {
            isDarkCopper -> Color.parseColor("#B86B43")
            isCompactPill -> Color.parseColor("#B86B43")
            else -> Color.parseColor("#D4A383")
        }
        val strokeWidthPx = when {
            isCompactPill -> dp(1.25f)
            else -> dp(1.5f)
        }
        val cornerRadiusPx = when {
            isCompactPill -> dpF(50)
            isCornerCard -> dpF(18)
            else -> dpF(22)
        }

        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(bgColor)
            setStroke(strokeWidthPx, strokeColor)
        }

        val boldTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.vazirmatn_bold)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD

        cardContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            elevation = dpF(10)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            when {
                isCornerCard -> {
                    gravity = Gravity.CENTER_HORIZONTAL
                    minimumWidth = dp(124)
                    minimumHeight = dp(96)
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                }
                isCompactPill -> {
                    setPadding(dp(14), dp(9), dp(14), dp(9))
                }
                else -> {
                    setPadding(dp(16), dp(14), dp(16), dp(10))
                }
            }
        }

        iconView = ImageView(context).apply {
            setImageResource(R.drawable.ic_islamic_star)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }

        val textColor = if (isDarkCopper) Color.parseColor("#FBF8F3") else Color.parseColor("#2B211B")

        titleView = TextView(context).apply {
            setTextColor(textColor)
            typeface = boldTypeface
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = true
            textDirection = View.TEXT_DIRECTION_RTL
            when {
                isCornerCard -> {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                    gravity = Gravity.CENTER_HORIZONTAL
                    maxLines = 3
                    maxWidth = dp(156)
                    setLineSpacing(dpF(2), 1.0f)
                }
                isCompactPill -> {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    maxLines = 2
                    val maxPillTextWidth = (resources.displayMetrics.widthPixels - dp(104)).coerceAtLeast(dp(140))
                    maxWidth = minOf(maxPillTextWidth, dp(320))
                    setLineSpacing(dpF(2), 1.0f)
                }
                else -> {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    maxLines = 3
                    setLineSpacing(dpF(3), 1.0f)
                }
            }
        }

        if (isCornerCard) {
            val starSize = dp(26)
            cardContainer.addView(
                iconView,
                LinearLayout.LayoutParams(starSize, starSize).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(6)
                }
            )
            cardContainer.addView(
                titleView,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            )
            addView(
                cardContainer,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            )
        } else if (isCompactPill) {
            val contentRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val iconSize = dp(22)
            contentRow.addView(
                iconView,
                LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    marginEnd = dp(8)
                }
            )
            contentRow.addView(
                titleView,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            cardContainer.addView(
                contentRow,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            addView(
                cardContainer,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            )
        } else {
            val contentRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val iconSize = dp(34)
            contentRow.addView(
                iconView,
                LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    marginEnd = dp(12)
                }
            )
            contentRow.addView(
                titleView,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            cardContainer.addView(
                contentRow,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            // Subtle copper swipe handle pill
            val handlePill = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpF(4)
                    setColor(if (isDarkCopper) Color.parseColor("#B86B43") else Color.parseColor("#D4A383"))
                    alpha = if (isDarkCopper) 190 else 150
                }
            }
            cardContainer.addView(
                handlePill,
                LinearLayout.LayoutParams(dp(34), dp(3)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = dp(8)
                }
            )

            addView(
                cardContainer,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            )
        }

        setupSwipeToDismiss()
    }

    fun bind(promptText: String) {
        titleView.text = promptText
        cancelAnimationsAndReset()
    }

    fun prepareForEnter() {
        cardContainer.animate().cancel()
        cardContainer.alpha = 0f
        cardContainer.translationX = 0f
        cardContainer.translationY = -dpF(48)
    }

    fun animateEnter(durationMs: Long) {
        cardContainer.animate().cancel()
        cardContainer.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(durationMs)
            .setInterpolator(DecelerateInterpolator())
            .setListener(null)
            .start()
    }

    fun animateExit(durationMs: Long, onFinished: () -> Unit) {
        cardContainer.animate().cancel()
        val invoked = AtomicBoolean(false)
        val finishOnce = {
            if (invoked.compareAndSet(false, true)) {
                onFinished()
            }
        }
        cardContainer.animate()
            .translationY(-dpF(56))
            .alpha(0f)
            .setDuration(durationMs)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    finishOnce()
                }

                override fun onAnimationCancel(animation: Animator) {
                    finishOnce()
                }
            })
            .start()
    }

    fun cancelAnimationsAndReset() {
        cardContainer.animate().setListener(null)
        cardContainer.animate().cancel()
        cardContainer.translationX = 0f
        cardContainer.translationY = 0f
        cardContainer.alpha = 1f
    }

    @SuppressLint("ClickableViewAccessibility")
    fun disableTouchHandling() {
        cardContainer.setOnTouchListener(null)
        isClickable = false
        isFocusable = false
    }

    @SuppressLint("ClickableViewAccessibility")
    fun setupSwipeToDismiss() {
        isClickable = true
        cardContainer.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        if (abs(dx) >= abs(dy)) {
                            view.translationX = dx
                            view.alpha = (1f - abs(dx) / dpF(220)).coerceIn(0.25f, 1f)
                        } else if (dy < 0f) {
                            view.translationY = dy
                            view.alpha = (1f - abs(dy) / dpF(120)).coerceIn(0.25f, 1f)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    val dismissHorizontal = abs(dx) > dpF(72)
                    val dismissUp = dy < -dpF(36)
                    if (!isDragging || dismissHorizontal || dismissUp) {
                        onSwipeDismiss()
                    } else {
                        view.animate()
                            .translationX(0f)
                            .translationY(0f)
                            .alpha(1f)
                            .setDuration(160L)
                            .setListener(null)
                            .start()
                    }
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    view.animate()
                        .translationX(0f)
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(160L)
                        .setListener(null)
                        .start()
                    isDragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun dpF(value: Int): Float =
        value * resources.displayMetrics.density
}
