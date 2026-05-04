# LGDMDC Mixed Fleet Rollout Plan

Use this plan if:

- some office devices are already in use and must **not** be formatted
- some new or spare devices can be provisioned as fully managed devices

## Fleet model

You should split devices into 2 groups.

### Group A: Existing no-wipe devices

Use these as `partial-control` devices.

Recommended setup:

- install LGDMDC manually
- sign in and enroll the device
- enable:
  - location
  - overlay
  - usage access
  - device admin
  - notification access
- keep portal policies limited to realistic actions

Use these features:

- location tracking
- battery and sync monitoring
- notifications feed
- app inventory
- app blocking
- lock command
- partial kiosk behavior

Do not promise on these devices:

- guaranteed full lockdown
- guaranteed uninstall prevention
- guaranteed Play Store suppression
- guaranteed settings suppression

### Group B: Fresh or reset office devices

Use these as `full-managed` devices.

Recommended setup:

- factory reset or use brand-new device
- install LGDMDC
- provision as `Device Owner`
- enroll to portal
- apply kiosk/allowlist policies

Use these features:

- stronger kiosk mode
- allowlist-based app visibility
- status bar disable
- lock screen disable
- stronger Play Store and installer blocking
- stronger company-owned device control

## Portal operating model

### For partial-control devices

Use portal mainly for:

- live device status
- notifications
- app block list
- lock/unlock
- sync commands

### For full-managed devices

Use portal for:

- kiosk enable/disable
- allowed app whitelist
- stronger restrictions
- command queue
- stricter lockdown behavior

## Team rollout sequence

1. Identify every device as either:
   - `existing_no_wipe`
   - `fresh_full_managed`
2. Enroll all existing devices first using the current app flow.
3. Verify:
   - location
   - notifications
   - app sync
   - portal visibility
4. Start full-managed rollout only on devices that can be reset.
5. Provision those devices with Device Owner mode.
6. Apply kiosk and allowlist policies only to full-managed devices.

## Admin checklist for existing devices

- app installed
- logged in
- enrollment complete
- location enabled
- overlay enabled
- usage access enabled
- device admin enabled
- notification access enabled
- device visible in portal

## Admin checklist for fresh managed devices

- device reset
- app installed
- Device Owner provisioning done
- enrolled in portal
- control mode shows `Device owner`
- kiosk policy tested
- allowed app list tested
- lock/unlock tested

## Recommended portal policy rules

### Existing no-wipe devices

Prefer:

- app block
- notifications
- sync now
- lock now

Avoid depending on:

- kiosk as a hard guarantee
- status bar disable as guaranteed control
- lock screen disable as guaranteed control

### Fresh managed devices

Prefer:

- kiosk mode
- allowlist
- Play Store block
- install block
- camera block
- remote command queue

## Practical deployment recommendation

For fast rollout:

1. onboard all existing devices now without formatting
2. use them for tracking and moderate control
3. reserve full lockdown policies for newly provisioned office devices

This is the safest and most realistic way to operate LGDMDC across a mixed fleet.
