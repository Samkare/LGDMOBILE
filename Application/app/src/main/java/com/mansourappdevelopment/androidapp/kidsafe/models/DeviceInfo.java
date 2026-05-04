package com.mansourappdevelopment.androidapp.kidsafe.models;

public class DeviceInfo {
	private String manufacturer;
	private String brand;
	private String model;
	private String androidVersion;
	private int sdkInt;
	private int batteryLevel = -1;
	private boolean charging;
	private boolean gpsEnabled;
	private boolean networkConnected;
	private boolean deviceAdminEnabled;
	private boolean deviceOwnerEnabled;
	private String policyControlMode;
	private long storageFreeBytes;
	private long storageTotalBytes;
	private long lastSyncAt;
	// Extended fields for the admin device panel
	private String imei;
	private String phoneNumber;
	private String networkOperator;
	private String networkType;

	public DeviceInfo() {
	}

	public String getManufacturer() {
		return manufacturer;
	}

	public void setManufacturer(String manufacturer) {
		this.manufacturer = manufacturer;
	}

	public String getBrand() {
		return brand;
	}

	public void setBrand(String brand) {
		this.brand = brand;
	}

	public String getModel() {
		return model;
	}

	public void setModel(String model) {
		this.model = model;
	}

	public String getAndroidVersion() {
		return androidVersion;
	}

	public void setAndroidVersion(String androidVersion) {
		this.androidVersion = androidVersion;
	}

	public int getSdkInt() {
		return sdkInt;
	}

	public void setSdkInt(int sdkInt) {
		this.sdkInt = sdkInt;
	}

	public int getBatteryLevel() {
		return batteryLevel;
	}

	public void setBatteryLevel(int batteryLevel) {
		this.batteryLevel = batteryLevel;
	}

	public boolean isCharging() {
		return charging;
	}

	public void setCharging(boolean charging) {
		this.charging = charging;
	}

	public boolean isGpsEnabled() {
		return gpsEnabled;
	}

	public void setGpsEnabled(boolean gpsEnabled) {
		this.gpsEnabled = gpsEnabled;
	}

	public boolean isNetworkConnected() {
		return networkConnected;
	}

	public void setNetworkConnected(boolean networkConnected) {
		this.networkConnected = networkConnected;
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

	public String getPolicyControlMode() {
		return policyControlMode;
	}

	public void setPolicyControlMode(String policyControlMode) {
		this.policyControlMode = policyControlMode;
	}

	public long getStorageFreeBytes() {
		return storageFreeBytes;
	}

	public void setStorageFreeBytes(long storageFreeBytes) {
		this.storageFreeBytes = storageFreeBytes;
	}

	public long getStorageTotalBytes() {
		return storageTotalBytes;
	}

	public void setStorageTotalBytes(long storageTotalBytes) {
		this.storageTotalBytes = storageTotalBytes;
	}

	public long getLastSyncAt() {
		return lastSyncAt;
	}

	public void setLastSyncAt(long lastSyncAt) {
		this.lastSyncAt = lastSyncAt;
	}

	public String getImei() {
		return imei;
	}

	public void setImei(String imei) {
		this.imei = imei;
	}

	public String getPhoneNumber() {
		return phoneNumber;
	}

	public void setPhoneNumber(String phoneNumber) {
		this.phoneNumber = phoneNumber;
	}

	public String getNetworkOperator() {
		return networkOperator;
	}

	public void setNetworkOperator(String networkOperator) {
		this.networkOperator = networkOperator;
	}

	public String getNetworkType() {
		return networkType;
	}

	public void setNetworkType(String networkType) {
		this.networkType = networkType;
	}
}
