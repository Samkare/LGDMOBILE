package com.mansourappdevelopment.androidapp.kidsafe.services;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;

public class NotificationCaptureService extends NotificationListenerService {
	@Override
	public void onNotificationPosted(StatusBarNotification sbn) {
		super.onNotificationPosted(sbn);
		FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
		if (user == null || sbn == null || sbn.getNotification() == null) {
			return;
		}
		CharSequence title = sbn.getNotification().extras.getCharSequence("android.title");
		CharSequence text = sbn.getNotification().extras.getCharSequence("android.text");
		if (TextUtils.isEmpty(title) && TextUtils.isEmpty(text)) {
			return;
		}
		DatabaseReference baseRef = FirebaseDatabase.getInstance().getReference("users");
		String key = baseRef.child("childs").child(user.getUid()).child("notifications").push().getKey();
		if (key == null) {
			return;
		}
		HashMap<String, Object> payload = new HashMap<>();
		payload.put("packageName", sbn.getPackageName());
		payload.put("title", title != null ? title.toString() : "");
		payload.put("text", text != null ? text.toString() : "");
		payload.put("postedAt", System.currentTimeMillis());
		baseRef.child("childs").child(user.getUid()).child("notifications").child(key).setValue(payload);
		baseRef.child("childs").child(user.getUid()).child("lastSyncAt").setValue(System.currentTimeMillis());
	}
}
