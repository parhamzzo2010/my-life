# MyLife

برنامهٔ اندروید فارسی برای برنامهٔ هفتگی، پول، یادگیری، خرید، خواب و مرور هفتگی.
Kotlin, Jetpack Compose, Room, Hilt, Navigation Compose. minSdk 24, targetSdk 36.

## Build status
This source has **not yet been compiled as an Android app** (no Android SDK was available where it was written).
The first GitHub Actions run is the first real build. If it fails, copy the first `e:` / `error:` lines from the log.

## Upload to GitHub

Create a new **private** repository (the signing key is inside the project).

### From a computer (Git installed)
Unzip, then inside the `MyLife` folder:

    git init -b main
    git add -A
    git commit -m "MyLife"
    git remote add origin https://github.com/YOUR_NAME/YOUR_REPO.git
    git push -u origin main

### From a phone browser
1. When creating the repository, tick "Add a README file".
2. Add file > Upload files > choose `MyLife.zip` > Commit.
3. Code > Codespaces > Create codespace on main. In its terminal run:

       unzip -o MyLife.zip && cp -a MyLife/. . && rm -rf MyLife MyLife.zip
       git add -A && git commit -m "Add MyLife" && git push

## Get the APK
Repository > **Actions** > **Build APK** > latest run > **Artifacts** > `MyLife-apk`.
Download it, unzip, and install `MyLife.apk` (allow installs from that source).
On the runner the file is at `app/build/outputs/apk/release/app-release.apk`.

## Local build
Open the folder in Android Studio (JDK 17+), or run `./gradlew assembleRelease`.
The Vazirmatn font is added only by the workflow; for a local build copy `Vazirmatn-Regular.ttf` and
`Vazirmatn-Bold.ttf` into `app/src/main/assets/fonts/`, otherwise the phone's own font is used.

## Structure
    app/src/main/java/ir/mylife/app/
      domain/  models, Persian calendar, money and sleep rules, backup format, repository interfaces
      data/    Room entities, DAO, repository implementations, Hilt modules
      ui/      theme, shared components, bottom navigation, screens with their ViewModels

## Recent UI updates
- Floating rounded bottom navigation; primary sections are directly accessible and secondary sections are grouped under «بیشتر».
- Smooth fade/slide page transitions and animated selected-tab feedback.
- Optional Jalali app-date override in Settings; the Android system clock is never changed.

## Data rules
- Moving money into savings is not an expense. Savings can never go below zero.
- Purchases are never counted in reports; only the linked expense is, so nothing is counted twice.
- A transaction's week and month come from its date.
- Before restore, import or erase, one safety copy of the current data is kept inside the app.
- Database version 1. Add a Room `Migration` for every later schema change.
- Keep `keystore/mylife.jks`: the same key is needed to update the app without losing data.
