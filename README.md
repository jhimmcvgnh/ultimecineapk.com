<div align="center">

  <h1>Cine Ultimate</h1>

  <p>
    Cine Ultimate Mobile — developed and maintained by <strong>Jimdev</strong>.
    <br />
    Copyright © 2026 Jimdev. All rights reserved.
  </p>

  [Repository](https://github.com/jhimmcvgnh/ultimecineapk.com) · [Copyright](./COPYRIGHT)

</div>

## Get Cine Ultimate

- [Repository & Releases](https://github.com/jhimmcvgnh/ultimecineapk.com/releases/latest)

## Build from source

```bash
git clone https://github.com/jhimmcvgnh/ultimecineapk.com.git
cd ultimecineapk.com
```

### Android

Android development requires Android Studio and the Android SDK.

```bash
./gradlew :androidApp:assembleFullDebug
```

### iOS

iOS development requires macOS and Xcode.

```bash
env NUVIO_IOS_DISTRIBUTION=full xcodebuild \
  -project iosApp/iosApp.xcodeproj \
  -scheme iosApp \
  -configuration Debug \
  -sdk iphonesimulator \
  -derivedDataPath build/ios-derived-full-simulator \
  CODE_SIGNING_ALLOWED=NO \
  build
```

The shared app is built with Kotlin Multiplatform and Compose Multiplatform.

## License

[GNU General Public License v3.0](./LICENSE)
