package com.volumewake.app.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import com.volumewake.app.AppContainer
import com.volumewake.app.R
import com.volumewake.app.core.AppSettings
import com.volumewake.app.core.TriggerAction
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The optional floating assistive power button.
 *
 * Window type: if the user granted "display over other apps" we use TYPE_APPLICATION_OVERLAY from
 * the foreground service. If not, but the accessibility service is connected, we fall back to
 * TYPE_ACCESSIBILITY_OVERLAY which needs no extra permission.
 */
class OverlayController(private val service: Context, private val c: AppContainer) {

    private var view: FloatingButtonView? = null
    private var windowManager: WindowManager? = null
    private var params: WindowManager.LayoutParams? = null
    private var dragStartX = 0
    private var dragStartY = 0

    fun apply(s: AppSettings) {
        try {
            if (!s.overlayEnabled || !s.serviceEnabled) {
                hide()
            } else if (view == null) {
                show(s)
            } else {
                update(s)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "overlay failed", t)
            c.runtime.lastError.value = RuntimeError.OVERLAY_FAILED
            hide()
        }
    }

    fun hide() {
        val v = view ?: return
        try {
            windowManager?.removeViewImmediate(v)
        } catch (t: Throwable) {
            Log.w(TAG, "overlay remove failed", t)
        }
        view = null
        params = null
        windowManager = null
    }

    private fun show(s: AppSettings) {
        val a11y = VolumeAccessibilityService.instance
        val host: Context
        val type: Int
        if (Settings.canDrawOverlays(service)) {
            host = service
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else if (a11y != null) {
            host = a11y
            type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            c.runtime.lastError.value = RuntimeError.OVERLAY_FAILED
            return
        }

        val density = host.resources.displayMetrics.density
        val sizePx = (s.overlaySizeDp * density).roundToInt()
        val lp = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        lp.gravity = Gravity.TOP or Gravity.START
        val dm = host.resources.displayMetrics
        lp.x = if (s.overlayX >= 0) s.overlayX else dm.widthPixels - sizePx - (12 * density).roundToInt()
        lp.y = if (s.overlayY >= 0) s.overlayY else dm.heightPixels / 3

        val v = FloatingButtonView(host)
        v.contentDescription = host.getString(R.string.overlay_cd)
        v.alpha = s.overlayOpacityPct / 100f
        v.onTap = { run(c.settings.value.overlayTapAction) }
        v.onLongPress = { run(c.settings.value.overlayLongPressAction) }
        v.onDragStart = {
            dragStartX = lp.x
            dragStartY = lp.y
        }
        v.onDrag = { dx, dy ->
            lp.x = (dragStartX + dx).coerceAtLeast(0)
            lp.y = (dragStartY + dy).coerceAtLeast(0)
            try {
                windowManager?.updateViewLayout(v, lp)
            } catch (t: Throwable) {
                Log.w(TAG, "overlay move failed", t)
            }
        }
        v.onDragEnd = {
            val x = lp.x
            val y = lp.y
            c.scope.launch { c.settingsRepo.update { it.copy(overlayX = x, overlayY = y) } }
        }

        val wm = host.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        wm.addView(v, lp)
        windowManager = wm
        params = lp
        view = v
    }

    private fun update(s: AppSettings) {
        val v = view ?: return
        val lp = params ?: return
        v.alpha = s.overlayOpacityPct / 100f
        val density = v.resources.displayMetrics.density
        val sizePx = (s.overlaySizeDp * density).roundToInt()
        if (lp.width != sizePx) {
            lp.width = sizePx
            lp.height = sizePx
            windowManager?.updateViewLayout(v, lp)
        }
    }

    private fun run(action: TriggerAction) {
        c.actions.run(action, c.settings.value.haptic)
    }

    private companion object {
        const val TAG = "VolumeWake"
    }
}

/** A round gradient button with a power glyph. Draggable; tap and long-press are reported. */
class FloatingButtonView(context: Context) : View(context) {
    var onTap: () -> Unit = {}
    var onLongPress: () -> Unit = {}
    var onDragStart: () -> Unit = {}
    var onDrag: (dx: Int, dy: Int) -> Unit = { _, _ -> }
    var onDragEnd: () -> Unit = {}

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }
    private val arcBounds = RectF()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var longFired = false
    private var pressed = false

    private val longRunnable = Runnable {
        longFired = true
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        onLongPress()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        fill.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xFF1E3A8A.toInt(), 0xFF4B3FC7.toInt(), 0xFF7C3AED.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
        glyph.strokeWidth = w * 0.075f
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val scale = if (pressed) 0.92f else 1f
        canvas.save()
        canvas.scale(scale, scale, w / 2, h / 2)
        canvas.drawCircle(w / 2, h / 2, w / 2 * 0.94f, fill)

        val cx = w / 2
        val cy = h / 2
        val r = w * 0.2f
        arcBounds.set(cx - r, cy - r, cx + r, cy + r)
        // Power symbol: an almost-closed ring with a gap at 12 o'clock, plus a short stem.
        canvas.drawArc(arcBounds, -50f, 280f, false, glyph)
        canvas.drawLine(cx, cy - r * 1.25f, cx, cy - r * 0.1f, glyph)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                moved = false
                longFired = false
                pressed = true
                invalidate()
                postDelayed(longRunnable, LONG_PRESS_MS)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                if (!moved && hypot(dx, dy) > slop) {
                    moved = true
                    removeCallbacks(longRunnable)
                    onDragStart()
                }
                if (moved) onDrag(dx.toInt(), dy.toInt())
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longRunnable)
                pressed = false
                invalidate()
                when {
                    moved -> onDragEnd()
                    !longFired -> {
                        performClick()
                        onTap()
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longRunnable)
                pressed = false
                invalidate()
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private companion object {
        const val LONG_PRESS_MS = 550L
    }
}
