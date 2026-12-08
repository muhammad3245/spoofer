package com.spooferpro.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.atan2
import kotlin.math.hypot

class FloatingJoystickWindow(
    private val context: Context,
    private val onJoystickInput: (angle: Float, magnitude: Float) -> Unit,
    private val onStopRequested: () -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var rootView: View? = null

    fun show() {
        mainHandler.post {
            if (rootView != null || !Settings.canDrawOverlays(context)) return@post
            val density = context.resources.displayMetrics.density
            val padSizePx = (128 * density).toInt()

            val layoutParams =
                WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = (24 * density).toInt()
                    y = (220 * density).toInt()
                }

            val container =
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    val pad = (8 * density).toInt()
                    setPadding(pad, pad, pad, pad)
                    background =
                        GradientDrawable().apply {
                            setColor(Color.argb(225, 24, 24, 30))
                            cornerRadius = 20 * density
                            setStroke((1 * density).toInt(), Color.argb(90, 255, 255, 255))
                        }
                }

            val header =
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }

            val dragHandle =
                TextView(context).apply {
                    text = "⠿ Move"
                    textSize = 11f
                    setTextColor(Color.LTGRAY)
                    setPadding((6 * density).toInt(), (2 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                }

            var initialX = 0
            var initialY = 0
            var initialTouchX = 0f
            var initialTouchY = 0f

            @SuppressLint("ClickableViewAccessibility")
            val dragListener =
                View.OnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            initialX = layoutParams.x
                            initialY = layoutParams.y
                            initialTouchX = event.rawX
                            initialTouchY = event.rawY
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            layoutParams.x = initialX + (event.rawX - initialTouchX).toInt()
                            layoutParams.y = initialY + (event.rawY - initialTouchY).toInt()
                            runCatching { windowManager.updateViewLayout(container, layoutParams) }
                            true
                        }
                        else -> false
                    }
                }
            dragHandle.setOnTouchListener(dragListener)

            val stopBtn =
                TextView(context).apply {
                    text = "✕"
                    textSize = 13f
                    setTextColor(Color.rgb(248, 113, 113))
                    setPadding((8 * density).toInt(), (2 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
                    setOnClickListener { onStopRequested() }
                }

            header.addView(dragHandle)
            header.addView(stopBtn)
            container.addView(header)

            val joyPad = JoystickPadView(context, onJoystickInput)
            container.addView(joyPad, LinearLayout.LayoutParams(padSizePx, padSizePx))

            runCatching {
                windowManager.addView(container, layoutParams)
                rootView = container
            }
        }
    }

    fun dismiss() {
        mainHandler.post {
            rootView?.let { view ->
                runCatching { windowManager.removeView(view) }
                rootView = null
            }
        }
    }

    private class JoystickPadView(
        context: Context,
        private val onInput: (angle: Float, magnitude: Float) -> Unit,
    ) : View(context) {
        private val ringPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(60, 147, 197, 253)
                style = Paint.Style.FILL
            }
        private val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(140, 147, 197, 253)
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        private val thumbPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(96, 165, 250)
                style = Paint.Style.FILL
            }

        private var offsetX = 0f
        private var offsetY = 0f

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val outerR = (minOf(width, height) / 2f) - 8f
            val thumbR = outerR * 0.34f
            canvas.drawCircle(cx, cy, outerR, ringPaint)
            canvas.drawCircle(cx, cy, outerR, borderPaint)
            canvas.drawCircle(cx + offsetX, cy + offsetY, thumbR, thumbPaint)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val cx = width / 2f
            val cy = height / 2f
            val outerR = (minOf(width, height) / 2f) - 8f
            val thumbR = outerR * 0.34f
            val maxOffset = (outerR - thumbR).coerceAtLeast(10f)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - cx
                    val dy = event.y - cy
                    val dist = hypot(dx, dy)
                    if (dist > maxOffset) {
                        offsetX = dx / dist * maxOffset
                        offsetY = dy / dist * maxOffset
                    } else {
                        offsetX = dx
                        offsetY = dy
                    }
                    val magnitude = (hypot(offsetX, offsetY) / maxOffset).coerceIn(0f, 1f)
                    val angle =
                        if (magnitude < 0.05f) {
                            0f
                        } else {
                            val deg = Math.toDegrees(atan2(offsetX.toDouble(), -offsetY.toDouble())).toFloat()
                            if (deg < 0f) deg + 360f else deg
                        }
                    onInput(angle, magnitude)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    offsetX = 0f
                    offsetY = 0f
                    onInput(0f, 0f)
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
