package com.mansourappdevelopment.androidapp.kidsafe.broadcasts;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.telephony.TelephonyManager;
import android.util.Log;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.models.Call;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Constant;
import com.mansourappdevelopment.androidapp.kidsafe.utils.DateUtils;

public class PhoneStateReceiver extends BroadcastReceiver {
	public static final String TAG = "PhoneStateReceiver";
	private DatabaseReference databaseReference;
	private FirebaseDatabase firebaseDatabase;
	private FirebaseUser user;
	//private HashMap<String, Object> calls;
	private Context context;
	private double startCallTime;
	private double endCallTime;
	private Call call;
	
	public PhoneStateReceiver(FirebaseUser user) {
		this.user = user;
		//this.calls = new HashMap<>();
		//call = new Call(null, null, null, null, null);
		firebaseDatabase = FirebaseDatabase.getInstance();
		databaseReference = firebaseDatabase.getReference("users");
		
	}
	
	@Override
	public void onReceive(Context context, Intent intent) {
		this.context = context;
		if (intent.getAction() == null || !intent.getAction().equals(TelephonyManager.ACTION_PHONE_STATE_CHANGED)) {
			return;
		}

		String phoneState = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
		if (phoneState == null) return;

		Log.i(TAG, "onReceive: phoneState: " + phoneState);
		String uid = user.getUid();

		// EXTRA_INCOMING_NUMBER is only set for RINGING; null for outgoing/idle states
		String phoneNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
		String callTime = DateUtils.getCurrentDateString();

		if (phoneState.equals(TelephonyManager.EXTRA_STATE_RINGING)) {
			startCallTime = System.currentTimeMillis();
			String contactName = getContactName(phoneNumber);
			call = new Call(Constant.INCOMING_CALL, phoneNumber, contactName, callTime, null);

		} else if (phoneState.equals(TelephonyManager.EXTRA_STATE_OFFHOOK)) {
			startCallTime = System.currentTimeMillis();
			// phoneNumber is null for outgoing calls in this state — store as unknown
			String safeNumber = (phoneNumber != null) ? phoneNumber : "";
			String contactName = safeNumber.isEmpty() ? Constant.UNKNOWN_NUMBER : getContactName(safeNumber);
			call = new Call(Constant.OUTGOING_CALL, safeNumber, contactName, callTime, null);

		} else if (phoneState.equals(TelephonyManager.EXTRA_STATE_IDLE)) {
			// Guard: IDLE can fire on boot before any call event sets `call`
			if (call == null) return;
			endCallTime = System.currentTimeMillis();
			double callDuration = (endCallTime - startCallTime) / 1000;
			call.setCallDurationInSeconds(String.valueOf(callDuration));
			databaseReference.child("childs").child(uid).child("calls").push().setValue(call);
			call = null;
		}
	}
	
	private String getContactName(String phoneNumber) {
		if (phoneNumber == null || phoneNumber.isEmpty()) {
			return Constant.UNKNOWN_NUMBER;
		}
		Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(phoneNumber));
		String[] projection = new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME};
		String contactName = Constant.UNKNOWN_NUMBER;
		Cursor cursor = context.getContentResolver().query(uri, projection, null, null, null);
		if (cursor != null) {
			if (cursor.moveToFirst()) {
				contactName = cursor.getString(0);
			}
			cursor.close();
		}
		return contactName;
	}
}
