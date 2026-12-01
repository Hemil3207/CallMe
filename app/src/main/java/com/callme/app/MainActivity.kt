package com.callme.app

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var nameIn: EditText
    private lateinit var numIn: EditText
    private lateinit var secIn: EditText
    private lateinit var status: TextView
    private val chips = mutableListOf<Pair<TextView, Int>>()

    private val BG1 = 0xFF0B0B14.toInt()
    private val BG2 = 0xFF1A1A2B.toInt()
    private val CARD = 0xFF181826.toInt()
    private val STROKE = 0xFF2E2E46.toInt()
    private val FILL = 0xFF26263C.toInt()
    private val MUTE = 0xFFB4B4CC.toInt()
    private val INKG = 0xFF05200F.toInt()

    private val contactPick = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@registerForActivityResult
        contentResolver.query(
            uri,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null
        )?.use { if (it.moveToFirst()) { nameIn.setText(it.getString(0)); numIn.setText(it.getString(1)) } }
    }

    private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { m ->
        if (m[Manifest.permission.READ_CALL_LOG] == true) showCallLog()
        else toast("Allow call log access to pick from recent calls")
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rr(fill: Int, stroke: Int = 0, r: Int = 16) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1), stroke)
    }
    private fun grad(r: Int = 16) = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF22C55E.toInt(), 0xFF14B8A6.toInt())
    ).apply { cornerRadius = dp(r).toFloat() }

    private fun lp(w: Int, h: Int, top: Int = 0, weight: Float = 0f) =
        LinearLayout.LayoutParams(w, h, weight).apply { topMargin = dp(top) }

    private fun tv(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun label(t: String, top: Int = 0) = tv(t.uppercase(), 12f, MUTE, true).apply {
        letterSpacing = 0.1f; layoutParams = lp(-2, -2, top)
    }
    private fun field(hint: String, type: Int) = EditText(this).apply {
        this.hint = hint; inputType = type; setSingleLine()
        textSize = 18f; setTextColor(Color.WHITE); setHintTextColor(0xFF7A7A98.toInt())
        setPadding(dp(16), 0, dp(16), 0)
        background = rr(0xFF10101A.toInt(), STROKE, 14)
        layoutParams = lp(-1, dp(54), 8)
    }
    private fun card(top: Int = 14) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(18), dp(18), dp(18))
        background = rr(CARD, STROKE, 22)
        layoutParams = lp(-1, -2, top)
    }
    private fun action(t: String, startGap: Int, endGap: Int, onClick: () -> Unit) =
        tv(t, 15f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; background = rr(FILL, STROKE, 14)
            layoutParams = lp(0, dp(50), 0, 1f).apply { marginStart = dp(startGap); marginEnd = dp(endGap) }
            setOnClickListener { onClick() }
        }

    private fun refreshChips() {
        val cur = secIn.text.toString().toLongOrNull()
        chips.forEach { (c, s) ->
            val on = cur == s.toLong()
            c.setTextColor(if (on) INKG else Color.WHITE)
            c.background = if (on) grad(20) else rr(FILL, STROKE, 20)
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = BG1
        window.navigationBarColor = BG1
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        nameIn = field("Mom, Dad, a friend\u2019s name\u2026", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        numIn = field("Phone number (optional)", InputType.TYPE_CLASS_PHONE)
        secIn = field("Custom seconds", InputType.TYPE_CLASS_NUMBER).apply { setText("30") }
        secIn.doAfterTextChanged { refreshChips() }
        status = tv("", 14f, MUTE).apply { gravity = Gravity.CENTER; layoutParams = lp(-1, -2, 16) }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_call); setColorFilter(INKG)
                setPadding(dp(13), dp(13), dp(13), dp(13))
                background = grad(26)
            }, LinearLayout.LayoutParams(dp(52), dp(52)))
            addView(tv("Call Me", 34f, Color.WHITE, true),
                LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(14) })
        }

        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = lp(-1, -2, 10) }
        listOf("10 sec" to 10, "30 sec" to 30, "1 min" to 60, "5 min" to 300, "15 min" to 900).forEach { (l, s) ->
            val c = tv(l, 13f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                layoutParams = lp(0, dp(40), 0, 1f).apply { marginEnd = dp(6) }
                setOnClickListener { secIn.setText(s.toString()) }
            }
            chips.add(c to s); chipRow.addView(c)
        }

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = lp(-1, -2, 12)
            addView(action("\uD83D\uDD58  Recent calls", 0, 6) { pickFromLog() })
            addView(action("\uD83D\uDC64  Contacts", 6, 0) {
                contactPick.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
            })
        }

        val startBtn = tv("Start timer", 18f, INKG, true).apply {
            gravity = Gravity.CENTER; background = grad(18)
            layoutParams = lp(-1, dp(60), 20)
            setOnClickListener { schedule() }
        }
        val cancelBtn = tv("Cancel scheduled call", 15f, 0xFFFF7B7B.toInt(), true).apply {
            gravity = Gravity.CENTER; background = rr(0x00000000, 0x66FF6B6B, 18)
            layoutParams = lp(-1, dp(52), 12)
            setOnClickListener { cancel() }
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(34), dp(20), dp(40))
            addView(header)
            addView(tv("Schedule a call from anyone you choose and escape a boring chat.", 15f, MUTE).apply {
                layoutParams = lp(-1, -2, 12)
            })
            addView(card(22).apply {
                addView(label("Who is calling"))
                addView(nameIn)
                addView(actions)
                addView(label("Number on call screen", 18))
                addView(numIn)
            })
            addView(card().apply {
                addView(label("Call me after"))
                addView(chipRow)
                addView(secIn)
            })
            addView(startBtn)
            addView(cancelBtn)
            addView(status)
        }
        setContentView(ScrollView(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(BG1, BG2))
            addView(col)
        })
        refreshChips()
    }

    private fun pickFromLog() {
        val need = arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS)
        if (need.all { checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED }) showCallLog()
        else perms.launch(need)
    }

    private fun showCallLog() {
        val items = mutableListOf<Pair<String, String>>()
        contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER),
            null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            val seen = HashSet<String>()
            while (c.moveToNext() && items.size < 40) {
                val num = c.getString(1) ?: continue
                if (num.isNotBlank() && seen.add(num)) items.add((c.getString(0) ?: "") to num)
            }
        }
        if (items.isEmpty()) { toast("No recent calls found"); return }
        val labels = items.map { if (it.first.isBlank()) it.second else "${it.first}\n${it.second}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Recent calls").setItems(labels) { _, i ->
            nameIn.setText(items[i].first.ifBlank { items[i].second })
            numIn.setText(items[i].second)
        }.show()
    }

    private fun alarmPi(name: String, number: String) = PendingIntent.getBroadcast(
        this, 1,
        Intent(this, AlarmReceiver::class.java).putExtra("name", name).putExtra("number", number),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun schedule() {
        val name = nameIn.text.toString().trim()
        if (name.isEmpty()) { nameIn.error = "Enter a name"; return }
        try {
            val am = getSystemService(AlarmManager::class.java)
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                toast("Allow \"Alarms & reminders\" for Call Me, then tap Start again")
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
                } catch (e: Exception) { }
                return
            }
            if (Build.VERSION.SDK_INT >= 34 &&
                !getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
                toast("Tip: allow full-screen notifications for Call Me so the call opens on the lock screen")
            }
            val secs = secIn.text.toString().toLongOrNull()?.coerceAtLeast(1) ?: 30L
            val at = System.currentTimeMillis() + secs * 1000
            val show = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), alarmPi(name, numIn.text.toString().trim()))
            status.text = "$name will call at " + SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(at))
            toast("Scheduled. You can close the app.")
        } catch (e: Exception) {
            toast("Could not schedule: ${e.message}")
        }
    }

    private fun cancel() {
        getSystemService(AlarmManager::class.java).cancel(alarmPi("", ""))
        stopService(Intent(this, RingService::class.java))
        status.text = "Cancelled"
    }
}
