package com.mansourappdevelopment.androidapp.kidsafe.utils;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

import com.mansourappdevelopment.androidapp.kidsafe.activities.ChildSignedInActivity;
import com.mansourappdevelopment.androidapp.kidsafe.broadcasts.AdminReceiver;
import com.mansourappdevelopment.androidapp.kidsafe.models.Policy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DevicePolicyController {
	public static final String MODE_DEVICE_OWNER = "DEVICE_OWNER";
	public static final String MODE_DEVICE_ADMIN = "DEVICE_ADMIN";
	public static final String MODE_OVERLAY_ONLY = "OVERLAY_ONLY";

	private final Context context;
	private final DevicePolicyManager devicePolicyManager;
	private final ComponentName adminComponent;

	public DevicePolicyController(Context context) {
		this.context = context.getApplicationContext();
		this.devicePolicyManager = (DevicePolicyManager) this.context.getSystemService(Context.DEVICE_POLICY_SERVICE);
		this.adminComponent = new ComponentName(this.context, AdminReceiver.class);
	}

	public boolean isAdminActive() {
		return devicePolicyManager != null && devicePolicyManager.isAdminActive(adminComponent);
	}

	public boolean isDeviceOwner() {
		return devicePolicyManager != null && devicePolicyManager.isDeviceOwnerApp(context.getPackageName());
	}

	public String getControlMode() {
		if (isDeviceOwner()) {
			return MODE_DEVICE_OWNER;
		}
		if (isAdminActive()) {
			return MODE_DEVICE_ADMIN;
		}
		return MODE_OVERLAY_ONLY;
	}

	public boolean hasHardControlSupport() {
		return isDeviceOwner() || isAdminActive();
	}

	public boolean hasFullControlSupport() {
		return isDeviceOwner();
	}

	public void applyPolicy(Policy policy, List<String> cameraPackages, List<String> installerPackages, List<String> managedPackages) {
		if (devicePolicyManager == null || policy == null || !isAdminActive()) {
			return;
		}
		try {
			devicePolicyManager.setCameraDisabled(adminComponent, policy.isBlockedCamera());
			if (policy.isDeviceLocked()) {
				devicePolicyManager.lockNow();
			}
			if (isDeviceOwner()) {
				devicePolicyManager.setStatusBarDisabled(adminComponent, policy.isStatusBarDisabled());
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
					devicePolicyManager.setKeyguardDisabled(adminComponent, policy.isKeyguardDisabled());
				}
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
					if (policy.isKioskModeEnabled()) {
						devicePolicyManager.setLockTaskPackages(adminComponent, new String[]{context.getPackageName()});
						devicePolicyManager.setLockTaskFeatures(adminComponent, DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
					} else {
						devicePolicyManager.setLockTaskPackages(adminComponent, new String[]{});
						devicePolicyManager.setLockTaskFeatures(adminComponent, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS);
					}
				}
				configurePersistentHome(policy.isKioskModeEnabled());
				applyManagedApplicationVisibility(policy, managedPackages);
				applyApplicationHiddenState("com.android.vending", policy.isBlockedPlayStore());
				applyApplicationHiddenState("com.google.android.packageinstaller", policy.isBlockedPackageInstaller());
				for (String installerPackage : installerPackages) {
					applyApplicationHiddenState(installerPackage, policy.isBlockedPackageInstaller());
				}
				for (String cameraPackage : cameraPackages) {
					applyApplicationHiddenState(cameraPackage, policy.isBlockedCamera());
				}
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
					devicePolicyManager.setUninstallBlocked(adminComponent, context.getPackageName(), true);
				}
			}
		} catch (SecurityException ignored) {
		}
	}

	private void applyManagedApplicationVisibility(Policy policy, List<String> managedPackages) {
		if (devicePolicyManager == null || !isDeviceOwner() || managedPackages == null) {
			return;
		}
		Set<String> allowedPackages = new HashSet<>();
		allowedPackages.add(context.getPackageName());
		if (policy.getAllowedAppPackages() != null) {
			allowedPackages.addAll(policy.getAllowedAppPackages());
		}
		for (String managedPackage : managedPackages) {
			if (managedPackage == null || managedPackage.isEmpty() || managedPackage.equals(context.getPackageName())) {
				continue;
			}
			boolean shouldHide = policy.isKioskModeEnabled() && !allowedPackages.contains(managedPackage);
			applyApplicationHiddenState(managedPackage, shouldHide);
		}
	}

	private void configurePersistentHome(boolean enabled) {
		if (devicePolicyManager == null || !isDeviceOwner()) {
			return;
		}
		try {
			devicePolicyManager.clearPackagePersistentPreferredActivities(adminComponent, context.getPackageName());
			if (!enabled) {
				return;
			}
			IntentFilter filter = new IntentFilter(Intent.ACTION_MAIN);
			filter.addCategory(Intent.CATEGORY_HOME);
			filter.addCategory(Intent.CATEGORY_DEFAULT);
			ComponentName kioskHome = new ComponentName(context, ChildSignedInActivity.class);
			devicePolicyManager.addPersistentPreferredActivity(adminComponent, filter, kioskHome);
		} catch (Exception ignored) {
		}
	}

	private void applyApplicationHiddenState(String packageName, boolean hidden) {
		if (devicePolicyManager == null || !isDeviceOwner() || packageName == null || packageName.isEmpty()) {
			return;
		}
		try {
			devicePolicyManager.setApplicationHidden(adminComponent, packageName, hidden);
		} catch (Exception ignored) {
		}
	}
}
