package com.mansourappdevelopment.androidapp.kidsafe.activities;

import android.content.Intent;
import android.os.Bundle;
import android.content.Context;
import android.Manifest;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.fragments.LocationPermissionsFragment;
import com.mansourappdevelopment.androidapp.kidsafe.fragments.PermissionsMainFragment;
import com.mansourappdevelopment.androidapp.kidsafe.fragments.PhoneCallsPermissionsFragment;
import com.mansourappdevelopment.androidapp.kidsafe.fragments.SMSPermissionsFragment;
import com.mansourappdevelopment.androidapp.kidsafe.fragments.SettingsPermissionsFragment;
import com.mansourappdevelopment.androidapp.kidsafe.interfaces.OnFragmentChangeListener;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.AdminReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.models.DeviceInfo;
import com.mansourappdevelopment.androidapp.kidsafe.models.EnrollmentStatus;
import com.mansourappdevelopment.androidapp.kidsafe.utils.DevicePolicyController;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Constant;
import com.mansourappdevelopment.androidapp.kidsafe.utils.SharedPrefsUtils;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Validators;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

public class PermissionsActivity extends AppCompatActivity implements OnFragmentChangeListener {
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_permissions);
		
		getSupportFragmentManager().beginTransaction().replace(R.id.permissionFragmentContainer, new PermissionsMainFragment()).commit();
		
		
	}
	
	@Override
	public void onFragmentChange(int id) {
		Fragment selectedFragment = null;
		switch (id) {
			case Constant.PERMISSIONS_MAIN_FRAGMENT:
				selectedFragment = new PermissionsMainFragment();
				break;
			case Constant.PERMISSIONS_SMS_FRAGMENT:
				selectedFragment = new SMSPermissionsFragment();
				break;
			case Constant.PERMISSIONS_PHONE_CALLS_FRAGMENT:
				selectedFragment = new PhoneCallsPermissionsFragment();
				break;
			case Constant.PERMISSIONS_LOCATION_FRAGMENT:
				selectedFragment = new LocationPermissionsFragment();
				break;
			case Constant.PERMISSIONS_SETTINGS_FRAGMENT:
				selectedFragment = new SettingsPermissionsFragment();
				break;
			case Constant.PERMISSIONS_FRAGMENTS_FINISH:
				SharedPrefsUtils.setBooleanPreference(this, Constant.CHILD_FIRST_LAUNCH, false);
				syncEnrollmentStatus();
				Intent intent = new Intent(this, ChildSignedInActivity.class);
				intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
				startActivity(intent);
				finish();
				break;
		}
		
		if (selectedFragment != null)
			getSupportFragmentManager().beginTransaction().replace(R.id.permissionFragmentContainer, selectedFragment).commit();
		
	}
	
	@Override
	public void onBackPressed() {
		//NO going back to childSignedIn activity
	}
	
	@Override
	public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
	}

	private void syncEnrollmentStatus() {
		FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
		if (user == null) {
			return;
		}
		long now = System.currentTimeMillis();
		DevicePolicyController controller = new DevicePolicyController(this);
		boolean locationGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
		boolean usageGranted = Validators.hasUsageStatsAccess(this);
		boolean overlayGranted = Validators.canDrawOverlays(this);
		boolean adminGranted = isDeviceAdmin();
		boolean ownerEnabled = controller.isDeviceOwner();
		boolean notificationAccess = hasNotificationAccess();

		DeviceInfo deviceInfo = new DeviceInfo();
		deviceInfo.setManufacturer(Build.MANUFACTURER);
		deviceInfo.setBrand(Build.BRAND);
		deviceInfo.setModel(Build.MODEL);
		deviceInfo.setAndroidVersion(Build.VERSION.RELEASE);
		deviceInfo.setSdkInt(Build.VERSION.SDK_INT);
		deviceInfo.setGpsEnabled(Validators.isLocationOn(this));
		deviceInfo.setNetworkConnected(Validators.isInternetAvailable(this));
		deviceInfo.setDeviceAdminEnabled(adminGranted);
		deviceInfo.setDeviceOwnerEnabled(ownerEnabled);
		deviceInfo.setPolicyControlMode(controller.getControlMode());
		deviceInfo.setLastSyncAt(now);

		EnrollmentStatus status = new EnrollmentStatus();
		status.setEnrolled(true);
		status.setLocationGranted(locationGranted);
		status.setUsageAccessGranted(usageGranted);
		status.setOverlayGranted(overlayGranted);
		status.setDeviceAdminEnabled(adminGranted);
		status.setDeviceOwnerEnabled(ownerEnabled);
		status.setNotificationsGranted(notificationAccess);
		status.setHardControlEnabled(controller.hasHardControlSupport());
		status.setBatteryOptimizationIgnored(true);
		status.setCompleted(locationGranted && usageGranted && overlayGranted && adminGranted);

		DatabaseReference childRef = FirebaseDatabase.getInstance().getReference("users").child(Constant.DB_CHILDS).child(user.getUid());
		childRef.child(Constant.DB_DEVICE_INFO).setValue(deviceInfo);
		childRef.child(Constant.DB_ENROLLMENT_STATUS).setValue(status);
		childRef.child("lastSyncAt").setValue(now);
	}

	private boolean isDeviceAdmin() {
		DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
		ComponentName componentName = new ComponentName(this, AdminReceiver.class);
		return devicePolicyManager != null && devicePolicyManager.isAdminActive(componentName);
	}

	private boolean hasNotificationAccess() {
		String enabledListeners = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
		return enabledListeners != null && enabledListeners.contains(getPackageName());
	}
}
