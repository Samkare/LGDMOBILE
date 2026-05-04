package com.mansourappdevelopment.androidapp.kidsafe.activities;

import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.dialogfragments.InformationDialogFragment;
import com.mansourappdevelopment.androidapp.kidsafe.dialogfragments.PasswordValidationDialogFragment;
import com.mansourappdevelopment.androidapp.kidsafe.dialogfragments.PermissionExplanationDialogFragment;
import com.mansourappdevelopment.androidapp.kidsafe.interfaces.OnPasswordValidationListener;
import com.mansourappdevelopment.androidapp.kidsafe.interfaces.OnPermissionExplanationListener;
import com.mansourappdevelopment.androidapp.kidsafe.models.Child;
import com.mansourappdevelopment.androidapp.kidsafe.models.DeviceInfo;
import com.mansourappdevelopment.androidapp.kidsafe.models.EnrollmentStatus;
import com.mansourappdevelopment.androidapp.kidsafe.models.Policy;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.AdminReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.services.MainForegroundService;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Constant;
import com.mansourappdevelopment.androidapp.kidsafe.utils.DevicePolicyController;
import com.mansourappdevelopment.androidapp.kidsafe.utils.SharedPrefsUtils;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Validators;

public class ChildSignedInActivity extends AppCompatActivity implements OnPermissionExplanationListener, OnPasswordValidationListener {
	public static final int JOB_ID = 38;
	public static final String CHILD_EMAIL = "childEmail";
	private static final String TAG = "ChildSignedInTAG";
	private FirebaseAuth auth;
	private FirebaseUser user;
	private ImageButton btnBack;
	private ImageButton btnSettings;
	private TextView txtTitle;
	private FrameLayout toolbar;
	private DatabaseReference childPolicyReference;
	private ValueEventListener childPolicyListener;
	private Policy activePolicy;
	private DatabaseReference databaseReference;
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_child_signed_in);
		
		boolean childFirstLaunch = SharedPrefsUtils.getBooleanPreference(this, Constant.CHILD_FIRST_LAUNCH, true);
		if (childFirstLaunch) startActivity(new Intent(this, PermissionsActivity.class));
		else {
			
			auth = FirebaseAuth.getInstance();
			user = auth.getCurrentUser();
			if (user == null) {
				finish();
				return;
			}
			
			String email = user.getEmail();
			databaseReference = FirebaseDatabase.getInstance().getReference("users");
            /*PersistableBundle bundle = new PersistableBundle();
            bundle.putString(CHILD_EMAIL, email);*/
			
			toolbar = findViewById(R.id.toolbar);
			btnBack = findViewById(R.id.btnBack);
			btnBack.setImageDrawable(getResources().getDrawable(R.drawable.ic_home_));
			btnSettings = findViewById(R.id.btnSettings);
			btnSettings.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					startPasswordValidationDialogFragment();
				}
			});
			txtTitle = findViewById(R.id.txtTitle);
			txtTitle.setText(getString(R.string.home));
			enforceEnrollmentCompliance(email);
			
		}
	}

	private void enforceEnrollmentCompliance(final String email) {
		if (!Validators.isInternetAvailable(this)) {
			startInformationDialogFragment(getResources().getString(R.string.you_re_offline_ncheck_your_connection_and_try_again));
			return;
		}
		Query query = FirebaseDatabase.getInstance().getReference("users").child("childs").orderByChild("email").equalTo(email);
		query.addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(DataSnapshot dataSnapshot) {
				syncLocalDeviceState();
				boolean locallyCompliant = isLocationPermissionGranted()
						&& Validators.canDrawOverlays(ChildSignedInActivity.this)
						&& Validators.hasUsageStatsAccess(ChildSignedInActivity.this)
						&& isDeviceAdmin();
				if (!locallyCompliant) {
					SharedPrefsUtils.setBooleanPreference(ChildSignedInActivity.this, Constant.CHILD_FIRST_LAUNCH, true);
					startActivity(new Intent(ChildSignedInActivity.this, PermissionsActivity.class));
					finish();
					return;
				}
				if (dataSnapshot.exists()) {
					DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
					Child child = nodeShot.getValue(Child.class);
					bindRuntimePolicy(nodeShot.getRef().child("policy"));
				}
				startMainForegroundService(email);
			}

			@Override
			public void onCancelled(DatabaseError databaseError) {
				startInformationDialogFragment(getString(R.string.unable_to_validate_enrollment));
			}
		});
	}
	
	private void startMainForegroundService(String email) {
		Intent intent = new Intent(this, MainForegroundService.class);
		intent.putExtra(CHILD_EMAIL, email);
		ContextCompat.startForegroundService(this, intent);
		
		if (!Validators.isLocationOn(this)) startPermissionExplanationDialogFragment();
	}

	@Override
	protected void onResume() {
		super.onResume();
		if (FirebaseAuth.getInstance().getCurrentUser() != null) {
			syncLocalDeviceState();
		}
	}

	private void syncLocalDeviceState() {
		FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
		if (currentUser == null) {
			return;
		}
		long now = System.currentTimeMillis();
		DevicePolicyController controller = new DevicePolicyController(this);
		boolean locationGranted = isLocationPermissionGranted();
		boolean usageGranted = Validators.hasUsageStatsAccess(this);
		boolean overlayGranted = Validators.canDrawOverlays(this);
		boolean adminGranted = isDeviceAdmin();
		boolean ownerEnabled = controller.isDeviceOwner();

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
		status.setNotificationsGranted(hasNotificationAccess());
		status.setHardControlEnabled(controller.hasHardControlSupport());
		status.setBatteryOptimizationIgnored(true);
		status.setCompleted(locationGranted && usageGranted && overlayGranted && adminGranted);

		DatabaseReference childRef = FirebaseDatabase.getInstance().getReference("users").child(Constant.DB_CHILDS).child(currentUser.getUid());
		childRef.child(Constant.DB_DEVICE_INFO).setValue(deviceInfo);
		childRef.child(Constant.DB_ENROLLMENT_STATUS).setValue(status);
		childRef.child("lastSyncAt").setValue(now);
	}

	private boolean isLocationPermissionGranted() {
		return ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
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

	private void bindRuntimePolicy(DatabaseReference policyReference) {
		childPolicyReference = policyReference;
		if (childPolicyListener != null) {
			childPolicyReference.removeEventListener(childPolicyListener);
		}
		childPolicyListener = new ValueEventListener() {
			@Override
			public void onDataChange(DataSnapshot dataSnapshot) {
				activePolicy = dataSnapshot.getValue(Policy.class);
				applyRuntimePolicy();
			}

			@Override
			public void onCancelled(DatabaseError databaseError) {
			}
		};
		childPolicyReference.addValueEventListener(childPolicyListener);
	}

	private void applyRuntimePolicy() {
		boolean kioskEnabled = activePolicy != null && activePolicy.isKioskModeEnabled();
		btnSettings.setVisibility(kioskEnabled ? View.GONE : View.VISIBLE);
		btnBack.setVisibility(kioskEnabled ? View.GONE : View.VISIBLE);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
			DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
			if (devicePolicyManager != null && devicePolicyManager.isLockTaskPermitted(getPackageName())) {
				try {
					if (kioskEnabled) {
						startLockTask();
					} else if (isLockTaskActive()) {
						stopLockTask();
					}
				} catch (Exception ignored) {
				}
			}
		}
	}

	private boolean isLockTaskActive() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
			return false;
		}
		ActivityManager activityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
		if (activityManager == null) {
			return false;
		}
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
			return activityManager.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE;
		}
		return activityManager.isInLockTaskMode();
	}
	
	private void startPermissionExplanationDialogFragment() {
		PermissionExplanationDialogFragment permissionExplanationDialogFragment = new PermissionExplanationDialogFragment();
		Bundle bundle = new Bundle();
		bundle.putInt(Constant.PERMISSION_REQUEST_CODE, Constant.CHILD_LOCATION_PERMISSION_REQUEST_CODE);
		permissionExplanationDialogFragment.setArguments(bundle);
		permissionExplanationDialogFragment.setCancelable(false);
		permissionExplanationDialogFragment.show(getSupportFragmentManager(), Constant.PERMISSION_EXPLANATION_FRAGMENT_TAG);
	}
	
	private void startInformationDialogFragment(String message) {
		InformationDialogFragment informationDialogFragment = new InformationDialogFragment();
		Bundle bundle = new Bundle();
		bundle.putString(Constant.INFORMATION_MESSAGE, message);
		informationDialogFragment.setArguments(bundle);
		informationDialogFragment.setCancelable(false);
		informationDialogFragment.show(getSupportFragmentManager(), Constant.INFORMATION_DIALOG_FRAGMENT_TAG);
	}
	
	private void startPasswordValidationDialogFragment() {
		PasswordValidationDialogFragment passwordValidationDialogFragment = new PasswordValidationDialogFragment();
		passwordValidationDialogFragment.setCancelable(false);
		passwordValidationDialogFragment.show(getSupportFragmentManager(), Constant.PASSWORD_VALIDATION_DIALOG_FRAGMENT_TAG);
	}
	
	@Override
	protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		if (requestCode == Constant.DEVICE_ADMIN_REQUEST_CODE) {
			if (resultCode == RESULT_OK) {
				Log.i(TAG, "onActivityResult: DONE");
			}
		}
	}
	
	@Override
	public void onBackPressed() {
		if (activePolicy != null && activePolicy.isKioskModeEnabled()) {
			return;
		}
		super.onBackPressed();
	}
	
	@Override
	public void onOk(int requestCode) {
		startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
	}
	
	@Override
	public void onCancel(int switchId) {
		Toast.makeText(this, getString(R.string.canceled), Toast.LENGTH_SHORT).show();
		
	}
	
	@Override
	public void onValidationOk() {
		Intent intent = new Intent(ChildSignedInActivity.this, SettingsActivity.class);
		startActivity(intent);
	}

	@Override
	protected void onDestroy() {
		super.onDestroy();
		if (childPolicyReference != null && childPolicyListener != null) {
			childPolicyReference.removeEventListener(childPolicyListener);
		}
	}
	
    /*@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void schedualJob(PersistableBundle bundle) {
        ComponentName componentName = new ComponentName(this, UploadAppsService.class);
        JobInfo jobInfo = new JobInfo.Builder(JOB_ID, componentName)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .setPeriodic(15 * 60 * 1000)
                .setExtras(bundle)
                .build();
        JobScheduler jobScheduler = (JobScheduler) getSystemService(JOB_SCHEDULER_SERVICE);
        int resultCode = jobScheduler.schedule(jobInfo);

        if (resultCode == JobScheduler.RESULT_SUCCESS) {
            //Success
        } else {
            //Failure
        }
    }*/

    /*@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void cancelJob() {
        JobScheduler jobScheduler = (JobScheduler) getSystemService(JOB_SCHEDULER_SERVICE);
        jobScheduler.cancel(JOB_ID);
        //Job cancelled
    }*/
	
	
}
