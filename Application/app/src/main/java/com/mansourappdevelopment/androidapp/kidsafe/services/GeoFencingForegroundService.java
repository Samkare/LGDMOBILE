package com.mansourappdevelopment.androidapp.kidsafe.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.activities.ParentSignedInActivity;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Constant;

import static com.mansourappdevelopment.androidapp.kidsafe.NotificationChannelCreator.CHANNEL_ID;

public class GeoFencingForegroundService extends Service {
    private static final String TAG = "GeoFencingTAG";
    private static final String ALERT_CHANNEL_ID = "geo_fence_alerts";
    private static final int ALERT_NOTIFICATION_ID = 923;

    private DatabaseReference databaseReference;
    private String lastChildEmail = null;
    // Track the last outOfFence state so we only fire a notification on the transition
    private boolean wasOutOfFence = false;

    @Override
    public void onCreate() {
        super.onCreate();
        databaseReference = FirebaseDatabase.getInstance().getReference("users");
        createAlertNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final String childEmail = intent.getStringExtra(Constant.CHILD_EMAIL_EXTRA);
        final String childName = intent.getStringExtra(Constant.CHILD_NAME_EXTRA);
        if (childEmail != null) lastChildEmail = childEmail;

        if (intent.getAction() != null
                && intent.getAction().equals(Constant.ACTION_STOP_GEO_FENCING_SERVICE)) {
            closeFencingService();
            return START_REDELIVER_INTENT;
        }

        String notificationContent = getString(R.string.app_name) + " — GeoFencing: " + childName;

        Intent tapIntent = new Intent(this, ParentSignedInActivity.class);
        int flags31 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent tapPending = PendingIntent.getActivity(this, 0, tapIntent, flags31);

        Intent stopIntent = new Intent(this, GeoFencingForegroundService.class);
        stopIntent.setAction(Constant.ACTION_STOP_GEO_FENCING_SERVICE);
        PendingIntent stopPending = PendingIntent.getService(
                this, Constant.GEO_FENCING_SERVICE_REQUEST_CODE, stopIntent,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_CANCEL_CURRENT
                        : PendingIntent.FLAG_CANCEL_CURRENT);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(notificationContent)
                .setSmallIcon(R.drawable.ic_kidsafe)
                .addAction(R.drawable.ic_cancel, getString(R.string.stop), stopPending)
                .setContentIntent(tapPending)
                .build();

        startForeground(Constant.GEO_FENCING_NOTIFICATION_ID, notification);
        Log.i(TAG, "GeoFencing service started for: " + childEmail);

        if (childEmail != null) {
            startMonitoringFence(childEmail, childName);
        }

        return START_REDELIVER_INTENT;
    }

    private void startMonitoringFence(String childEmail, String childName) {
        Query query = databaseReference.child(Constant.DB_CHILDS)
                .orderByChild("email").equalTo(childEmail);
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (!dataSnapshot.exists()) return;
                DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
                String childUID = nodeShot.getKey();
                listenToFenceStatus(childUID, childName);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Failed to find child: " + error.getMessage());
            }
        });
    }

    private void listenToFenceStatus(String childUID, String childName) {
        databaseReference.child(Constant.DB_CHILDS).child(childUID)
                .child(Constant.DB_LOCATION).child("outOfFence")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!snapshot.exists()) return;
                        Boolean outOfFence = snapshot.getValue(Boolean.class);
                        if (outOfFence == null) return;

                        // Only fire an alert on the ENTERING-breach transition
                        if (outOfFence && !wasOutOfFence) {
                            sendBreachAlert(childName);
                            logGeoFenceEvent(childUID, true);
                        } else if (!outOfFence && wasOutOfFence) {
                            // Child returned inside fence — cancel the alert notification
                            cancelBreachAlert();
                            logGeoFenceEvent(childUID, false);
                        }
                        wasOutOfFence = outOfFence;
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Log.e(TAG, "Fence listener cancelled: " + error.getMessage());
                    }
                });
    }

    // Fires a high-priority notification to the parent that persists until dismissed
    private void sendBreachAlert(String childName) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Intent tapIntent = new Intent(this, ParentSignedInActivity.class);
        tapIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent pi = PendingIntent.getActivity(this, ALERT_NOTIFICATION_ID, tapIntent, piFlags);

        Notification alert = new NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
                .setContentTitle(getString(R.string.app_name) + " — Geo-fence breach!")
                .setContentText(childName + " has left the designated safe zone.")
                .setSmallIcon(R.drawable.ic_kidsafe)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(false)
                .setOngoing(true)
                .setContentIntent(pi)
                .build();

        nm.notify(ALERT_NOTIFICATION_ID, alert);
        Log.i(TAG, "Geo-fence breach alert fired for: " + childName);
    }

    private void cancelBreachAlert() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ALERT_NOTIFICATION_ID);
    }

    // Writes a timestamped log entry to Firebase so the admin can see breach history
    private void logGeoFenceEvent(String childUID, boolean breached) {
        DatabaseReference logRef = databaseReference.child(Constant.DB_CHILDS)
                .child(childUID).child("geoFenceEvents").push();
        logRef.child("breached").setValue(breached);
        logRef.child("timestamp").setValue(System.currentTimeMillis());
    }

    private void closeFencingService() {
        cancelBreachAlert();
        if (lastChildEmail != null) {
            Query query = databaseReference.child(Constant.DB_CHILDS)
                    .orderByChild("email").equalTo(lastChildEmail);
            query.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                    if (dataSnapshot.exists()) {
                        DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
                        String childUID = nodeShot.getKey();
                        databaseReference.child(Constant.DB_CHILDS).child(childUID)
                                .child(Constant.DB_LOCATION).child("outOfFence").setValue(false);
                        databaseReference.child(Constant.DB_CHILDS).child(childUID)
                                .child(Constant.DB_LOCATION).child("geoFence").setValue(false);
                    }
                    stopSelf();
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    stopSelf();
                }
            });
        } else {
            stopSelf();
        }
    }

    private void createAlertNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    ALERT_CHANNEL_ID,
                    "Geo-fence Alerts",
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Alerts when a child leaves the defined safe zone");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        cancelBreachAlert();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
