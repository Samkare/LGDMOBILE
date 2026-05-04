package com.mansourappdevelopment.androidapp.kidsafe.utils;

import android.app.AppOpsManager;
import android.app.Activity;
import android.content.Context;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.os.Build;
import android.provider.Settings;
import android.util.Patterns;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;

public class Validators {

	public static boolean isValidEmail(String email) {
		if (email == null || email.trim().equals("")) {
			return false;
		}
		return Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches();
	}

	public static boolean isValidPassword(String password) {
		if (password == null || password.equals("")) {
			return false;
		}

		return password.length() >= 6;
	}

	public static boolean isValidHours(String hours) {
		if (hours.equals("")) {
			return false;
		}

		return hours.length() <= 23;
	}

	public static boolean isValidMinutes(String minutes) {
		if (minutes.equals("")) {
			return false;
		}

		return minutes.length() <= 59;
	}

	public static boolean isValidGeoFenceDiameter(String diameter) {
		return !diameter.equals("");
	}

	public static boolean isValidName(String name) {
		return name != null && name.trim().length() <= 15 && !name.trim().equals("");
	}

	public static boolean isValidImageURI(Uri imageUri) {
		return imageUri != null;
	}

	public static boolean isVerified(FirebaseUser user) {
		return user.isEmailVerified();
	}

	public static boolean isInternetAvailable(Context context) {
		boolean haveConnectedWifi = false;
		boolean haveConnectedMobile = false;

		ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
		NetworkInfo[] netInfo = cm.getAllNetworkInfo();
		for (NetworkInfo ni : netInfo) {
			if (ni.getTypeName().equalsIgnoreCase("WIFI")) {
				if (ni.isConnected()) haveConnectedWifi = true;
			}
			if (ni.getTypeName().equalsIgnoreCase("MOBILE")) {
				if (ni.isConnected()) haveConnectedMobile = true;
			}
		}
		return haveConnectedWifi || haveConnectedMobile;
	}

	public static boolean isGooglePlayServicesAvailable(Activity activity) {
		GoogleApiAvailability googleApiAvailability = GoogleApiAvailability.getInstance();
		int status = googleApiAvailability.isGooglePlayServicesAvailable(activity);
		if (status != ConnectionResult.SUCCESS) {
			if (googleApiAvailability.isUserResolvableError(status)) {
				googleApiAvailability.getErrorDialog(activity, status, 2404).show();
			}
			return false;
		}

		return true;
	}

	public static boolean isLocationOn(Context context) {
		LocationManager locationManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
		return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) || locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
	}

	public static boolean canDrawOverlays(Context context) {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
			return true;
		}
		return Settings.canDrawOverlays(context);
	}

	public static boolean hasUsageStatsAccess(Context context) {
		try {
			if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
				return true;
			}
			AppOpsManager appOpsManager = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
			if (appOpsManager != null) {
				int mode = appOpsManager.checkOpNoThrow(
						AppOpsManager.OPSTR_GET_USAGE_STATS,
						android.os.Process.myUid(),
						context.getPackageName());
				return mode == AppOpsManager.MODE_ALLOWED;
			}
			UsageStatsManager usageStatsManager = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
			long currentTime = System.currentTimeMillis();
			List<UsageStats> usageStats = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, currentTime - 60 * 1000, currentTime);
			return usageStats != null && !usageStats.isEmpty();
		} catch (Exception e) {
			return false;
		}
	}
}
