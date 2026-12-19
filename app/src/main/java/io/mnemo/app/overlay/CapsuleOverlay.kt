package io.mnemo.app.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 提醒胶囊：ColorOS 的流体云对第三方不开自建，这里用「显示在其他应用上层」自绘一个
 * 等价物——顶部居中的一条深色圆角胶囊，三秒后自己收掉，点一下打开 App。
 *
 * 刻意保持短生命周期：它不是常驻悬浮窗，只是把到点提醒做成一个像样的弹出动作。
 */
object CapsuleOverlay {

    private var attached: View? = null

    fun canDraw(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    fun show(context: Context, title: String, subtitle: String) {
        val app = context.applicationContext
        if (!canDraw(app)) return
        dismiss()

        val wm = app.getSystemService(WindowManager::class.java) ?: return
        val density = app.resources.displayMetrics.density

        val card = LinearLayout(app).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = 26 * density
                setColor(Color.parseColor("#E61B211E"))
            }
            setPadding(
                (16 * density).toInt(), (11 * density).toInt(),
                (16 * density).toInt(), (11 * density).toInt(),
            )
        }
        card.addView(TextView(app).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, 0, 0, (2 * density).toInt())
        })
        card.addView(TextView(app).apply {
            text = subtitle
            setTextColor(Color.parseColor("#B8C4BC"))
            textSize = 12f
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (44 * density).toInt()
        }

        val wrapper = FrameLayout(app).apply {
            addView(card, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ))
        }
        wrapper.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_UP) {
                runCatching {
                    app.startActivity(
                        app.packageManager.getLaunchIntentForPackage(app.packageName)
                            ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                dismiss()
            }
            true
        }
        wrapper.alpha = 0f
        wrapper.translationY = -20 * density

        runCatching {
            wm.addView(wrapper, params)
            attached = wrapper
            wrapper.animate().alpha(1f).translationY(0f).setDuration(180).start()
            wrapper.postDelayed({ dismiss() }, 3_200)
        }
    }

    fun dismiss() {
        val v = attached ?: return
        attached = null
        runCatching {
            (v.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.removeView(v)
        }
    }
}
