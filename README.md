# OpenWind Android App

Android client for OpenWind, a workflow and ticketing platform. Sign in, see
your dashboard, and create, update and track tickets from your phone.

Built with Kotlin and Jetpack Compose (Material 3).

> **Status:** early version (1.0). Some screens still show sample data; see
> the table below.

## Features

| Screen | Data |
| --- | --- |
| Login (Zitadel, OAuth 2.0 / OpenID Connect with PKCE) | Live |
| Dashboard and My Tickets | Live |
| Records: list, details | Live |
| Tickets: create, update, status changes, comments, child tickets | Live |
| Workflows: list, details | Sample data |
| Analytics | Sample data |
| Register | Form only; does not create an account yet |

## Requirements

- Android Studio with JDK 17 or newer
- Android SDK Platform 36
- A device or emulator running Android 7.0 (API 24) or newer
- An OpenWind server and its Zitadel login server

## Build and run

```bash
git clone https://github.com/bikash-barnwal/OpenWind-Android-app.git
cd OpenWind-Android-app
./gradlew assembleDebug
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

Android Studio creates `local.properties` with your SDK path when you open the
project. For command-line builds, set `ANDROID_HOME` instead.

To install on a connected device:

```bash
./gradlew installDebug
```

## Connect to your server

On the login screen, open **Auth & Server Settings** and set:

| Setting | Meaning |
| --- | --- |
| Zitadel Issuer URL | Address of your login server |
| Zitadel Client ID | ID of the app registered in Zitadel |
| OpenWind API Base URL | Address of your OpenWind server |
| OAuth Redirect URI | Must match the one registered in Zitadel |

The defaults are in
[`AuthConfig.kt`](app/src/main/java/com/openwind/app/core/auth/config/AuthConfig.kt).

### Local development

The app expects Zitadel on port 8080 and the OpenWind API on port 3000.

- **Emulator:** choose the **Emulator (10.0.2.2)** preset.
- **Physical device over USB:** run the commands below, then choose the
  **Localhost (ADB)** preset.

```bash
adb reverse tcp:8080 tcp:8080
adb reverse tcp:3000 tcp:3000
```

## Tests

```bash
./gradlew testDebugUnitTest
```

## Project structure

```
app/src/main/java/com/openwind/app/
├── core/       Login, API clients, repositories, navigation, theme
└── feature/    One package per screen: login, dashboard, record, ticket, ...
```

## Security note

The current network configuration allows unencrypted HTTP so that local servers
work. Use HTTPS for any real server, and restrict HTTP in
[`network_security_config.xml`](app/src/main/res/xml/network_security_config.xml)
before a production release.

## License

[MIT](LICENSE)
