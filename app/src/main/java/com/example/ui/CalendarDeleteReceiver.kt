package com.example.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat

class CalendarDeleteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getLongExtra("EVENT_ID", -1L)
        if (eventId != -1L) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
                Log.w("CalendarDeleteReceiver", "WRITE_CALENDAR permission not granted; skipping event deletion")
                return
            }
            try {
                val cr = context.contentResolver
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
                cr.delete(uri, null, null)
            } catch (se: SecurityException) {
                Log.w("CalendarDeleteReceiver", "SecurityException deleting calendar event", se)
            } catch (e: Exception) {
                Log.w("CalendarDeleteReceiver", "Error deleting calendar event", e)
            }
        }
    }
}
