package com.mansourappdevelopment.androidapp.kidsafe.models;

public class EnrollmentStatus {
	private boolean enrolled;
	private boolean locationGranted;
	private boolean usageAccessGranted;
	private boolean overlayGranted;
	private boolean deviceAdminEnabled;
	private boolean deviceOwnerEnabled;
	private boolean batteryOptimizationIgnored;
	private boolean notificationsGranted = true;
	private boolean hardControlEnabled;
	private boolean completed;

	public EnrollmentStatus() {
	}

	public boolean isEnrolled() {
		return enrolled;
	}

	public void setEnrolled(boolean enrolled) {
		this.enrolled = enrolled;
	}

	public boolean isLocationGranted() {
		return locationGranted;
	}

	public void setLocationGranted(boolean locationGranted) {
		this.locationGranted = locationGranted;
	}

	public boolean isUsageAccessGranted() {
		return usageAccessGranted;
	}

	public void setUsageAccessGranted(boolean usageAccessGranted) {
		this.usageAccessGranted = usageAccessGranted;
	}

	public boolean isOverlayGranted() {
		return overlayGranted;
	}

	public void setOverlayGranted(boolean overlayGranted) {
		this.overlayGranted = overlayGranted;
	}

	public boolean isDeviceAdminEnabled() {
		return deviceAdminEnabled;
	}

	public void setDeviceAdminEnabled(boolean deviceAdminEnabled) {
		this.deviceAdminEnabled = deviceAdminEnabled;
	}

	public boolean isDeviceOwnerEnabled() {
		return deviceOwnerEnabled;
	}

	public void setDeviceOwnerEnabled(boolean deviceOwnerEnabled) {
		this.deviceOwnerEnabled = deviceOwnerEnabled;
	}

	public boolean isBatteryOptimizationIgnored() {
		return batteryOptimizationIgnored;
	}

	public void setBatteryOptimizationIgnored(boolean batteryOptimizationIgnored) {
		this.batteryOptimizationIgnored = batteryOptimizationIgnored;
	}

	public boolean isNotificationsGranted() {
		return notificationsGranted;
	}

	public void setNotificationsGranted(boolean notificationsGranted) {
		this.notificationsGranted = notificationsGranted;
	}

	public boolean isHardControlEnabled() {
		return hardControlEnabled;
	}

	public void setHardControlEnabled(boolean hardControlEnabled) {
		this.hardControlEnabled = hardControlEnabled;
	}

	public boolean isCompleted() {
		return completed;
	}

	public void setCompleted(boolean completed) {
		this.completed = completed;
	}
}
