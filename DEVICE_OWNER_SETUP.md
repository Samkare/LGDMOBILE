# LGDMDC Device Owner Setup

Full office-device control needs Android `Device Owner` provisioning. Without this, the app can only do partial enforcement using Device Admin, usage access, and overlay blocking.

## What Device Owner unlocks

- Stronger device lock behavior
- Reliable Play Store hiding
- Package installer hiding
- Camera disable at system policy level
- Self uninstall blocking for the agent app
- Clear distinction between `Device owner`, `Device admin`, and `Overlay only` modes in the portal

## Requirement

- The managed device must be factory reset, or not yet provisioned.
- `LGD-Mobile-Safe-debug.apk` must already be installed or be available for provisioning.
- USB debugging must be enabled if you use ADB provisioning.

## Package and admin receiver

- Package: `com.mansourappdevelopment.androidapp.kidsafe`
- Admin receiver: `com.mansourappdevelopment.androidapp.kidsafe.broadcasts.AdminReceiver`

Component name:

```text
com.mansourappdevelopment.androidapp.kidsafe/.broadcasts.AdminReceiver
```

## ADB test provisioning

Use this only on a fresh or factory-reset device:

```powershell
adb shell dpm set-device-owner com.mansourappdevelopment.androidapp.kidsafe/.broadcasts.AdminReceiver
```

If the device is already provisioned, Android will reject it.

## Verify on device

After successful provisioning:

- open the managed app once
- let it sync for 30-60 seconds
- portal should show `Control Mode: Device owner`

Realtime Database should show:

- `users/childs/{uid}/deviceInfo/deviceOwnerEnabled = true`
- `users/childs/{uid}/deviceInfo/policyControlMode = "DEVICE_OWNER"`
- `users/childs/{uid}/enrollmentStatus/hardControlEnabled = true`

## Recommended rollout

1. Factory reset office device
2. Install `LGD-Mobile-Safe-debug.apk`
3. Run the `dpm set-device-owner` command
4. Sign in and enroll the device
5. Confirm portal shows `Device owner`
6. Apply lock, Play Store block, camera block, and install block policies

## Important limitation

This repo is not yet a full Android Enterprise/Zero-touch product. It now has a working Device Owner foundation, but production MDM rollout still needs:

- provisioning automation
- release signing
- policy hardening
- command queue/retry handling
- better kiosk and lockdown flows
