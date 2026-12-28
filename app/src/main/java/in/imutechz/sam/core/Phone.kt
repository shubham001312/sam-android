package `in`.imutechz.sam.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import `in`.imutechz.sam.R

internal fun note(c: Context, channel: String, name: Int, loud: Boolean, id: Int, title: String, text: String, open: Intent, gone: Long = 0) {
    val m = NotificationManagerCompat.from(c)
    if (Build.VERSION.SDK_INT >= 26) m.createNotificationChannel(NotificationChannel(channel, c.getString(name), if (loud) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT))
    val b = NotificationCompat.Builder(c, channel).setSmallIcon(R.drawable.ic_sam).setColor(0xFF6099D3.toInt()).setContentTitle(title).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text)).setAutoCancel(true).setPriority(if (loud) 1 else 0).apply { if (gone > 0) setTimeoutAfter(gone) }
        .setContentIntent(PendingIntent.getActivity(c, id, open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
    try { m.notify(id, b.build()) } catch (e: SecurityException) { /* notifications are off for SAM */ }
}
