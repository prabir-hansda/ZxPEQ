# Publishing ZxPEQ to F-Droid & IzzyOnDroid

ZxPEQ is prepared for open-source Android app stores (MIT license, zero proprietary blobs, `dependenciesInfo` disabled, minimal permissions, and Fastlane store metadata included).

## Option 1: IzzyOnDroid (Fastest — usually 1–3 days)
IzzyOnDroid is a popular F-Droid-compatible repository that pulls signed APKs directly from your GitHub Releases:
1. Open https://gitlab.com/IzzyOnDroid/repo/-/issues/new
2. Submit a new app request pointing to `https://github.com/prabir-hansda/ZxPEQ` (`com.zxpeq.app`).
3. IzzyOnDroid automatically tracks new GitHub Releases and serves them inside the F-Droid client!

## Option 2: Official F-Droid Repository
Official F-Droid builds APKs from source on F-Droid's servers:
1. Fork https://gitlab.com/fdroid/fdroiddata
2. Copy `fdroid/com.zxpeq.app.yml` into `metadata/com.zxpeq.app.yml`
3. Open a Merge Request following F-Droid's contribution guidelines.
*(Note: Official F-Droid policy flags in-app GitHub self-updaters as an `UpdateCheck`/`AntiFeature` or asks to disable self-update in F-Droid builds; IzzyOnDroid allows keeping GitHub Releases auto-update as-is.)*

## Option 3: Instant Auto-Updates with Obtainium
Users can install **Obtainium** and paste:
`https://github.com/prabir-hansda/ZxPEQ`
to receive instant push updates whenever a new GitHub Release is published.

## About Google Play Protect Warnings
- `v3.9.0` switches from the generic Android Debug certificate to a proper **4096-bit RSA release keystore** (`CN=Prabir Hansda, O=ZxPEQ, C=IN`) and removes overbroad permissions (`SYSTEM_ALERT_WINDOW`, `QUERY_ALL_PACKAGES`, `BLUETOOTH_SCAN`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`).
- For newly sideloaded APKs outside Google Play, Play Protect may still display a standard "Scan app / Unknown developer" prompt until the APK builds reputation or you submit a free Play Protect appeal at:
  https://support.google.com/googleplay/android-developer/contact/protectappeals
