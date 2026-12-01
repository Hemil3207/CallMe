package com.callme.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.ContactsContract
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.*
import java.util.Locale

class Chevron(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val path = Path().apply { moveTo(w * 0.12f, h * 0.88f); lineTo(w * 0.5f, h * 0.12f); lineTo(w * 0.88f, h * 0.88f) }
        cv.drawPath(path, p)
    }
}

class CallActivity : Activity() {
    private var name = ""
    private var number = ""
    private var ringing = true

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        name = intent.getStringExtra("name") ?: ""
        number = intent.getStringExtra("number") ?: ""
        showRinging()
        window.decorView.postDelayed({ if (ringing) finish() }, 45_000)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun oval(c: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
    private fun rr(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }

    private fun root(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        clipChildren = false
        setPadding(dp(20), dp(80), dp(20), dp(56))
        background = GradientDrawable().apply {
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = resources.displayMetrics.heightPixels * 0.85f
            setGradientCenter(0.35f, 0.3f)
            colors = intArrayOf(0xFF908F8D.toInt(), 0xFF565554.toInt(), 0xFF1E1D1D.toInt())
        }
    }

    private fun photoUri(): Uri? = try {
        contentResolver.query(
            Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
            arrayOf(ContactsContract.PhoneLookup.PHOTO_URI), null, null, null
        )?.use { c -> if (c.moveToFirst()) c.getString(0)?.let { Uri.parse(it) } else null }
    } catch (e: Exception) { null }

    private fun avatar(): View {
        val photo = if (number.isNotEmpty()) photoUri() else null
        val v: View = if (photo != null) ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; setImageURI(photo)
        } else TextView(this).apply {
            text = name.take(2).trim().take(1).uppercase(); textSize = 64f
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        v.background = oval(0xFF666564.toInt())
        v.outlineProvider = ViewOutlineProvider.BACKGROUND
        v.clipToOutline = true
        v.layoutParams = LinearLayout.LayoutParams(dp(176), dp(176))
        return v
    }

    private fun label(t: String, size: Float, alpha: Float = 1f, top: Int = 22) = TextView(this).apply {
        text = t; textSize = size; setTextColor(Color.WHITE); this.alpha = alpha
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(top) }
    }

    private fun swipeCol(color: Int, rot: Float, onTrigger: () -> Unit): LinearLayout {
        val chev = Chevron(this).apply {
            alpha = 0.6f
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(16))
        }
        ObjectAnimator.ofFloat(chev, "translationY", 0f, -dp(8).toFloat()).apply {
            duration = 800; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; start()
        }
        val circle = FrameLayout(this).apply {
            background = oval(color)
            layoutParams = LinearLayout.LayoutParams(dp(76), dp(76)).apply { topMargin = dp(18) }
            addView(ImageView(this@CallActivity).apply {
                setImageResource(R.drawable.ic_call); rotation = rot
            }, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER))
        }
        var startY = 0f
        circle.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { startY = e.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (e.rawY - startY).coerceIn(-dp(260).toFloat(), 0f)
                    v.translationY = dy
                    val s = 1f + (-dy / dp(260)) * 0.18f
                    v.scaleX = s; v.scaleY = s
                    chev.alpha = 0.6f * (1f - (-dy / dp(110)).coerceAtMost(1f))
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = e.rawY - startY
                    if (e.action == MotionEvent.ACTION_UP && dy < -dp(120)) {
                        onTrigger()
                    } else {
                        val hop = if (kotlin.math.abs(dy) < dp(10)) -dp(46).toFloat() else 0f
                        v.animate().translationY(hop).scaleX(1f).scaleY(1f).setDuration(160).withEndAction {
                            v.animate().translationY(0f).setDuration(220).start()
                        }.start()
                        chev.alpha = 0.6f
                    }
                    true
                }
                else -> false
            }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(chev); addView(circle)
        }
    }

    private fun showRinging() {
        val r = root()
        r.addView(avatar())
        r.addView(label(name, 38f, 1f, 26))
        r.addView(label((if (number.isNotEmpty()) "$number | " else "") + Locale.getDefault().displayCountry, 17f, 0.7f, 12))
        r.addView(TextView(this).apply {
            text = "1"; textSize = 12f; setTextColor(0xFFEDEDED.toInt()); gravity = Gravity.CENTER
            background = rr(0x55FFFFFF, 6)
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { topMargin = dp(18) }
        })
        r.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(12), dp(24), dp(12))
            background = rr(0x66000000, 30)
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(20) }
            addView(ImageView(this@CallActivity).apply {
                setImageResource(R.drawable.ic_chat); alpha = 0.8f
            }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(8) })
            addView(TextView(this@CallActivity).apply {
                text = "Reply with message"; textSize = 17f; setTextColor(Color.WHITE)
            })
            setOnClickListener { decline() }
        })
        r.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        r.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
            weightSum = 2f
            addView(swipeCol(0xFFFF3B30.toInt(), 135f) { decline() })
            addView(swipeCol(0xFF21C63F.toInt(), 0f) { answer() })
        }, LinearLayout.LayoutParams(-1, -2))
        setContentView(r)
    }

    private fun toggle(icon: String, cap: String): LinearLayout {
        var on = false
        val c = TextView(this).apply {
            text = icon; textSize = 24f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = oval(0x33FFFFFF)
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
            setOnClickListener { on = !on; background = oval(if (on) 0x99FFFFFF.toInt() else 0x33FFFFFF) }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(c)
            addView(label(cap, 13f, 0.8f, 8))
        }
    }

    private fun answer() {
        ringing = false
        stopService(Intent(this, RingService::class.java))
        val r = root()
        r.addView(avatar())
        r.addView(label(name, 36f, 1f, 24))
        r.addView(Chronometer(this).apply {
            base = SystemClock.elapsedRealtime(); start()
            textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; alpha = 0.8f
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) }
        })
        r.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        r.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(toggle("\uD83C\uDF99", "Mute"))
            addView(toggle("\u2328", "Keypad"))
            addView(toggle("\uD83D\uDD0A", "Speaker"))
        }, LinearLayout.LayoutParams(-1, -2))
        r.addView(FrameLayout(this).apply {
            background = oval(0xFFFF3B30.toInt())
            addView(ImageView(this@CallActivity).apply {
                setImageResource(R.drawable.ic_call); rotation = 135f
            }, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER))
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(76), dp(76)).apply { topMargin = dp(36) })
        setContentView(r)
    }

    private fun decline() {
        ringing = false
        stopService(Intent(this, RingService::class.java))
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { /* like a real call: use the buttons */ }
}
