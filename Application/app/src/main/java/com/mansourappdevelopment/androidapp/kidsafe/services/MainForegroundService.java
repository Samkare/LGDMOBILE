package com.mansourappdevelopment.androidapp.kidsafe.services;

import android.Manifest;
import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Environment;
import android.os.StatFs;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.annotation.SuppressLint;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.activities.BlockedAppActivity;
import com.mansourappdevelopment.androidapp.kidsafe.activities.ChildSignedInActivity;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.AdminReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.AppInstalledReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.AppRemovedReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.PhoneStateReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.ScreenTimeReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.SmsReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.models.App;
import com.mansourappdevelopment.androidapp.kidsafe.models.Child;
import com.mansourappdevelopment.androidapp.kidsafe.models.Contact;
import com.mansourappdevelopment.androidapp.kidsafe.models.DeviceInfo;
import com.mansourappdevelopment.androidapp.kidsafe.models.EnrollmentStatus;
import com.mansourappdevelopment.androidapp.kidsafe.models.Policy;
import com.mansourappdevelopment.androidapp.kidsafe.models.ScreenLock;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Constant;
import com.mansourappdevelopment.androidapp.kidsafe.utils.DevicePolicyController;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Validators;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.mansourappdevelopment.androidapp.kidsafe.NotificationChannelCreator.CHANNEL_ID;

public class MainForegroundService extends Service {
	public static final int NOTIFICATION_ID = 27;
	public static final String TAG = "MainServiceTAG";
	public static final String BLOCKED_APP_NAME_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.services.BLOCKED_APP_NAME_EXTRA";
	// Request location updates no faster than every 10 seconds and 5 metres of movement
	public static final long LOCATION_UPDATE_INTERVAL_MS = 10_000L;
	public static final float LOCATION_UPDATE_DISPLACEMENT_M = 5f;
	private static final long DEVICE_HEARTBEAT_INTERVAL_MS = 60_000L;
	// Single LocationListener shared across getUserLocation() and setFence() to avoid double updates
	private LocationListener sharedLocationListener;
	private LocationManager locationManager;
	private Handler heartbeatHandler;
	private Runnable heartbeatRunnable;
	private boolean receiversRegistered = false;
	private ExecutorService executorService;
	private ArrayList<App> apps;
	private PhoneStateReceiver phoneStateReceiver;
	private SmsReceiver smsReceiver;
	private AppInstalledReceiver appInstalledReceiver;
	private AppRemovedReceiver appRemovedReceiver;
	private ScreenTimeReceiver screenTimeReceiver;
	private String uid;
	private String childEmail;
	private FirebaseDatabase firebaseDatabase = FirebaseDatabase.getInstance();
	private DatabaseReference databaseReference = firebaseDatabase.getReference("users");
	private Policy policy;
	private ValueEventListener commandsListener;
	private DevicePolicyController devicePolicyController;
	private volatile String lastRestrictionPackage = "";
	private volatile long lastRestrictionTimestamp = 0L;
	private volatile long lastLocationHistoryWriteAt = 0L;
	private static final List<String> CAMERA_PACKAGES = Arrays.asList(
			"com.android.camera",
			"com.sec.android.app.camera",
			"com.google.android.GoogleCamera",
			"org.codeaurora.snapcam",
			"com.oppo.camera",
			"com.miui.camera",
			"com.motorola.camera3",
			"com.huawei.camera"
	);
	private static final List<String> PACKAGE_INSTALLER_PACKAGES = Arrays.asList(
			"com.android.packageinstaller",
			"com.google.android.packageinstaller",
			"com.samsung.android.packageinstaller",
			"com.miui.packageinstaller"
	);
	private static final List<String> EXCLUDED_APP_PACKAGES = Arrays.asList(
			"android",
			"com.android.systemui",
			"com.google.android.permissioncontroller",
			"com.android.permissioncontroller"
	);
	
	
	@Override
	public void onCreate() {
		super.onCreate();
		devicePolicyController = new DevicePolicyController(this);
		executorService = Executors.newSingleThreadExecutor();
		heartbeatHandler = new Handler(Looper.getMainLooper());
		ActivityManager activityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
		LockerThread thread = new LockerThread();
		executorService.submit(thread);
		Log.i(TAG, "onCreate: executed");
	}
	
	@Override
	public int onStartCommand(Intent intent, int flags, int startId) {
		//String childEmail = intent.getStringExtra(CHILD_EMAIL);
		//String notificationContent = "Monitoring device";
		
		FirebaseAuth auth = FirebaseAuth.getInstance();
		FirebaseUser user = auth.getCurrentUser();
		if (user == null) {
			stopSelf();
			return START_NOT_STICKY;
		}
		childEmail = user.getEmail();
		uid = user.getUid();
		
		Intent notificationIntent = new Intent(this, ChildSignedInActivity.class);
		int piFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
				? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
				: PendingIntent.FLAG_UPDATE_CURRENT;
		PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, piFlags);

		Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
				.setSmallIcon(R.drawable.ic_kidsafe).setContentIntent(pendingIntent).build();
		
