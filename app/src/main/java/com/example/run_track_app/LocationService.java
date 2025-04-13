package com.example.run_track_app;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

public class LocationService extends Service {

    public static final String ACTION_UPDATE_NOTIFICATION = "com.example.run_track_app.UPDATE_NOTIFICATION";
    private static final String CHANNEL_ID = "TrackingChannel";
    private static final int NOTIFICATION_ID = 1;

    private BroadcastReceiver updateReceiver;
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override
    public void onCreate() {
        super.onCreate();
        Log.d("LocationService", "Service uruchomiony");

        createNotificationChannel();
        startForeground(NOTIFICATION_ID, getNotification("Oczekiwanie na dokładny sygnał GPS..."));

        IntentFilter filter = new IntentFilter(ACTION_UPDATE_NOTIFICATION);
        updateReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                Log.d("LocationService", "Broadcast odebrany");

                String czas = intent.getStringExtra("czas");
                String dystans = intent.getStringExtra("dystans");

                if (czas != null && dystans != null) {
                    String text = "\uD83D\uDD70️ Czas: " + czas + "\n\uD83D\uDCCF Dystans: " + dystans;
                    updateNotification(text);
                } else {
                    String fallback = intent.getStringExtra("text");
                    if (fallback != null) {
                        updateNotification(fallback);
                    }
                }
            }
        };

        LocalBroadcastManager.getInstance(this).registerReceiver(updateReceiver, filter);
    }

    private void updateNotification(String contentText) {
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Run Tracker")
                .setContentText(contentText)
                .setSmallIcon(R.drawable.ic_run)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        notificationManager.notify(NOTIFICATION_ID, notification);
        Log.d("LocationService", "Aktualizacja powiadomienia: " + contentText);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Tracking Service Channel",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Kanał używany do powiadomień śledzenia trasy.");
            notificationManager.createNotificationChannel(channel);
        }
    }

    private Notification getNotification(String contentText) {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Run Tracker")
                .setContentText(contentText)
                .setSmallIcon(R.drawable.ic_run)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (updateReceiver != null) {
            LocalBroadcastManager.getInstance(this).unregisterReceiver(updateReceiver);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}