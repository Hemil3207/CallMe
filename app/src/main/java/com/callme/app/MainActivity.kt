package com.callme.app

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Bundle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var nameIn: EditText
    private lateinit var numIn: EditText
    private lateinit var secIn: EditText
    private lateinit var status: TextView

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

    private fun box(fill: Int, stroke: Int = 0, r: Int = 14) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun btn(t: String, bg: Int, fg: Int, onClick: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; setTextColor(fg); textSize = 16f
        background = box(bg, if (bg == Color.WHITE) 0xFFD6D3CB.toInt() else 0)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) }
    }

    private fun field(hint: String, type: Int) = EditText(this).apply {
        this.hint = hint; inputType = type; setSingleLine()
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = box(Color.WHITE, 0xFFD6D3CB.toInt(), 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
    }

    private fun title(t: String, size: Float = 14f, bold: Boolean = true) = TextView(this).apply {
        text = t; textSize = size; setTextColor(0xFF1C1B1A.toInt())
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(16) }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        nameIn = field("Mom, Dad, a friend\u2019s name\u2026", InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_CLASS_TEXT)
        numIn = field("Phone number (optional)", InputType.TYPE_CLASS_PHONE)
        secIn = field("Seconds", InputType.TYPE_CLASS_NUMBER).apply { setText("30") }
        status = title("", 14f, false)

        val presets = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("10 sec" to 10, "30 sec" to 30, "1 min" to 60, "5 min" to 300, "15 min" to 900).forEach { (l, s) ->
            presets.addView(Button(this).apply {
                text = l; isAllCaps = false; textSize = 12f; minWidth = 0; minimumWidth = 0
                setPadding(dp(8), 0, dp(8), 0)
                background = box(Color.WHITE, 0xFFD6D3CB.toInt(), 20)
                setOnClickListener { secIn.setText(s.toString()) }
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(6) }
            })
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(40), dp(20), dp(40))
            addView(title("Call Me", 32f))
            addView(title("Schedule a call from anyone you choose and escape a boring chat.", 15f, false))
            addView(title("Who is calling?"))
            addView(nameIn)
            addView(btn("Pick from recent calls", Color.WHITE, 0xFF1C1B1A.toInt()) { pickFromLog() })
            addView(btn("Pick from contacts", Color.WHITE, 0xFF1C1B1A.toInt()) {
                contactPick.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
            })
            addView(title("Number (shown on the call screen)"))
            addView(numIn)
            addView(title("Call me after"))
            addView(presets, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
            addView(secIn)
            addView(btn("Start timer", 0xFF1F9D55.toInt(), Color.WHITE) { schedule() })
            addView(btn("Cancel scheduled call", Color.WHITE, 0xFFF0392E.toInt()) { cancel() })
            addView(status)
        }
        setContentView(ScrollView(this).apply { setBackgroundColor(0xFFF3F2EE.toInt()); addView(col) })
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