		startForeground(NOTIFICATION_ID, notification);
		
		getUserLocation();
		uploadDeviceState();
		startDeviceHeartbeat();
		getInstalledApplications();
		
		ArrayList<Contact> contacts = getContacts();
		uploadContacts(contacts);

        /*FirebaseDatabase firebaseDatabase = FirebaseDatabase.getInstance();
        databaseReference = firebaseDatabase.getReference("users");*/
		
		Query appsQuery = databaseReference.child("childs").child(uid).child("apps");
		appsQuery.addValueEventListener(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					getApps();
				} else {
					apps = new ArrayList<>();
				}
			}
			
			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			
			}
		});
		
		Query policyQuery = databaseReference.child("childs").child(uid).child("policy");
		policyQuery.addValueEventListener(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				policy = dataSnapshot.getValue(Policy.class);
				applyDevicePolicyRestrictions();
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			}
		});

		Query commandsQuery = databaseReference.child("childs").child(uid).child("commands");
		commandsListener = new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				processPendingCommands(dataSnapshot);
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			}
		};
		commandsQuery.addValueEventListener(commandsListener);
		
		Query locationQuery = databaseReference.child("childs").child(uid).child("location");
		locationQuery.addValueEventListener(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					setFence(dataSnapshot);
				}
			}
			
			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			
			}
		});

        /*Query webFilterQuery = databaseReference.child("childs").child(uid).child("webFilter");
        webFilterQuery.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (dataSnapshot.exists()) {
                    boolean checked = (boolean) dataSnapshot.getValue();
                    if (checked) {
                        Toast.makeText(MainForegroundService.this, "Web Filter Enabled", Toast.LENGTH_SHORT).show();
                        *//*String primaryDNS = "185.228.168.168";
                        String secondaryDNS = "185.228.169.168";
                        changeDNS(primaryDNS, secondaryDNS);
                        String newDNS1 = Settings.System.getString(getContentResolver(), Settings.System.WIFI_STATIC_DNS1);
                        String newDNS2 = Settings.System.getString(getContentResolver(), Settings.System.WIFI_STATIC_DNS2);
                        Log.i(TAG, "onDataChange: new DNS1: " + newDNS1);
                        Log.i(TAG, "onDataChange: new DNS2: " + newDNS2);*//*
                    } else {
                        Toast.makeText(MainForegroundService.this, "Web Filter Disabled", Toast.LENGTH_SHORT).show();
                        *//*String primaryDNS = "0.0.0.0";
                        String secondaryDNS = "0.0.0.0";
                        changeDNS(primaryDNS, secondaryDNS);
                        String newDNS1 = Settings.System.getString(getContentResolver(), Settings.System.WIFI_STATIC_DNS1);
                        String newDNS2 = Settings.System.getString(getContentResolver(), Settings.System.WIFI_STATIC_DNS2);
                        Log.i(TAG, "onDataChange: new DNS1: " + newDNS1);
                        Log.i(TAG, "onDataChange: new DNS2: " + newDNS2);*//*
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {

            }
        });*/
		
		Query screenTimeQuery = databaseReference.child("childs").child(uid).child("screenLock");
		screenTimeQuery.addValueEventListener(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					ScreenLock screenLock = dataSnapshot.getValue(ScreenLock.class);
					Log.i(TAG, "onDataChangeX: hours: " + screenLock.getHours());
					Log.i(TAG, "onDataChangeX: minutes: " + screenLock.getMinutes());
					Log.i(TAG, "onDataChangeX: isLocked: " + screenLock.isLocked());
					
					if (screenLock.isLocked()) {
						screenTimeReceiver = new ScreenTimeReceiver(screenLock);
						IntentFilter screenTimeIntentFilter = new IntentFilter();
						screenTimeIntentFilter.addAction(Intent.ACTION_SCREEN_ON);
						screenTimeIntentFilter.addAction(Intent.ACTION_SCREEN_OFF);
						registerReceiver(screenTimeReceiver, screenTimeIntentFilter);
					} else {
						if (screenTimeReceiver != null) {
							unregisterReceiver(screenTimeReceiver);
						}
					}
				}
			}
			
			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			
			}
		});
		
		// Guard: onStartCommand can be called multiple times (START_STICKY); only register once
		if (!receiversRegistered) {
			phoneStateReceiver = new PhoneStateReceiver(user);
			IntentFilter callIntentFilter = new IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED);
			registerReceiver(phoneStateReceiver, callIntentFilter);

			smsReceiver = new SmsReceiver(user);
			IntentFilter smsIntentFilter = new IntentFilter("android.provider.Telephony.SMS_RECEIVED");
			registerReceiver(smsReceiver, smsIntentFilter);

			appInstalledReceiver = new AppInstalledReceiver(user);
			IntentFilter appInstalledIntentFilter = new IntentFilter();
			appInstalledIntentFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
			appInstalledIntentFilter.addDataScheme("package");
			registerReceiver(appInstalledReceiver, appInstalledIntentFilter);

			appRemovedReceiver = new AppRemovedReceiver(user);
			IntentFilter appRemovedIntentFilter = new IntentFilter();
			appRemovedIntentFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
			appRemovedIntentFilter.addDataScheme("package");
			registerReceiver(appRemovedReceiver, appRemovedIntentFilter);

			receiversRegistered = true;
		}


        /*screenTimeReceiver = new ScreenTimeReceiver(user);
        IntentFilter screenTimeIntentFilter = new IntentFilter();
        screenTimeIntentFilter.addAction(Intent.ACTION_SCREEN_ON);
        screenTimeIntentFilter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screenTimeReceiver, screenTimeIntentFilter);*/
		
		
		return START_STICKY;
	}
	
	@Override
	public void onDestroy() {
		super.onDestroy();
		if (executorService != null) {
			executorService.shutdownNow();
		}
		if (locationManager != null && sharedLocationListener != null) {
			locationManager.removeUpdates(sharedLocationListener);
		}
		if (receiversRegistered) {
			if (phoneStateReceiver != null) {
				unregisterReceiver(phoneStateReceiver);
			}
			if (smsReceiver != null) {
				unregisterReceiver(smsReceiver);
			}
			if (appInstalledReceiver != null) {
				unregisterReceiver(appInstalledReceiver);
			}
			if (appRemovedReceiver != null) {
				unregisterReceiver(appRemovedReceiver);
			}
			if (screenTimeReceiver != null) {
				unregisterReceiver(screenTimeReceiver);
			}
			receiversRegistered = false;
		}
		if (commandsListener != null && uid != null) {
			databaseReference.child("childs").child(uid).child("commands").removeEventListener(commandsListener);
		}
		if (heartbeatHandler != null && heartbeatRunnable != null) {
			heartbeatHandler.removeCallbacks(heartbeatRunnable);
		}
	}
	
	@Override
	public IBinder onBind(Intent intent) {
		return null;
	}
	
	public void getApps() {
		databaseReference.child("childs").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					Child child = dataSnapshot.getValue(Child.class);
					if (child == null) {
						apps = new ArrayList<>();
						return;
					}
					apps = child.getApps();
					Log.i(TAG, "onDataChange: child name: " + child.getName());
				}
			}
			
			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			
			}
		});
	}
	
	private void getUserLocation() {
		if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
				!= PackageManager.PERMISSION_GRANTED) {
			Log.w(TAG, "getUserLocation: location permission not granted");
			return;
		}
		locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
		if (locationManager == null) return;

		// One shared listener so GPS and network updates both flow through the same code path.
		// setFence() also uses this listener instead of registering a second one.
		sharedLocationListener = new LocationListener() {
			@Override
			public void onLocationChanged(Location location) {
				if (location == null) return;
				addUserLocationToDatabase(location, uid);
				checkGeoFence(location);
			}
			@Override public void onStatusChanged(String p, int s, Bundle e) {}
			@Override public void onProviderEnabled(String p) {}
			@Override public void onProviderDisabled(String p) {}
		};

		locationManager.requestLocationUpdates(
				LocationManager.GPS_PROVIDER,
				LOCATION_UPDATE_INTERVAL_MS,
				LOCATION_UPDATE_DISPLACEMENT_M,
				sharedLocationListener);
		locationManager.requestLocationUpdates(
				LocationManager.NETWORK_PROVIDER,
				LOCATION_UPDATE_INTERVAL_MS,
				LOCATION_UPDATE_DISPLACEMENT_M,
				sharedLocationListener);
	}

	// Fence parameters cached here so checkGeoFence() can use them without hitting Firebase each call
	private volatile double fenceCenterLat = 0;
	private volatile double fenceCenterLng = 0;
	private volatile double fenceDiameter = 0;
	private volatile boolean fenceEnabled = false;

	private void checkGeoFence(Location location) {
		if (!fenceEnabled || fenceDiameter <= 0) return;
		float[] distanceInMeters = new float[1];
		Location.distanceBetween(fenceCenterLat, fenceCenterLng,
				location.getLatitude(), location.getLongitude(), distanceInMeters);
		boolean outOfFence = distanceInMeters[0] > fenceDiameter;
		databaseReference.child(Constant.DB_CHILDS).child(uid)
				.child(Constant.DB_LOCATION).child("outOfFence").setValue(outOfFence);
	}
	
	private void addUserLocationToDatabase(Location location, String uid) {
		double latitude = location.getLatitude();
		double longitude = location.getLongitude();
		long now = System.currentTimeMillis();
		HashMap<String, Object> update = new HashMap<>();
		update.put("latitude", latitude);
		update.put("longitude", longitude);
		update.put("lastUpdatedAt", now);
		databaseReference.child("childs").child(uid).child("location").updateChildren(update);
		if ((now - lastLocationHistoryWriteAt) >= 30000L) {
			HashMap<String, Object> historyPoint = new HashMap<>();
			historyPoint.put("latitude", latitude);
			historyPoint.put("longitude", longitude);
			historyPoint.put("capturedAt", now);
			String key = databaseReference.child("childs").child(uid).child("locationHistory").push().getKey();
			if (key != null) {
				databaseReference.child("childs").child(uid).child("locationHistory").child(key).setValue(historyPoint);
				lastLocationHistoryWriteAt = now;
			}
		}
		databaseReference.child("childs").child(uid).child("lastSyncAt").setValue(now);
		databaseReference.child("childs").child(uid).child("deviceInfo").child("lastSyncAt").setValue(now);
	}
	
	private void uploadContacts(ArrayList<Contact> contacts) {
		databaseReference.child("childs").child(uid).child("contacts").setValue(contacts);
		
	}
	
	// Updates the in-memory fence parameters used by checkGeoFence().
	// No new LocationListeners are registered — sharedLocationListener handles all position callbacks.
	private void setFence(DataSnapshot dataSnapshot) {
		com.mansourappdevelopment.androidapp.kidsafe.models.Location childLocation =
				dataSnapshot.getValue(com.mansourappdevelopment.androidapp.kidsafe.models.Location.class);
		if (childLocation == null) return;

		fenceEnabled = childLocation.isGeoFence();
		fenceCenterLat = childLocation.getFenceCenterLatitude();
		fenceCenterLng = childLocation.getFenceCenterLongitude();
		fenceDiameter = childLocation.getFenceDiameter();
		Log.i(TAG, "setFence: enabled=" + fenceEnabled + " radius=" + fenceDiameter);
	}

    /*private void changeDNS(String primaryDNS, String secondaryDNS) {
        Settings.System.putString(getContentResolver(), Settings.System.WIFI_STATIC_DNS1, primaryDNS);  //TODO:: DEPRECATED
        Settings.System.putString(getContentResolver(), Settings.System.WIFI_STATIC_DNS2, secondaryDNS);
    }*/
	
	public ArrayList<Contact> getContacts() {
		ArrayList<Contact> contacts = new ArrayList<>();
		ContentResolver contentResolver = getApplicationContext().getContentResolver();
		Cursor cursor = contentResolver.query(
				ContactsContract.Contacts.CONTENT_URI, null, null, null, null);
		if (cursor == null) return contacts;
		try {
			while (cursor.moveToNext()) {
				String id = cursor.getString(cursor.getColumnIndex(ContactsContract.Contacts._ID));
				int hasPhone = cursor.getInt(
						cursor.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER));
				if (hasPhone <= 0) continue;
				Cursor cursorInfo = contentResolver.query(
						ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
						null,
						ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
						new String[]{id},
						null);
				if (cursorInfo == null) continue;
				try {
					while (cursorInfo.moveToNext()) {
						String contactName = cursor.getString(
								cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME));
						String contactNumber = cursorInfo.getString(
								cursorInfo.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER));
						contacts.add(new Contact(contactName, contactNumber));
					}
				} finally {
					cursorInfo.close();
				}
			}
		} finally {
			cursor.close();
		}
		return contacts;
	}
	
	private void getInstalledApplications(/*ArrayList<App> onlineAppsList*/) {
		if (uid == null || uid.isEmpty()) {
			Log.w(TAG, "getInstalledApplications skipped: uid not ready");
			return;
		}
		PackageManager packageManager = getPackageManager();
		List<ApplicationInfo> applicationInfoList = packageManager.getInstalledApplications(0);
		Collections.sort(applicationInfoList, new ApplicationInfo.DisplayNameComparator(packageManager));
		Iterator<ApplicationInfo> iterator = applicationInfoList.iterator();
		while (iterator.hasNext()) {
			ApplicationInfo applicationInfo = iterator.next();
			if (applicationInfo.packageName == null || isIgnorableForegroundPackage(applicationInfo.packageName)) {
				iterator.remove();
				continue;
			}
			// Skip pure system apps — keep only user-installed apps (social media, games, etc.)
			boolean isSystemApp = (applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
			boolean isUpdatedByUser = (applicationInfo.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
			if (isSystemApp && !isUpdatedByUser) {
				iterator.remove();
			}
		}
		prepareData(applicationInfoList, packageManager/*, onlineAppsList*/);
	}
	
	private void prepareData(List<ApplicationInfo> applicationInfoList, PackageManager packageManager/*, ArrayList<App> onlineAppsList*/) {
		final ArrayList<App> appsList = new ArrayList<>();
		for (ApplicationInfo applicationInfo : applicationInfoList) {
			if (applicationInfo.packageName != null) {
				appsList.add(new App((String) applicationInfo.loadLabel(packageManager), applicationInfo.packageName, false));
			}
		}
		mergeAndUploadApps(appsList);
		
	}

	private void mergeAndUploadApps(final ArrayList<App> localApps) {
		databaseReference.child("childs").child(uid).child("apps").addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				HashMap<String, Boolean> blockedState = new HashMap<>();
				for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
					App app = snapshot.getValue(App.class);
					if (app != null && app.getPackageName() != null) {
						blockedState.put(app.getPackageName(), app.isBlocked());
					}
				}
				for (App app : localApps) {
					Boolean blocked = blockedState.get(app.getPackageName());
					if (blocked != null) {
						app.setBlocked(blocked);
					}
				}
				uploadApps(localApps);
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
				uploadApps(localApps);
			}
		});
	}
	
	private void uploadApps(ArrayList<App> appsList) {
		databaseReference.child("childs").child(uid).child("apps").setValue(appsList);
		Log.i(TAG, "uploadApps: done");
	}

	private void uploadDeviceState() {
		if (uid == null || uid.isEmpty()) {
			return;
		}
		DeviceInfo deviceInfo = buildDeviceInfo();
		EnrollmentStatus enrollmentStatus = buildEnrollmentStatus(deviceInfo.isDeviceAdminEnabled(), deviceInfo.isDeviceOwnerEnabled());
		databaseReference.child("childs").child(uid).child("deviceInfo").setValue(deviceInfo);
		databaseReference.child("childs").child(uid).child("enrollmentStatus").setValue(enrollmentStatus);
		databaseReference.child("childs").child(uid).child("lastSyncAt").setValue(deviceInfo.getLastSyncAt());
		ensureDefaultPolicy();
	}

	private void startDeviceHeartbeat() {
		if (heartbeatHandler == null) {
			return;
		}
		if (heartbeatRunnable != null) {
			heartbeatHandler.removeCallbacks(heartbeatRunnable);
		}
		heartbeatRunnable = new Runnable() {
			@Override
			public void run() {
				uploadDeviceState();
				heartbeatHandler.postDelayed(this, DEVICE_HEARTBEAT_INTERVAL_MS);
			}
		};
		heartbeatHandler.postDelayed(heartbeatRunnable, DEVICE_HEARTBEAT_INTERVAL_MS);
	}

	private void ensureDefaultPolicy() {
		databaseReference.child("childs").child(uid).child("policy").addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (!dataSnapshot.exists()) {
					databaseReference.child("childs").child(uid).child("policy").setValue(new Policy());
				}
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			}
		});
	}

	@SuppressLint("MissingPermission")
	private DeviceInfo buildDeviceInfo() {
		DeviceInfo deviceInfo = new DeviceInfo();
		deviceInfo.setManufacturer(Build.MANUFACTURER);
		deviceInfo.setBrand(Build.BRAND);
		deviceInfo.setModel(Build.MODEL);
		deviceInfo.setAndroidVersion(Build.VERSION.RELEASE);
		deviceInfo.setSdkInt(Build.VERSION.SDK_INT);
		deviceInfo.setBatteryLevel(getBatteryLevel());
		deviceInfo.setCharging(isCharging());
		deviceInfo.setGpsEnabled(Validators.isLocationOn(this));
		deviceInfo.setNetworkConnected(Validators.isInternetAvailable(this));
		deviceInfo.setDeviceAdminEnabled(devicePolicyController.isAdminActive());
		deviceInfo.setDeviceOwnerEnabled(devicePolicyController.isDeviceOwner());
		deviceInfo.setPolicyControlMode(devicePolicyController.getControlMode());
		setStorageInfo(deviceInfo);
		setTelephonyInfo(deviceInfo);
		deviceInfo.setLastSyncAt(System.currentTimeMillis());
		return deviceInfo;
	}

	// Collects IMEI, phone number, and carrier — requires READ_PHONE_STATE (already in manifest)
	@SuppressLint({"MissingPermission", "HardwareIds"})
	private void setTelephonyInfo(DeviceInfo deviceInfo) {
		if (ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
				!= PackageManager.PERMISSION_GRANTED) {
			return;
		}
		try {
			TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
			if (tm == null) return;
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
				deviceInfo.setImei(tm.getImei());
			} else {
				//noinspection deprecation
				deviceInfo.setImei(tm.getDeviceId());
			}
			deviceInfo.setPhoneNumber(tm.getLine1Number());
			deviceInfo.setNetworkOperator(tm.getNetworkOperatorName());
			deviceInfo.setNetworkType(resolveNetworkType(tm.getNetworkType()));
		} catch (Exception e) {
			Log.w(TAG, "setTelephonyInfo failed: " + e.getMessage());
		}
	}

	private String resolveNetworkType(int type) {
		switch (type) {
			case TelephonyManager.NETWORK_TYPE_LTE: return "LTE/4G";
			case TelephonyManager.NETWORK_TYPE_NR: return "5G";
			case TelephonyManager.NETWORK_TYPE_HSDPA:
			case TelephonyManager.NETWORK_TYPE_HSUPA:
			case TelephonyManager.NETWORK_TYPE_HSPA: return "3G";
			case TelephonyManager.NETWORK_TYPE_EDGE:
			case TelephonyManager.NETWORK_TYPE_GPRS: return "2G";
			default: return "Unknown";
		}
	}

	private EnrollmentStatus buildEnrollmentStatus(boolean deviceAdminEnabled, boolean deviceOwnerEnabled) {
		EnrollmentStatus enrollmentStatus = new EnrollmentStatus();
		boolean locationGranted = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
		boolean usageGranted = isUsageStatsPermissionGranted();
		boolean overlayGranted = Validators.canDrawOverlays(this);
		enrollmentStatus.setEnrolled(true);
		enrollmentStatus.setLocationGranted(locationGranted);
		enrollmentStatus.setUsageAccessGranted(usageGranted);
		enrollmentStatus.setOverlayGranted(overlayGranted);
		enrollmentStatus.setDeviceAdminEnabled(deviceAdminEnabled);
		enrollmentStatus.setDeviceOwnerEnabled(deviceOwnerEnabled);
		enrollmentStatus.setBatteryOptimizationIgnored(true);
		enrollmentStatus.setNotificationsGranted(hasNotificationAccess());
		enrollmentStatus.setHardControlEnabled(devicePolicyController.hasHardControlSupport());
		enrollmentStatus.setCompleted(locationGranted && usageGranted && overlayGranted && deviceAdminEnabled);
		return enrollmentStatus;
	}

	private boolean hasNotificationAccess() {
		String packageName = getPackageName();
		String enabledListeners = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
		return enabledListeners != null && enabledListeners.contains(packageName);
	}

	private int getBatteryLevel() {
		IntentFilter intentFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
		Intent batteryStatus = registerReceiver(null, intentFilter);
		if (batteryStatus == null) return -1;
		int level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
		int scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
		if (level < 0 || scale <= 0) return -1;
		return (int) ((level / (float) scale) * 100);
	}

	private boolean isCharging() {
		IntentFilter intentFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
		Intent batteryStatus = registerReceiver(null, intentFilter);
		if (batteryStatus == null) return false;
		int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
		return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
	}

	private boolean isDeviceAdminEnabled() {
		DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
		ComponentName componentName = new ComponentName(this, AdminReceiver.class);
		return devicePolicyManager != null && devicePolicyManager.isAdminActive(componentName);
	}

	private void applyDevicePolicyRestrictions() {
		devicePolicyController.applyPolicy(policy, CAMERA_PACKAGES, PACKAGE_INSTALLER_PACKAGES, getManagedPackageNames());
	}

	private List<String> getManagedPackageNames() {
		ArrayList<String> packageNames = new ArrayList<>();
		if (apps == null) {
			return packageNames;
		}
		for (App app : apps) {
			if (app != null && app.getPackageName() != null) {
				packageNames.add(app.getPackageName());
			}
		}
		return packageNames;
	}

	private void processPendingCommands(DataSnapshot dataSnapshot) {
		for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
			String status = snapshot.child("status").getValue(String.class);
			if (status != null && !Constant.CMD_STATUS_PENDING.equals(status)) {
				continue;
			}
			String action = snapshot.child("action").getValue(String.class);
			executeCommand(snapshot.getRef(), action);
		}
	}

	private void executeCommand(DatabaseReference commandRef, String action) {
		if (action == null || action.isEmpty()) {
			commandRef.child("status").setValue(Constant.CMD_STATUS_FAILED);
			commandRef.child("result").setValue("missing_action");
			commandRef.child("completedAt").setValue(System.currentTimeMillis());
			return;
		}
		commandRef.child("status").setValue(Constant.CMD_STATUS_PROCESSING);
		String result = "ok";
		DatabaseReference policyRef = databaseReference.child(Constant.DB_CHILDS).child(uid).child(Constant.DB_POLICY);
		try {
			if (Constant.CMD_SYNC_NOW.equals(action)) {
				getInstalledApplications();
				uploadDeviceState();
			} else if (Constant.CMD_REFRESH_APPS.equals(action)) {
				getInstalledApplications();
			} else if (Constant.CMD_LOCK_NOW.equals(action)) {
				policyRef.child("deviceLocked").setValue(true);
				policyRef.child("updatedAt").setValue(System.currentTimeMillis());
			} else if (Constant.CMD_UNLOCK_NOW.equals(action)) {
				policyRef.child("deviceLocked").setValue(false);
				policyRef.child("updatedAt").setValue(System.currentTimeMillis());
				databaseReference.child(Constant.DB_CHILDS).child(uid)
						.child(Constant.DB_SCREEN_LOCK).child("locked").setValue(false);
			} else if (Constant.CMD_ENABLE_KIOSK.equals(action)) {
				policyRef.child("kioskModeEnabled").setValue(true);
				policyRef.child("updatedAt").setValue(System.currentTimeMillis());
			} else if (Constant.CMD_DISABLE_KIOSK.equals(action)) {
				policyRef.child("kioskModeEnabled").setValue(false);
				policyRef.child("updatedAt").setValue(System.currentTimeMillis());
			} else {
				result = "unsupported_action";
			}
		} catch (Exception exception) {
			result = exception.getClass().getSimpleName();
		}
		commandRef.child("status").setValue("ok".equals(result) ? Constant.CMD_STATUS_COMPLETED : Constant.CMD_STATUS_FAILED);
		commandRef.child("result").setValue(result);
		commandRef.child("completedAt").setValue(System.currentTimeMillis());
	}

	private void setStorageInfo(DeviceInfo deviceInfo) {
		StatFs statFs = new StatFs(Environment.getDataDirectory().getAbsolutePath());
		long blockSize;
		long totalBlocks;
		long availableBlocks;
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
			blockSize = statFs.getBlockSizeLong();
			totalBlocks = statFs.getBlockCountLong();
			availableBlocks = statFs.getAvailableBlocksLong();
		} else {
			blockSize = statFs.getBlockSize();
			totalBlocks = statFs.getBlockCount();
			availableBlocks = statFs.getAvailableBlocks();
		}
		deviceInfo.setStorageTotalBytes(totalBlocks * blockSize);
		deviceInfo.setStorageFreeBytes(availableBlocks * blockSize);
	}

	private boolean isUsageStatsPermissionGranted() {
		return Validators.hasUsageStatsAccess(this);
	}
	
	public String getTopAppPackageName() {
		String appPackageName = "";
		try {
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
				appPackageName = getLollipopForegroundAppPackageName();
			} else {
				appPackageName = getKitkatForegroundAppPackageName();
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return appPackageName;
	}
	
	@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
	private String getLollipopForegroundAppPackageName() {
		try {
			UsageStatsManager usageStatsManager = (UsageStatsManager) this.getSystemService(USAGE_STATS_SERVICE);
			long endTime = System.currentTimeMillis();
			long startTime = endTime - 60 * 1000;
			UsageEvents usageEvents = usageStatsManager.queryEvents(startTime, endTime);
			UsageEvents.Event event = new UsageEvents.Event();
			long recentTime = 0;
			String recentPkg = "";
			while (usageEvents.hasNextEvent()) {
				usageEvents.getNextEvent(event);
				if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND
						&& event.getTimeStamp() >= recentTime) {
					recentTime = event.getTimeStamp();
					recentPkg = event.getPackageName();
				}
			}
			if (!recentPkg.isEmpty() && !isIgnorableForegroundPackage(recentPkg)) {
				return recentPkg;
			}
			List<UsageStats> foregroundApps = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, endTime - 60 * 1000, endTime);
			if (foregroundApps.size() == 0) {
				Log.i(TAG, "getLollipopForegroundAppPackageName: queryUsageSize: empty");
			}
			long fallbackRecentTime = 0;
			String fallbackRecentPkg = "";
			for (UsageStats stats : foregroundApps) {
				if (stats.getLastTimeUsed() > fallbackRecentTime && !isIgnorableForegroundPackage(stats.getPackageName())) {
					fallbackRecentTime = stats.getLastTimeUsed();
					fallbackRecentPkg = stats.getPackageName();
				}
			}
			return fallbackRecentPkg;
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		
		return "";
	}
	
	private String getKitkatForegroundAppPackageName() {
		ActivityManager activityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
		List<ActivityManager.RunningAppProcessInfo> tasks = activityManager.getRunningAppProcesses();
		return tasks != null && !tasks.isEmpty() ? tasks.get(0).processName : "";
	}
	
	class LockerThread implements Runnable {

		@Override
		public void run() {
			while (!Thread.currentThread().isInterrupted()) {
				String foregroundAppPackageName = getTopAppPackageName();
				if (shouldLockDevice(foregroundAppPackageName)) {
					showRestrictionScreen("device_locked", getString(R.string.app_name), getString(R.string.device_locked_by_parent));
				}
				if (shouldBlockSettings(foregroundAppPackageName)) {
					showRestrictionScreen("settings_block", "Settings", getString(R.string.settings_blocked_by_parent));
				}
				if (shouldBlockPlayStore(foregroundAppPackageName)) {
					showRestrictionScreen("play_store_block", getString(R.string.play_store_title), getString(R.string.play_store_blocked_by_parent));
				}
				if (shouldBlockCamera(foregroundAppPackageName)) {
					showRestrictionScreen("camera_block", getString(R.string.camera_title), getString(R.string.camera_blocked_by_parent));
				}
				if (shouldBlockPackageInstaller(foregroundAppPackageName)) {
					showRestrictionScreen("installer_block", getString(R.string.installs_title), getString(R.string.installs_blocked_by_parent));
				}
				if (apps != null) {
					Log.i(TAG, "run: foreground app: " + foregroundAppPackageName);
					if (isManagedAppBlocked(foregroundAppPackageName)) {
						showRestrictionScreen(
								foregroundAppPackageName,
								getBlockedAppTitle(foregroundAppPackageName),
								getString(R.string.this_app_is_blocked_by_your_parents)
						);
					}
				}
				try {
					Thread.sleep(500);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
		}
	}

	private boolean shouldLockDevice(String foregroundAppPackageName) {
		return policy != null
				&& policy.isDeviceLocked()
				&& foregroundAppPackageName != null
				&& !foregroundAppPackageName.equals(getPackageName());
	}

	private static final List<String> SETTINGS_PACKAGES = Arrays.asList(
			"com.android.settings",
			"com.samsung.android.settings",
			"com.miui.settings",
			"com.oneplus.settings",
			"com.oppo.settings",
			"com.huawei.systemmanager"
	);

	private boolean shouldBlockSettings(String foregroundAppPackageName) {
		return policy != null
				&& policy.isBlockedSettings()
				&& foregroundAppPackageName != null
				&& SETTINGS_PACKAGES.contains(foregroundAppPackageName);
	}

	private boolean shouldBlockPlayStore(String foregroundAppPackageName) {
		return policy != null
				&& policy.isBlockedPlayStore()
				&& foregroundAppPackageName != null
				&& (foregroundAppPackageName.equals("com.android.vending")
				|| foregroundAppPackageName.contains("vending"));
	}

	private boolean shouldBlockCamera(String foregroundAppPackageName) {
		return policy != null
				&& policy.isBlockedCamera()
				&& foregroundAppPackageName != null
				&& CAMERA_PACKAGES.contains(foregroundAppPackageName);
	}

	private boolean shouldBlockPackageInstaller(String foregroundAppPackageName) {
		return policy != null
				&& policy.isBlockedPackageInstaller()
				&& foregroundAppPackageName != null
				&& PACKAGE_INSTALLER_PACKAGES.contains(foregroundAppPackageName);
	}

	private boolean isManagedAppBlocked(String foregroundAppPackageName) {
		if (foregroundAppPackageName == null || foregroundAppPackageName.isEmpty()) {
			return false;
		}
		if (isIgnorableForegroundPackage(foregroundAppPackageName)) {
			return false;
		}
		if (policy != null && policy.isAllowOnlyListedApps()) {
			List<String> allowedPackages = policy.getAllowedAppPackages();
			return allowedPackages == null || !allowedPackages.contains(foregroundAppPackageName);
		}
		if (policy != null && policy.getBlockedAppPackages() != null && policy.getBlockedAppPackages().contains(foregroundAppPackageName)) {
			return true;
		}
		if (apps == null) {
			return false;
		}
		for (App app : apps) {
			if (app != null
					&& foregroundAppPackageName.equals(app.getPackageName())
					&& app.isBlocked()) {
				return true;
			}
		}
		return false;
	}

	private boolean isIgnorableForegroundPackage(String packageName) {
		return packageName == null
				|| packageName.isEmpty()
				|| packageName.equals(getPackageName())
				|| EXCLUDED_APP_PACKAGES.contains(packageName)
				|| packageName.contains("launcher")
				|| packageName.contains("systemui")
				|| packageName.contains("permissioncontroller");
	}

	private String getBlockedAppTitle(String foregroundAppPackageName) {
		if (apps != null) {
			for (App app : apps) {
				if (app != null
						&& foregroundAppPackageName.equals(app.getPackageName())
						&& app.getAppName() != null
						&& !app.getAppName().isEmpty()) {
					return app.getAppName();
				}
			}
		}
		return foregroundAppPackageName;
	}

	private void showRestrictionScreen(String restrictionKey, String title, String message) {
		long now = System.currentTimeMillis();
		if (restrictionKey.equals(lastRestrictionPackage) && (now - lastRestrictionTimestamp) < 1500) {
			return;
		}
		lastRestrictionPackage = restrictionKey;
		lastRestrictionTimestamp = now;
		Intent homeIntent = new Intent(Intent.ACTION_MAIN);
		homeIntent.addCategory(Intent.CATEGORY_HOME);
		homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		startActivity(homeIntent);
		Intent intent = new Intent(MainForegroundService.this, BlockedAppActivity.class);
		intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
				| Intent.FLAG_ACTIVITY_CLEAR_TOP
				| Intent.FLAG_ACTIVITY_SINGLE_TOP
				| Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
		intent.putExtra(BLOCKED_APP_NAME_EXTRA, title);
		intent.putExtra(BlockedAppActivity.BLOCK_REASON_EXTRA, message);
		startActivity(intent);
	}
}
