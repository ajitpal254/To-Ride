package com.example.registration;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/** Booking notifications for lenders. The payment server sends them to Tokens/<uid>. */
public class PushService extends FirebaseMessagingService {
    private static final String CHANNEL = "bookings";

    /** Call once signed in: stores this device's token and creates the channel. */
    static void register(Context context) {
        createChannel(context);
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(PushService::save);
    }

    private static void save(String token) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) FirebaseDatabase.getInstance().getReference("Tokens").child(user.getUid()).setValue(token);
    }

    private static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(
                    CHANNEL, context.getString(R.string.bookings_channel), NotificationManager.IMPORTANCE_DEFAULT));
        }
    }

    @Override
    public void onNewToken(String token) {
        save(token);
    }

    // Only reached while the app is in the foreground; otherwise Android shows the notification itself.
    @Override
    public void onMessageReceived(RemoteMessage message) {
        RemoteMessage.Notification n = message.getNotification();
        if (n == null || (Build.VERSION.SDK_INT >= 33 && ActivityCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)) return;
        createChannel(this);
        PendingIntent open = PendingIntent.getActivity(this, 0,
                getPackageManager().getLaunchIntentForPackage(getPackageName()), PendingIntent.FLAG_IMMUTABLE);
        NotificationManagerCompat.from(this).notify((int) System.currentTimeMillis(),
                new NotificationCompat.Builder(this, CHANNEL)
                        .setSmallIcon(R.drawable.ic_bike_24)
                        .setContentTitle(n.getTitle())
                        .setContentText(n.getBody())
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build());
    }
}
