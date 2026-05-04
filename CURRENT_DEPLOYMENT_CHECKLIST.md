# LGDMDC Current Deployment Checklist

## Existing devices without formatting

1. Install [LGD-Mobile-Safe-debug.apk](C:/MDM/KidSafe/Application/app/build/outputs/apk/debug/LGD-Mobile-Safe-debug.apk)
2. Enroll the device from the portal
3. Enable:
   - location
   - overlay
   - usage access
   - device admin
   - notification access
4. Open portal and confirm:
   - device appears
   - battery appears
   - sync time appears
   - notifications feed works
   - app list works
5. Use only realistic controls for these devices:
   - app block
   - lock
   - sync
   - notifications

## Fresh or reset devices

1. Factory reset the device
2. Install [LGD-Mobile-Safe-debug.apk](C:/MDM/KidSafe/Application/app/build/outputs/apk/debug/LGD-Mobile-Safe-debug.apk)
3. Follow [DEVICE_OWNER_SETUP.md](C:/MDM/KidSafe/DEVICE_OWNER_SETUP.md)
4. Confirm portal shows:
   - `Control Mode: Device owner`
5. Then apply:
   - kiosk mode
   - allowlist
   - status bar disable
   - lock screen disable
   - Play Store block
   - install block

## Portal URL

- `https://kidsafe-portal-lgdusa.web.app`
