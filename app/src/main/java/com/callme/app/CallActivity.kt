package com.callme.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.ContactsContract
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.*
import java.util.Locale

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

    private fun root(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(20), dp(90), dp(20), dp(60))
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF6B6A69.toInt(), 0xFF2A2929.toInt())
        )
    }

    private fun photoUri(): Uri? = try {
        contentResolver.query(
            Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
            arrayOf(ContactsContract.PhoneLookup.PHOTO_URI), null, null, null
        )?.use { c -> if (c.moveToFirst()) c.getString(0)?.let { Uri.parse(it) } else null }
    } catch (e: Exception) { null }

    private fun avatar(): View {
        val oval = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF555555.toInt()) }
        val photo = if (number.isNotEmpty()) photoUri() else null
        val v: View = if (photo != null) ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; setImageURI(photo)
        } else TextView(this).apply {
            text = name.take(1).uppercase(); textSize = 64f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        v.background = oval
        v.outlineProvider = ViewOutlineProvider.BACKGROUND
        v.clipToOutline = true
        v.layoutParams = LinearLayout.LayoutParams(dp(176), dp(176))
        return v
    }

    private fun label(t: String, size: Float, alpha: Float = 1f) = TextView(this).apply {
        text = t; textSize = size; setTextColor(Color.WHITE); this.alpha = alpha
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(14) }
    }

    private fun round(color: Int, rot: Float, onClick: () -> Unit) = TextView(this).apply {
        text = "\u260E"; textSize = 32f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        rotation = rot
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        layoutParams = LinearLayout.LayoutParams(dp(74), dp(74))
        setOnClickListener { onClick() }
    }

    private fun showRinging() {
        val r = root()
        r.addView(avatar())
        r.addView(label(name, 36f))
        val country = Locale.getDefault().displayCountry
        r.addView(label((if (number.isNotEmpty()) "$number | " else "") + country, 17f, 0.7f))
        r.addView(TextView(this).apply {
            text = "Reply with message"; textSize = 17f; setTextColor(Color.WHITE)
            setPadding(dp(24), dp(12), dp(24), dp(12))
            background = GradientDrawable().apply { setColor(0x59000000); cornerRadius = dp(30).toFloat() }
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(30) }
            setOnClickListener { decline() }
        })
        r.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            weightSum = 2f
        }
        fun cell(v: View) = FrameLayout(this).apply {
            addView(v, FrameLayout.LayoutParams(dp(74), dp(74), Gravity.CENTER))
            layoutParams = LinearLayout.LayoutParams(0, dp(90), 1f)
        }
        row.addView(cell(round(0xFFF0392E.toInt(), 135f) { decline() }))
        row.addView(cell(round(0xFF21C63F.toInt(), 0f) { answer() }))
        r.addView(row, LinearLayout.LayoutParams(-1, -2))
        setContentView(r)
    }

    private fun answer() {
        ringing = false
        stopService(Intent(this, RingService::class.java))
        val r = root()
        r.addView(avatar())
        r.addView(label(name, 36f))
        r.addView(Chronometer(this).apply {
            base = SystemClock.elapsedRealtime(); start()
            textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            alpha = 0.8f
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) }
        })
        r.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        r.addView(round(0xFFF0392E.toInt(), 135f) { finish() })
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
