package com.mansourappdevelopment.androidapp.kidsafe.models;

import java.util.ArrayList;

public class Policy {
	private boolean deviceLocked;
	private boolean screenTimeEnabled;
	private int dailyLimitMinutes;
	private boolean blockedSettings;
	private boolean blockedPlayStore;
	private boolean blockedCamera;
	private boolean blockedPackageInstaller;
	private boolean allowOnlyListedApps;
	private boolean kioskModeEnabled;
	private boolean statusBarDisabled;
	private boolean keyguardDisabled;
	private ArrayList<String> allowedAppPackages;
	private ArrayList<String> blockedAppPackages;
	private boolean geoFenceEnabled;
	private double geoFenceCenterLat;
	private double geoFenceCenterLng;
	private double geoFenceRadius;
	private boolean appApprovalRequired;
	private long updatedAt;

	public Policy() {
		this.deviceLocked = false;
		this.screenTimeEnabled = false;
		this.dailyLimitMinutes = 0;
		this.blockedSettings = false;
		this.blockedPlayStore = false;
		this.blockedCamera = false;
		this.blockedPackageInstaller = false;
		this.allowOnlyListedApps = false;
		this.kioskModeEnabled = false;
		this.statusBarDisabled = false;
		this.keyguardDisabled = false;
		this.allowedAppPackages = new ArrayList<>();
		this.blockedAppPackages = new ArrayList<>();
		this.geoFenceEnabled = false;
		this.geoFenceCenterLat = 0;
		this.geoFenceCenterLng = 0;
		this.geoFenceRadius = 0;
		this.appApprovalRequired = false;
		this.updatedAt = System.currentTimeMillis();
	}

	public boolean isDeviceLocked() {
		return deviceLocked;
	}

	public void setDeviceLocked(boolean deviceLocked) {
		this.deviceLocked = deviceLocked;
	}

	public boolean isScreenTimeEnabled() {
		return screenTimeEnabled;
	}

	public void setScreenTimeEnabled(boolean screenTimeEnabled) {
		this.screenTimeEnabled = screenTimeEnabled;
	}

	public int getDailyLimitMinutes() {
		return dailyLimitMinutes;
	}

	public void setDailyLimitMinutes(int dailyLimitMinutes) {
		this.dailyLimitMinutes = dailyLimitMinutes;
	}

	public boolean isBlockedSettings() {
		return blockedSettings;
	}

	public void setBlockedSettings(boolean blockedSettings) {
		this.blockedSettings = blockedSettings;
	}

	public boolean isBlockedPlayStore() {
		return blockedPlayStore;
	}

	public void setBlockedPlayStore(boolean blockedPlayStore) {
		this.blockedPlayStore = blockedPlayStore;
	}

	public boolean isBlockedCamera() {
		return blockedCamera;
	}

	public void setBlockedCamera(boolean blockedCamera) {
		this.blockedCamera = blockedCamera;
	}

	public boolean isBlockedPackageInstaller() {
		return blockedPackageInstaller;
	}

	public void setBlockedPackageInstaller(boolean blockedPackageInstaller) {
		this.blockedPackageInstaller = blockedPackageInstaller;
	}

	public boolean isAllowOnlyListedApps() {
		return allowOnlyListedApps;
	}

	public void setAllowOnlyListedApps(boolean allowOnlyListedApps) {
		this.allowOnlyListedApps = allowOnlyListedApps;
	}

	public boolean isKioskModeEnabled() {
		return kioskModeEnabled;
	}

	public void setKioskModeEnabled(boolean kioskModeEnabled) {
		this.kioskModeEnabled = kioskModeEnabled;
	}

	public boolean isStatusBarDisabled() {
		return statusBarDisabled;
	}

	public void setStatusBarDisabled(boolean statusBarDisabled) {
		this.statusBarDisabled = statusBarDisabled;
	}

	public boolean isKeyguardDisabled() {
		return keyguardDisabled;
	}

	public void setKeyguardDisabled(boolean keyguardDisabled) {
		this.keyguardDisabled = keyguardDisabled;
	}

	public ArrayList<String> getAllowedAppPackages() {
		return allowedAppPackages;
	}

	public void setAllowedAppPackages(ArrayList<String> allowedAppPackages) {
		this.allowedAppPackages = allowedAppPackages;
	}

	public ArrayList<String> getBlockedAppPackages() {
		return blockedAppPackages;
	}

	public void setBlockedAppPackages(ArrayList<String> blockedAppPackages) {
		this.blockedAppPackages = blockedAppPackages;
	}

	public boolean isGeoFenceEnabled() {
		return geoFenceEnabled;
	}

	public void setGeoFenceEnabled(boolean geoFenceEnabled) {
		this.geoFenceEnabled = geoFenceEnabled;
	}

	public double getGeoFenceCenterLat() {
		return geoFenceCenterLat;
	}

	public void setGeoFenceCenterLat(double geoFenceCenterLat) {
		this.geoFenceCenterLat = geoFenceCenterLat;
	}

	public double getGeoFenceCenterLng() {
		return geoFenceCenterLng;
	}

	public void setGeoFenceCenterLng(double geoFenceCenterLng) {
		this.geoFenceCenterLng = geoFenceCenterLng;
	}

	public double getGeoFenceRadius() {
		return geoFenceRadius;
	}

	public void setGeoFenceRadius(double geoFenceRadius) {
		this.geoFenceRadius = geoFenceRadius;
	}

	public boolean isAppApprovalRequired() {
		return appApprovalRequired;
	}

	public void setAppApprovalRequired(boolean appApprovalRequired) {
		this.appApprovalRequired = appApprovalRequired;
	}

	public long getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(long updatedAt) {
		this.updatedAt = updatedAt;
	}
}
