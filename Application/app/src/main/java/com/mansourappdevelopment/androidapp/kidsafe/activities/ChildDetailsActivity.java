package com.mansourappdevelopment.androidapp.kidsafe.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.fragments.AppsFragment;
import com.mansourappdevelopment.androidapp.kidsafe.fragments.LocationFragment;
import com.mansourappdevelopment.androidapp.kidsafe.models.App;
import com.mansourappdevelopment.androidapp.kidsafe.models.Child;
import com.mansourappdevelopment.androidapp.kidsafe.models.DeviceInfo;
import com.mansourappdevelopment.androidapp.kidsafe.models.EnrollmentStatus;
import com.mansourappdevelopment.androidapp.kidsafe.models.Policy;
import com.mansourappdevelopment.androidapp.kidsafe.models.ScreenLock;

import java.util.ArrayList;
import java.util.HashMap;

import static com.mansourappdevelopment.androidapp.kidsafe.activities.ParentSignedInActivity.APPS_EXTRA;
import static com.mansourappdevelopment.androidapp.kidsafe.activities.ParentSignedInActivity.CHILD_EMAIL_EXTRA;
import static com.mansourappdevelopment.androidapp.kidsafe.activities.ParentSignedInActivity.CHILD_NAME_EXTRA;

public class ChildDetailsActivity extends AppCompatActivity {
	private static final String TAG = "ChildDetailsTAG";
	private static final long CONNECTED_WINDOW_MS = 2L * 60L * 1000L;
	private ArrayList<App> apps;
	private String childEmail;
	private ImageButton btnBack;
	private ImageButton btnSettings;
	private TextView txtTitle;
	private Switch switchPolicyLockDevice;
	private Switch switchPolicyBlockSettings;
	private Switch switchPolicyBlockPlayStore;
	private Switch switchPolicyBlockCamera;
	private Switch switchPolicyBlockInstalls;
	private Switch switchPolicyKioskMode;
	private Switch switchPolicyDisableStatusBar;
	private Switch switchPolicyDisableKeyguard;
	private EditText txtPolicyScreenTimeMinutes;
	private Button btnApplyScreenTime;
	private Spinner spinnerChildDevices;
	private TextView txtSelectedDeviceSummary;
	private TextView txtSelectedEnrollmentStatus;
	private DatabaseReference databaseReference;
	private String childUid;
	private String childName;
	private ValueEventListener policyListener;
	private Query policyQuery;
	private BottomNavigationView bottomNav;
	private final ArrayList<Child> availableChildren = new ArrayList<>();
	private boolean bindingDeviceSpinner;
	
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_child_details);
		databaseReference = FirebaseDatabase.getInstance().getReference("users");
		
		btnBack = findViewById(R.id.btnBack);
		btnBack.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				onBackPressed();
			}
		});
		btnSettings = findViewById(R.id.btnSettings);
		btnSettings.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				Intent intent = new Intent(ChildDetailsActivity.this, SettingsActivity.class);
				startActivity(intent);
			}
		});
		txtTitle = findViewById(R.id.txtTitle);
		switchPolicyLockDevice = findViewById(R.id.switchPolicyLockDevice);
		switchPolicyBlockSettings = findViewById(R.id.switchPolicyBlockSettings);
		switchPolicyBlockPlayStore = findViewById(R.id.switchPolicyBlockPlayStore);
		switchPolicyBlockCamera = findViewById(R.id.switchPolicyBlockCamera);
		switchPolicyBlockInstalls = findViewById(R.id.switchPolicyBlockInstalls);
		switchPolicyKioskMode = findViewById(R.id.switchPolicyKioskMode);
		switchPolicyDisableStatusBar = findViewById(R.id.switchPolicyDisableStatusBar);
		switchPolicyDisableKeyguard = findViewById(R.id.switchPolicyDisableKeyguard);
		txtPolicyScreenTimeMinutes = findViewById(R.id.txtPolicyScreenTimeMinutes);
		btnApplyScreenTime = findViewById(R.id.btnApplyScreenTime);
		spinnerChildDevices = findViewById(R.id.spinnerChildDevices);
		txtSelectedDeviceSummary = findViewById(R.id.txtSelectedDeviceSummary);
		txtSelectedEnrollmentStatus = findViewById(R.id.txtSelectedEnrollmentStatus);
		
		Intent intent = getIntent();
		childName = intent.getStringExtra(CHILD_NAME_EXTRA);
		childEmail = intent.getStringExtra(CHILD_EMAIL_EXTRA);
		apps = intent.getParcelableArrayListExtra(APPS_EXTRA);
        /*for (App app : apps) {
            Log.i(TAG, "onItemClick: appName: " + app.getAppName() + " " + "packageName" + app.getPackageName());

        }*/
		
		//setTitle(childName + "'s device");
		String title = childName + getString(R.string.upper_dot_s) + " " + getString(R.string.device);
		txtTitle.setText(title);
		bindPolicySwitches();
		loadPolicy();
		loadDeviceSelector();
		
		getSupportFragmentManager().beginTransaction().replace(R.id.fragmentContainer, new AppsFragment()).commit();
		
		bottomNav = findViewById(R.id.bottomNav);
		bottomNav.setOnNavigationItemSelectedListener(new BottomNavigationView.OnNavigationItemSelectedListener() {
			@Override
			public boolean onNavigationItemSelected(@NonNull MenuItem menuItem) {
				return showSelectedFragment(menuItem.getItemId());
			}
		});
	}

	public String getSelectedChildEmail() {
		return childEmail;
	}

	public String getSelectedChildName() {
		return childName;
	}

	private void loadDeviceSelector() {
		if (FirebaseAuth.getInstance().getCurrentUser() == null) {
			return;
		}
		Query query = databaseReference.child("childs")
				.orderByChild("parentUid")
				.equalTo(FirebaseAuth.getInstance().getCurrentUser().getUid());
		query.addValueEventListener(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				availableChildren.clear();
				ArrayList<String> labels = new ArrayList<>();
				int selectedIndex = 0;
				for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
					Child child = snapshot.getValue(Child.class);
					if (child == null || child.isAppDeleted()) {
						continue;
					}
					availableChildren.add(child);
					String label = child.getName() != null && !child.getName().isEmpty()
							? child.getName() + " - " + child.getEmail()
							: child.getEmail();
					labels.add(label);
					if (childEmail != null && childEmail.equals(child.getEmail())) {
						selectedIndex = labels.size() - 1;
					}
				}
				ArrayAdapter<String> adapter = new ArrayAdapter<>(ChildDetailsActivity.this, android.R.layout.simple_spinner_item, labels);
				adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
				bindingDeviceSpinner = true;
				spinnerChildDevices.setAdapter(adapter);
				if (!labels.isEmpty()) {
					spinnerChildDevices.setSelection(selectedIndex, false);
				}
				bindingDeviceSpinner = false;
				spinnerChildDevices.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
					@Override
					public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
						if (bindingDeviceSpinner || position < 0 || position >= availableChildren.size()) {
							return;
						}
						selectChild(availableChildren.get(position));
					}

					@Override
					public void onNothingSelected(AdapterView<?> parent) {
					}
				});
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			}
		});
	}

	private void selectChild(Child child) {
		if (child == null || child.getEmail() == null || child.getEmail().equals(childEmail)) {
			return;
		}
		childEmail = child.getEmail();
		childName = child.getName();
		apps = child.getApps();
		txtTitle.setText(childName + getString(R.string.upper_dot_s) + " " + getString(R.string.device));
		loadPolicy();
		int selectedId = bottomNav != null ? bottomNav.getSelectedItemId() : R.id.navApps;
		showSelectedFragment(selectedId);
	}

	private boolean showSelectedFragment(int itemId) {
		Fragment selectedFragment = null;
		if (itemId == R.id.navApps) {
			selectedFragment = new AppsFragment();
		} else if (itemId == R.id.navLocation) {
			selectedFragment = new LocationFragment();
		}
		if (selectedFragment != null) {
			getSupportFragmentManager().beginTransaction().replace(R.id.fragmentContainer, selectedFragment).commit();
			return true;
		}
		return false;
	}

	private void bindPolicySwitches() {
		switchPolicyLockDevice.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (buttonView.isPressed()) {
					updatePolicyValue("deviceLocked", isChecked);
				}
			}
		});
		switchPolicyBlockSettings.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (buttonView.isPressed()) {
					updatePolicyValue("blockedSettings", isChecked);
				}
			}
		});
		switchPolicyBlockPlayStore.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (buttonView.isPressed()) {
					updatePolicyValue("blockedPlayStore", isChecked);
				}
			}
		});
		switchPolicyBlockCamera.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (buttonView.isPressed()) {
					updatePolicyValue("blockedCamera", isChecked);
				}
			}
		});
		switchPolicyBlockInstalls.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (buttonView.isPressed()) {
					updatePolicyValue("blockedPackageInstaller", isChecked);
				}
			}
		});
		switchPolicyKioskMode.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (buttonView.isPressed()) {
					updatePolicyValue("kioskModeEnabled", isChecked);
				}
			}
		});
		switchPolicyDisableStatusBar.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (buttonView.isPressed()) {
					updatePolicyValue("statusBarDisabled", isChecked);
				}
			}
		});
		switchPolicyDisableKeyguard.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (buttonView.isPressed()) {
					updatePolicyValue("keyguardDisabled", isChecked);
				}
			}
		});
		btnApplyScreenTime.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				applyScreenTimePolicy();
			}
		});
	}

	private void loadPolicy() {
		if (policyQuery != null && policyListener != null) {
			policyQuery.removeEventListener(policyListener);
		}
		policyQuery = databaseReference.child("childs").orderByChild("email").equalTo(childEmail);
		policyListener = new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
					childUid = nodeShot.getKey();
					Child child = nodeShot.getValue(Child.class);
					bindSelectedChildInfo(child);
					Policy policy = child != null ? child.getPolicy() : null;
					if (policy == null) {
						policy = new Policy();
						nodeShot.getRef().child("policy").setValue(policy);
					}
					switchPolicyLockDevice.setChecked(policy != null && policy.isDeviceLocked());
					switchPolicyBlockSettings.setChecked(policy != null && policy.isBlockedSettings());
					switchPolicyBlockPlayStore.setChecked(policy != null && policy.isBlockedPlayStore());
					switchPolicyBlockCamera.setChecked(policy != null && policy.isBlockedCamera());
					switchPolicyBlockInstalls.setChecked(policy != null && policy.isBlockedPackageInstaller());
					switchPolicyKioskMode.setChecked(policy != null && policy.isKioskModeEnabled());
					switchPolicyDisableStatusBar.setChecked(policy != null && policy.isStatusBarDisabled());
					switchPolicyDisableKeyguard.setChecked(policy != null && policy.isKeyguardDisabled());
					if (policy != null && policy.getDailyLimitMinutes() > 0) {
						txtPolicyScreenTimeMinutes.setText(String.valueOf(policy.getDailyLimitMinutes()));
					} else {
						txtPolicyScreenTimeMinutes.setText("");
					}
				}
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			}
		};
		policyQuery.addValueEventListener(policyListener);
	}

	private void bindSelectedChildInfo(Child child) {
		if (child == null) {
			txtSelectedDeviceSummary.setText(getString(R.string.device_info_waiting));
			txtSelectedEnrollmentStatus.setText(getString(R.string.enrollment_pending));
			return;
		}
		EnrollmentStatus enrollmentStatus = child.getEnrollmentStatus();
		String enrollmentText = getString(R.string.enrollment_pending);
		if (enrollmentStatus != null) {
			if (enrollmentStatus.isCompleted()) {
				enrollmentText = getString(R.string.enrollment_completed);
			} else if (enrollmentStatus.isEnrolled()) {
				enrollmentText = getString(R.string.enrollment_in_progress);
			}
		}
		txtSelectedEnrollmentStatus.setText(enrollmentText);

		DeviceInfo deviceInfo = child.getDeviceInfo();
		if (deviceInfo == null) {
			txtSelectedDeviceSummary.setText(getString(R.string.device_info_waiting));
			return;
		}
		String batteryValue = deviceInfo.getBatteryLevel() >= 0 ? deviceInfo.getBatteryLevel() + "%" : getString(R.string.na_short);
		String modelValue = deviceInfo.getModel() != null ? deviceInfo.getModel() : getString(R.string.na_short);
		String syncValue = getConnectionStatus(deviceInfo.getLastSyncAt());
		txtSelectedDeviceSummary.setText(modelValue + " - " + getString(R.string.battery_label) + " " + batteryValue + " - " + syncValue);
	}

	private String getConnectionStatus(long lastSyncAt) {
		if (lastSyncAt <= 0) {
			return getString(R.string.device_sync_pending);
		}
		return System.currentTimeMillis() - lastSyncAt <= CONNECTED_WINDOW_MS
				? getString(R.string.connected)
				: getString(R.string.disconnected);
	}

	@Override
	protected void onDestroy() {
		super.onDestroy();
		if (policyQuery != null && policyListener != null) {
			policyQuery.removeEventListener(policyListener);
		}
	}

	private void updatePolicyValue(final String key, final boolean value) {
		Query query = databaseReference.child("childs").orderByChild("email").equalTo(childEmail);
		query.addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
					DatabaseReference childRef = nodeShot.getRef();
					childRef.child("policy").child(key).setValue(value);
					childRef.child("policy").child("updatedAt").setValue(System.currentTimeMillis());
					writeAuditLog("policy_updated", key + "=" + value);
				}
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			}
		});
	}

	private void applyScreenTimePolicy() {
		String minutesValue = txtPolicyScreenTimeMinutes.getText().toString().trim();
		if (minutesValue.isEmpty()) {
			txtPolicyScreenTimeMinutes.setError(getString(R.string.enter_valid_screen_time));
			txtPolicyScreenTimeMinutes.requestFocus();
			return;
		}
		final int totalMinutes = Integer.parseInt(minutesValue);
		if (totalMinutes <= 0) {
			txtPolicyScreenTimeMinutes.setError(getString(R.string.enter_valid_screen_time));
			txtPolicyScreenTimeMinutes.requestFocus();
			return;
		}
		final int hours = totalMinutes / 60;
		final int minutes = totalMinutes % 60;
		Query query = databaseReference.child("childs").orderByChild("email").equalTo(childEmail);
		query.addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
					DatabaseReference childRef = nodeShot.getRef();
					childRef.child("policy").child("screenTimeEnabled").setValue(true);
					childRef.child("policy").child("dailyLimitMinutes").setValue(totalMinutes);
					childRef.child("policy").child("updatedAt").setValue(System.currentTimeMillis());
					childRef.child("screenLock").setValue(new ScreenLock(hours, minutes, true));
					writeAuditLog("screen_time_updated", String.valueOf(totalMinutes));
					Toast.makeText(ChildDetailsActivity.this, getString(R.string.screen_time_updated), Toast.LENGTH_SHORT).show();
				}
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			}
		});
	}

	private void writeAuditLog(String action, String detail) {
		String key = databaseReference.child("auditLogs").push().getKey();
		if (key == null) {
			return;
		}
		HashMap<String, Object> log = new HashMap<>();
		log.put("action", action);
		log.put("actorUid", FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : "");
		log.put("parentUid", FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : "");
		log.put("childUid", childUid);
		log.put("detail", detail);
		log.put("createdAt", System.currentTimeMillis());
		databaseReference.child("auditLogs").child(key).setValue(log);
	}
	
	@Override
	public void onBackPressed() {
		startActivity(new Intent(this, ParentSignedInActivity.class));
	}
}
