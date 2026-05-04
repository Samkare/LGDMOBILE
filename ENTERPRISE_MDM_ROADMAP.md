# LGDMDC Enterprise MDM Roadmap

This repo can continue toward a real office-device management product, but not every requested feature belongs in the same phase.

## What can be built in this codebase

### Phase 1: Real Android Enterprise foundation

- Device Owner provisioning
- QR-based managed provisioning
- managed-device enrollment hardening
- kiosk launcher and app allowlist
- command queue and policy enforcement
- stronger audit and compliance reporting

### Phase 2: Enterprise device operations

- device inventory
- installed apps inventory
- app block / allow policies
- remote sync commands
- notification mirroring
- logs collection
- file metadata inventory

### Phase 3: Optional supervised remote support

- foreground screen sharing with explicit user consent
- remote-assist session signaling
- operator session audit trail

## What should NOT be treated as a quick patch

- hidden remote screen control
- covert camera streaming
- covert microphone streaming
- guaranteed full control on non-Device-Owner devices

These require a separate media/control stack and raise legal, privacy, and platform restrictions.

## Direct answer for requested features

### Possible with major product work

- file manager
- limited remote shell for enterprise-owned devices
- Android Enterprise provisioning automation

### Separate platform required

- remote screen view/control
- camera live stream
- mic live stream

### Not possible to guarantee

- full enforcement on non-Device-Owner Android devices

## Recommended implementation order

1. Complete Device Owner / Android Enterprise provisioning
2. Replace debug signing with release signing
3. Add QR enrollment assets and provisioning docs
4. Tighten kiosk launcher and allowlist enforcement
5. Expand command queue with compliance-safe actions
6. Add logs and file inventory
7. Only then evaluate remote assist with explicit consent

## Existing devices without formatting

If the device is already in use and you do not want to wipe it:

- keep it in partial-control mode with the current LGDMDC agent
- or move to an Android Enterprise work profile model

For full-device company control, a factory reset / fresh provisioning flow is still the correct path.

## Current repo status

Already implemented:

- Firebase-backed admin portal
- enrollment code flow
- device info sync
- notification feed
- command queue
- kiosk policy flags
- app allow/block controls
- Device Owner-aware policy path

Still required for real enterprise rollout:

- managed provisioning automation
- release keystore and signed builds
- security review of Firebase rules
- command authorization hardening
- device-owner deployment process
