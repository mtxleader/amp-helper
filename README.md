# Amp Helper: fix for ALPINE_OPTIM not connecting on Android

**Alpine OPTIM app won't connect to your amp over Bluetooth?** Amp Helper is a small Android app that helps ALPINE_OPTIM connect when the amp is found but the connection always times out.

It may help if:

- ALPINE_OPTIM finds your amp ("DSP HD-...") on Android but won't connect, and shows no error.
- The amp is paired and plays music over Bluetooth, but the app can't connect to it.
- The amp only appears in ALPINE_OPTIM while it's connected in Bluetooth settings.

ALPINE_OPTIM is the app for Alpine's OPTIM DSP amplifiers, the PXE-C80-88 and PXE-C60-60. Amp Helper has been tested with only one amp so far, see [Limits](#limits).

**Unofficial.** This project is not affiliated with, endorsed by or supported by Alpine. "Alpine" and "OPTIM" belong to their owners. It contains no Alpine code. Use it at your own risk.

![Amp Helper's screens](amp-helper-screens.png)

## Download

Download [AmpHelper.apk, version 1.2](https://github.com/mtxleader/amp-helper/raw/main/AmpHelper.apk) and open it on your phone. Android will ask you to allow installs from your browser or file app. On Samsung phones, Auto Blocker may also stop the install while it is on. Turn those protections back on afterwards.

## The problem

The amp advertises over Bluetooth LE with a **random** address type. On the phone tested, ALPINE_OPTIM 3.200000 asked Android to connect to the same address as a **public** one. Android then looked for a device that wasn't there and gave up after about 10 seconds (GATT status 147).

The likely cause is that the address type is lost when the app connects by address alone, using `BluetoothAdapter.getRemoteDevice(String)`, instead of using the device object from the scan.

## How it works

Amp Helper scans for the amp and connects with the device object from the scan, which keeps the right address type. Android shares one LE link between apps, so ALPINE_OPTIM can then join the open link.

Amp Helper doesn't modify ALPINE_OPTIM and sends no commands to the amp.

## Using it

1. Connect to the amp in Android's Bluetooth settings. The amp was only visible to the app while this connection was up.
2. Close ALPINE_OPTIM, then open Amp Helper. Allow Nearby devices, precise Location and Notifications the first time.
3. It finds the amp, opens ALPINE_OPTIM and starts a 6-second countdown. Make sure the amp gets listed in ALPINE_OPTIM before it ends.
4. When the notification says **Connected**, tap the amp in ALPINE_OPTIM.
5. Leave Amp Helper running while you use ALPINE_OPTIM, then tap **Stop**.

If the amp wasn't listed in time, tap **Start over** in the notification and scan again.

## Limits

- Tested with one amp and one Samsung phone running Android 17. Other phones, including Pixels, are untested.
- Amp Helper needs Android 13 or later, but ALPINE_OPTIM 3.200000 itself needs Android 15 or later.
- It looks for a Bluetooth name containing "DSP". If your amp has another name, change the check in `MainActivity.found`.
- It keeps a short log in its private app storage. It has no internet permission.

## Building

Run `bash build.sh` in Git Bash on Windows, with JDK 21, Android SDK build-tools 36.1.0 and platform 36 installed. The script creates a local signing key the first time and writes `AmpHelper.apk`.

## License

MIT, see [LICENSE](LICENSE).
