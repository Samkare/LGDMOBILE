# LGDMDC No-Wipe Enrollment Options

If you do **not** want to factory reset an already running Android device, you need to choose a lower-control enrollment model.

## Short answer

- **Full company-owned control**: requires `Device Owner`, which normally requires a fresh/factory-reset device.
- **No-wipe on an existing device**: possible only with reduced control.

## Your options

### Option 1: Existing device, no factory reset

Use the current LGDMDC app as:

- normal admin/device-agent install
- Device Admin
- usage access
- overlay
- notification listener

What you get:

- location tracking
- app inventory
- app blocking overlays
- notifications feed
- command queue
- partial kiosk behavior

What you do **not** get reliably:

- guaranteed Play Store blocking
- guaranteed settings lockdown
- guaranteed uninstall prevention
- full kiosk lockdown
- full OS-level enforcement

### Option 2: Existing device, Android Enterprise work profile

This is the best no-wipe enterprise option for existing user devices.

What it means:

- personal side stays untouched
- company/work apps go into a managed profile
- you can control the work profile strongly
- you cannot fully control the personal side

Best for:

- employee-owned phones
- BYOD
- no-wipe office rollout

### Option 3: Company-owned fully managed device

This is the strongest option.

Requirements:

- factory reset or brand-new device
- Device Owner provisioning

Best for:

- office-owned devices
- shared field devices
- kiosk/attendance/tracking terminals

## Recommendation for your case

If you do **not** want to wipe current devices:

1. keep using the current LGDMDC agent on those existing devices
2. treat them as `partial control` devices
3. for new devices, enroll them as `Device Owner`

This gives you a mixed fleet:

- existing devices: tracking + partial restrictions
- new/fresh devices: full managed control

## Best rollout strategy

### For devices already in use

- do not format
- install LGDMDC
- enable all permissions
- use portal for tracking, notifications, app blocks, and partial control

### For new company devices

- provision with Android Enterprise / Device Owner
- use kiosk mode
- use allowlist
- use stronger policy controls

## Practical truth

If you want AirDroid Business level control on every device without wiping them, Android does not generally allow that for a normal sideloaded app.

The realistic deployment model is:

- no-wipe existing devices = partial control
- fresh company-owned devices = full control
