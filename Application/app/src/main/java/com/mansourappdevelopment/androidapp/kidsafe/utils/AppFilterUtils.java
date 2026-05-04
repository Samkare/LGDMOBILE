package com.mansourappdevelopment.androidapp.kidsafe.utils;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

public final class AppFilterUtils {
	private AppFilterUtils() {
	}

	public static boolean shouldShowInAppLocking(Context context, ApplicationInfo applicationInfo, PackageManager packageManager) {
		if (applicationInfo == null || applicationInfo.packageName == null || applicationInfo.packageName.isEmpty()) {
			return false;
		}
		String packageName = applicationInfo.packageName;
		if (packageName.equals(context.getPackageName())) {
			return false;
		}
		if ((applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
				|| (applicationInfo.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
			return false;
		}
		if (packageManager.getLaunchIntentForPackage(packageName) == null) {
			return false;
		}
		return !isDefaultAndroidPackage(packageName);
	}

	private static boolean isDefaultAndroidPackage(String packageName) {
		return packageName.equals("android")
				|| packageName.startsWith("com.android.")
				|| packageName.startsWith("com.google.android.")
				|| packageName.startsWith("com.google.")
				|| packageName.startsWith("com.samsung.")
				|| packageName.startsWith("com.sec.")
				|| packageName.startsWith("com.miui.")
				|| packageName.startsWith("com.huawei.")
				|| packageName.startsWith("com.coloros.")
				|| packageName.startsWith("com.oppo.")
				|| packageName.startsWith("com.vivo.");
	}
}
