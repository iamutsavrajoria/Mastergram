<p align="center"><img src=".github/icon.svg" width="128" alt="Instagram* icon"></p>

<h1 align="center">Instagram*</h1>

<p align="center"><b>A calmer Instagram for Android: hide what distracts you and download what you like.</b></p>

<p align="center">
  <a href="https://github.com/iamutsavrajoria/mastergram/actions/workflows/build-apk.yml"><img src="https://img.shields.io/github/actions/workflow/status/iamutsavrajoria/mastergram/build-apk.yml?branch=main&style=for-the-badge&label=build" alt="Build status"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-e07b39?style=for-the-badge" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/android-9%2B-2a7f8f?style=for-the-badge&logo=android&logoColor=white" alt="Android 9 or later">
  <a href="https://github.com/iamutsavrajoria/mastergram/stargazers"><img src="https://img.shields.io/github/stars/iamutsavrajoria/mastergram?style=for-the-badge&color=2a7f8f" alt="Stars"></a>
</p>

---

## About

Instagram* is a personal mod by
[Utsav Rajoria](https://github.com/iamutsavrajoria)
([Instagram](https://www.instagram.com/iamutsavrajoria/)). It patches the
official Instagram app, so you keep your messages and friends and switch off the
parts that waste your time.

This is an unofficial mod, not made or endorsed by Instagram or Meta. It breaks
Instagram's terms of use, so your account could be restricted. Use it at your
own risk.

## Features

| Area | What you get |
|------|--------------|
| Downloads | Save posts, Reels and stories, with a choice of quality where Instagram offers it |
| Blocked surfaces | Hide the feed, Reels, Explore, stories, ads, suggestions, comments and more |
| Unlock timer | Set when blocked surfaces can be used again |
| Feed | Show only accounts you follow |
| Navigation bar | Choose the bottom bar icons |
| Landing page | Choose where the app opens |
| Chats first | Messages become the main page, with stories on top |
| Privacy | Block telemetry, hide read receipts, typing and story views |
| Display | Glass theme, grayscale, force dark, hide popups |

## Install

| | |
|---|---|
| Instagram version | 458.0.0.58.163 |
| Phone | Android, 64-bit ARM |
| App ID | `com.mastergram.android` |

No APK is published here: it would contain Instagram's own code, which is not
ours to share. [Build your own](#build), then open `Instagram.apk` on your phone,
allow the install and log in.

It installs next to the official Instagram app. Settings open from the
Instagram* icon at the top of your profile, or by long-pressing the first
navigation bar icon.

The glass blur needs Android 12 or later and is off while battery saver is on.
There is no in-app updater. A newer Instagram version needs a new build.

## Build

Builds run on GitHub Actions. Nothing needs to be installed.

Fork this repository first. Create a signing key once, on any computer with Java:

```
keytool -genkeypair -keystore signing-key.p12 -storetype PKCS12 \
  -keyalg RSA -keysize 4096 -validity 10000 -alias key -dname CN=mod
base64 -w0 signing-key.p12
```

1. In **Settings → Secrets and variables → Actions**, add:
   - `SIGNING_KEY_B64`: the output of the second command
   - `SIGNING_PASSWORD`: the password you chose
2. In **Actions → Build APK**, choose **Run workflow**. A push to `main` that
   changes the code, `build.sh` or the workflow also starts it.
3. `Instagram.apk` appears in the draft release `private-build`.

The workflow downloads Instagram, checks that Meta signed it, applies the
patches, signs the result with your key and uploads it.

**Keep the key.** An APK signed with a different key cannot update the installed
app. **Keep the release a draft.** Publishing it makes the APK public.

## Project layout

| Path | Contents |
|------|----------|
| `patches/` | Patches applied to the Instagram APK (Kotlin) |
| `extensions/` | Code added inside the app (Java) |
| `build.sh` | Patches and signs an APK |
| `.github/` | The build workflow |
| `tests/` | Tests for the response filter: `python3 -m pytest tests` |

## Licence

Instagram* is free software under the [GNU GPLv3](LICENSE), with no warranty.
Copyright notices and attributions are in [NOTICE](NOTICE).
