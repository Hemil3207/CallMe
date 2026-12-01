package com.callme.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        c.startForegroundService(
            Intent(c, RingService::class.java)
                .putExtra("name", i.getStringExtra("name"))
                .putExtra("number", i.getStringExtra("number"))
        )
    }
}
