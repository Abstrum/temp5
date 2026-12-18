# SecureCore

A small app lock for Android, made for Samsung phones without a built-in per-app lock.
Pick your apps, and they ask for a code or fingerprint before opening.

## The idea

The code isn't fixed. By default it is the **day, hour and minute** right now (12-hour clock), so it changes every minute.

> 16th, 10:39 → `161039`

## What it does

- Locks any app you select from the list
- Unlocks with the code or your phone's saved fingerprints
- Relocks when you leave the app (delay is adjustable) or the screen turns off
- Adds a growing cooldown after too many wrong tries
- Lets you change the code format, including your own secret digits
- Can guard its own uninstall and off switches (optional, off by default)

## Setup

1. Install the APK and open SecureCore.
2. If Android blocks the next steps, open App info and choose **Allow restricted settings**. If you cant see the 3 dot go to next step.
3. Enable **device admin** and **accessibility** from the buttons in the app. If **accessibility** for SecureCore is blocked, now got to SecureCore's **App info** and you will see the 3 dot, choose **Allow restricted settings**
4. Set PinGuard's battery usage to **Unrestricted**. It should be done automactiaclly but still check it.
5. Tap the apps you want locked.

Change the code format in Settings if u desire, since the default is written here for everyone to see.

## Removing it

Open PinGuard, tap **Remove admin**, Tap **Settings** button then uninstall as usual.

If you're locked out, connect with USB debugging:

```
adb shell am force-stop app.pinguard
adb shell am start -a android.settings.SECURITY_SETTINGS
```

Turn off SecureCore under **Device admin apps**, then run `adb uninstall app.pinguard`. Safe Mode works too.

## Permissions

- **Accessibility** is used to notice which app is opening.
- **Device admin** stops the app from being uninstalled while it's on.
- **Biometric** is for fingerprint unlock.

SecureCore has no internet permission.

## Limits

This keeps casual snoopers out. It isn't a vault: Safe Mode or adb can get around it, and notifications from locked apps can still show previews.

## Building

Run the **build** workflow under the Actions tab and download the APK.
