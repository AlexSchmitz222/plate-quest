<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Registering the app with Google (Android Developer Console)

Prepared on 2026-12-29 for the owner. Nothing here has been entered yet. Google still changes the rules, so read the sources at the end again
first. Name, address, phone number and passwords do not belong in this file: the repository is public.

## Why

Certified Android devices (Android 8 and later) will soon install only apps whose developer has proven their identity to Google and registered
the package name and the signing key. This covers APKs from GitHub too.

| When | What |
|---|---|
| since 2026-09-30 | Brazil, Indonesia, Singapore, Thailand; seven app stores only |
| January 2027 | start of the worldwide rollout, with the same seven stores |
| "over several months" | all countries and all sources. **Google names no date for directly installed APKs in Germany** |

Without registration the app can still be installed, but every user has to allow it once (restart, one day of waiting). While that is off,
updates fail too. With registration nothing changes for users.

## Before you start

1. **The package name is final** (decided by the owner on 2026-12-29). A different package name is a different app for Android: no update, and the finds stay in the old
   app. The displayed name can still change later.
2. **Back up the key and its password** in two places. Without them there are no updates and no registration; Google cannot replace a lost key.
   The key is `~/.android/platequest-release.jks`, the password is in `keystore.properties`.

## Values to enter

| Field | Value |
|---|---|
| Distribution | **Full distribution**, $25 once. "Limited" is free but reaches only 50 devices |
| Account type | **Personal** |
| Developer name | your choice, for example the name in the README |
| Package name | `io.github.alexschmitz222.platequest` |
| Friendly name | `Plate Quest` |
| SHA-256 certificate fingerprint | see below |

```
74:7C:95:5A:E9:A1:B8:DE:AD:29:5A:D7:EF:7B:05:0D:97:63:64:68:42:E9:EE:47:4B:C4:F8:5A:E9:D5:F4:67
```

The fingerprint is public. All 31 APKs from 0.1.0 to 0.15.5 carry it, and the APK of 0.15.5 on GitHub is the same file as the one in `dist/`.
To check it (printed without colons):

```
~/Android/Sdk/build-tools/36.0.0/apksigner verify --print-certs dist/plate-quest-0.15.5.apk
```

## Create the account

Have these ready:

- A Google account, and a credit or debit card (no prepaid card).
- Photo ID from the EEA or Switzerland: identity card, passport, driving licence or residence permit.
- Proof of address: an ID that shows the address, a utility or internet bill, an insurance statement, or a bank or card statement. Google asks
  for a date of issue within the last 90 days, so keep a recent bill at hand.
- An email address and a phone number; both are checked with a code.

1. Open <https://android.google.com/developerconsole>, choose "Full distribution" and "Personal". Get this right the first time: the help page
   says the plan cannot be changed later (the FAQ mentions a move from limited to full).
2. Accept the terms and pay. Name and address in the payments profile must match the documents **exactly**. If the information is invalid, the
   $25 are not refunded.
3. Upload the documents and wait for the confirmation. Package names cannot be registered before that. Google does not say how long it takes.

One account is enough for Plate Quest and Path Quest. Each app is registered with its own package name and its own key.

## Register the package name

1. "Package names", "Register package name", enter package name and friendly name, "Next".
2. Plate Quest has been distributed already, so Google should offer **"Select key"**. Pick the fingerprint above, then "Add key".
   - Several keys may be listed: debug builds use the same package name with the debug key of the computer. Never pick another one.
   - Below 50 known installs any key can be registered, first come, first served. The releases on GitHub had 59 downloads in total on
     2026-12-29, so waiting has no advantage.
   - If the fingerprint is missing, look under "other keys". That way needs a reason and Google may refuse it. Reason: "All public releases
     since 0.1.0 are signed with this key; another key would cut existing users off from updates."
   - If Google does not know the app yet, it shows "Add key" instead: paste the fingerprint, and no proof is needed.
3. "Upload APK" shows a short text, the snippet. Build the proof with it (next section) and upload it.
4. An email confirms the registration; "Package names" then shows "Registered".

### Proof that the key is yours

The snippet has to be in an APK signed with the release key. That APK is only for Google and never becomes a release. Build it in a copy, so
that the snippet cannot get into the repository or into `dist/`:

```
git clone ~/Documents/Projects/Android/plate-quest ~/platequest-proof
cd ~/platequest-proof
ln -s ~/Documents/Projects/Android/plate-quest/keystore.properties keystore.properties
nano app/src/main/assets/adi-registration.properties     # paste the snippet, nothing else
export JAVA_HOME=$(ls -d ~/.local/share/jdk/jdk-21*) ANDROID_HOME=~/Android/Sdk
./gradlew :app:assembleRelease
unzip -p app/build/outputs/apk/release/app-release.apk assets/adi-registration.properties
~/Android/Sdk/build-tools/36.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

The last two commands must show the snippet and the fingerprint above. Upload `app/build/outputs/apk/release/app-release.apk`, and delete
`~/platequest-proof` once the registration is confirmed.

## Afterwards

- Releases go on as before, with the same key. A further key would have to be registered separately, with the same proof.
- Installing with `adb` works without registration, so debug builds are not affected.
- For Google Play later: a Play Console account can also manage apps distributed outside Play. Google does not say what happens to an existing
  registration in the Android Developer Console.

## Text for the README until then

Add it only when the rule applies to APKs in Germany **and** the app is not registered yet:

> Android installs apps from unregistered developers, and their updates, only after you have allowed it once: *Settings, System, Developer options, Allow
> apps from unverified developers*, which takes a restart and a day of waiting. Installing with `adb` works without it.

## Sources, read on 2026-12-29

- Schedule: [announcement of 2026-11-19](https://developer.android.com/blog/posts/android-developer-verification-2027),
  [overview](https://developer.android.com/developer-verification/guides)
- Account: [signing up](https://support.google.com/android-developer-console/answer/16604405),
  [choosing a plan](https://support.google.com/android-developer-console/answer/16640817),
  [required information](https://support.google.com/android-developer-console/answer/16640818),
  [documents for Germany](https://support.google.com/android-developer-console/answer/16501669?co=GENIE.CountryCode%3DDE)
- Package name: [registration and proof](https://support.google.com/android-developer-console/answer/16640821),
  [fingerprint](https://support.google.com/android-developer-console/answer/16641489)
- Without registration: [FAQ](https://developer.android.com/developer-verification/guides/faq),
  [allowing unverified apps](https://support.google.com/android/answer/17588095)
