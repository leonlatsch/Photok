![Photok](fastlane/metadata/android/en-US/images/featureGraphic.jpg)

[![GitHub release](https://img.shields.io/github/v/release/leonlatsch/Photok.svg?logo=github&label=GitHub)](https://github.com/leonlatsch/Photok/releases/latest)
[![Google Play](https://img.shields.io/endpoint?color=green&logo=google-play&logoColor=white&url=https%3A%2F%2Fplay.cuzi.workers.dev%2Fplay%3Fi%3Ddev.leonlatsch.photok%26l%3DGPlay%26m%3D%24version)](https://play.google.com/store/apps/details?id=dev.leonlatsch.photok)
[![F-Droid](https://img.shields.io/f-droid/v/dev.leonlatsch.photok.svg?logo=f-droid&label=F-Droid)](https://f-droid.org/packages/dev.leonlatsch.photok/)
[![IzzyOnDroid](https://img.shields.io/f-droid/v/dev.leonlatsch.photok.svg?logo=f-droid&label=IzzyOnDroid&baseUrl=https%3A%2F%2Fapt.izzysoft.de%2Ffdroid)](https://apt.izzysoft.de/fdroid/index/apk/dev.leonlatsch.photok)
![GitHub Workflow Status](https://img.shields.io/github/actions/workflow/status/leonlatsch/Photok/ci.yml?branch=main)
[![GitHub](https://img.shields.io/github/license/leonlatsch/Photok)](./LICENSE)
![Maintenance](https://img.shields.io/maintenance/yes/2026)
![Twitch Status](https://img.shields.io/twitch/status/leonlatsch?style=flat&logo=twitch)
![Subreddit subscribers](https://img.shields.io/reddit/subreddit-subscribers/photok?style=flat)

Private photo vault to hide photos and videos with strong on-device encryption.

## About

Photok is a secure private photo vault for Android that helps you hide photos and videos using strong AES-256 encryption.
It protects sensitive media in an encrypted gallery and keeps your private memories safe on your own device.

All files are encrypted locally and only decrypted in memory while you use the app. No cloud upload is required.

Photok is open source, ad-free, and built with a privacy-first philosophy. It is developed by me (Leon) and public volunteers.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" width="24%" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" width="24%" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg" width="24%" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.jpg" width="24%" />
</p>

## Download

Photok is available on Google Play and F-Droid. Aswell as some alternatives. On iOS, get it from the App Store.

[<img src="https://play.google.com/intl/en_us/badges/images/generic/en_badge_web_generic.png"
      alt="Download from Google Play"
      height="80">](https://play.google.com/store/apps/details?id=dev.leonlatsch.photok)
[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png"
      alt="Get it on F-Droid"
      height="80">](https://f-droid.org/packages/dev.leonlatsch.photok/)
[<img src="https://raw.githubusercontent.com/andOTP/andOTP/master/assets/badges/get-it-on-github.png"
      alt="Get it on GitHub"
      height="80">](https://github.com/leonlatsch/Photok/releases/latest)
[<img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png"
      alt="Get it on IzzyOnDroid"
      height="80">](https://apt.izzysoft.de/fdroid/index/apk/dev.leonlatsch.photok)
[<img src="https://developer.apple.com/assets/elements/badges/download-on-the-app-store.svg"
      alt="Download on the App Store"
      height="54">](https://apps.apple.com/app/id6824465126)

## Features

- Import photos and videos from your gallery
- Organize private media into albums
- Export files anytime
- Create and restore encrypted backups
- Unlock your vault with fingerprint authentication
- Share media directly to the vault
- Option to hide the app icon
- Automatically delete original files after import

## Privacy-Focused Design

Photok is designed for people who want real control over their private photos and videos.
Encryption happens on your device, and imported files are only decrypted in memory while the app is in use.

Photok can use minimal privacy-friendly analytics to improve stability and user experience.
These analytics are never used for advertising or cross-app tracking.

## Translations
Photok is available in the following languages.
<!-- BEGIN-TRANSLATIONS -->
![English](https://img.shields.io/badge/English-blue)
![Arabic](https://img.shields.io/badge/Arabic-blue)
![Chinese (China)](https://img.shields.io/badge/Chinese%20(China)-blue)
![Dutch](https://img.shields.io/badge/Dutch-blue)
![French](https://img.shields.io/badge/French-blue)
![German](https://img.shields.io/badge/German-blue)
![Indonesian](https://img.shields.io/badge/Indonesian-blue)
![Italian](https://img.shields.io/badge/Italian-blue)
![Portuguese (Brazil)](https://img.shields.io/badge/Portuguese%20(Brazil)-blue)
![Russian](https://img.shields.io/badge/Russian-blue)
![Spanish](https://img.shields.io/badge/Spanish-blue)
![Swedish](https://img.shields.io/badge/Swedish-blue)
![Turkish](https://img.shields.io/badge/Turkish-blue)
![Urdu (India)](https://img.shields.io/badge/Urdu%20(India)-blue)
<!-- END-TRANSLATIONS -->

Initial texts are hand picked for English and German. The rest is machine translated.
Contributors from the community then review and fix these machine translations on demand.

> You want to help translating Photok? See [CONTRIBUTING](CONTRIBUTING.md#Translations)

## Differences Between Google Play and FOSS

Photok is distributed in two variants: **Google Play** and **FOSS** (F-Droid, GitHub, IzzyOnDroid).
The core app is identical, but some features differ due to platform requirements and privacy expectations.

| Feature | Google Play | FOSS |
| --- | --- | --- |
| **Telemetry** | Enabled by default (can be disabled in settings) | Disabled by default (can be enabled in settings) |
| **Telemetry opt-in prompt** | No prompt shown | Shown once after first unlock |
| **In-App Review** | Requested after usage milestones | Not available |
| **Photok Pro** | Available as an optional add-on | Not available |

> **Why is telemetry off by default on FOSS?** F-Droid flags apps that transmit data without explicit opt-in as having the *Tracking* anti-feature. No data is ever transmitted unless the user has actively opted in.

## Photok Pro

Photok Pro is an optional add-on for the Google Play version of Photok. It unlocks additional features while supporting ongoing development and helping me build more features for Photok.

The FOSS will stay true to its name and continue to be free open source software.

- No ads
- No payments
- Fully open source under the same Apache 2.0 License.

## Community

### Contributors

<a href="https://github.com/leonlatsch/Photok/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=leonlatsch/Photok"  alt="Photok Contributors"/>
</a>

## Related Tools

[![RecWare-Photok](https://github-readme-stats.vercel.app/api/pin/?username=Blk-S-Bellamy&repo=RecWare-Photok&show_owner=true&theme=transparent)](https://github.com/Blk-S-Bellamy/RecWare-Photok)

LICENSE
=======

    Copyright 2020-2026 Leon Latsch

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

        http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.

**Legal Notice**

Google Play and the Google Play logo are trademarks of Google LLC
