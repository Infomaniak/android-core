# Infomaniak Android Core library

Infomaniak Core is a modular Android library used across multiple projects.
It can be consumed locally using **Gradle Composite Builds**, enabling fast development
without publishing artifacts, while still supporting the historical **Legacy** module.

## Overview

This repository contains:

* The **new modular Core**, designed to be consumed via **composite builds**
* The **Legacy** module, kept for backward compatibility
* Shared resources, models, and networking utilities

The composite build integration is powered by the Gradle **Settings plugin**:

```
com.infomaniak.core.composite.CoreCompositePlugin
```

📘 For advanced configuration and exact dependency mapping rules,
**refer to the KDoc
of [CoreCompositePlugin](build-logic/composite/src/main/kotlin/com/infomaniak/core/composite/CoreCompositePlugin.kt).**

## Installation (Composite Build – recommended)

Import the project as a git sub-module in the root folder of your project

To use the **new Core with composite build**, you must update the **host project’s**
`settings.gradle.kts`.

### 1️⃣ Include Core build logic

```kotlin
pluginManagement {
    includeBuild("Core/build-logic")
}
```

> [!IMPORTANT]
> The Core composite plugin is provided by Core’s build logic.

### 2️⃣ Apply the Core composite plugin

In `settings.gradle.kts`:
```kotlin
plugins {
    id("com.infomaniak.core.composite")
}
```

Once applied:

* Core is included as a **composite build**
* All `com.infomaniak.core:*` dependencies are automatically substituted
* Core modules are resolved as **local Gradle projects**

## Using Core modules

Core modules are declared using **Maven coordinates**, but resolved locally. These maven coordinates can be found inside [core.versions.toml](gradle/core.versions.toml).

```kotlin
dependencies {
    implementation(core.infomaniak.core.common)
    implementation(core.infomaniak.core.twofactorauth.front)
}
```

📘 The full mapping logic (module name → project path) is documented in the
**KDoc of [com.infomaniak.core.composite.CoreCompositePlugin](build-logic/composite/src/main/kotlin/com/infomaniak/core/composite/CoreCompositePlugin.kt)**.

## Legacy module support (build-time)

The composite plugin also supports the **Legacy** module located inside Core.

### Enable Legacy

In `settings.gradle.kts` of the host project:

```kotlin
include(":Core:Legacy")
```

### Use Legacy

```kotlin
dependencies {
    implementation(project(":Core:Legacy"))
}
```

📘 All Legacy-related rules and behavior are documented in the plugin KDoc.

## Legacy runtime initialization

Init the `InfomaniakCore` object in `MainApplication` and configure it like this :

```kt
InfomaniakCore.init(
    this,
    BuildConfig.VERSION_NAME,
    BuildConfig.API_APP_TOKEN,
    BuildConfig.VERSION_CODE,
    BuildConfig.DEBUG
)
```

You'll be able to call the method `getHeaders()` everywhere in your app, as long as you've initialized the InfomaniakCore library in
`MainApplication`. Like this example :

```kt
val request = Request.Builder()
    .url(url)
    .headers(getHeaders())
    .post(requestBody)
    .build()
```

## Migrating remaining Legacy utilities

Add the corresponding modern module dependency before changing imports. These helpers do not depend on Legacy.

| Legacy API | Modern import / migration |
|---|---|
| `UtilsUi.openUrl(url)` | Import `com.infomaniak.core.common.extensions.openUrl` and call `context.openUrl(url, openInNewTask = true)` to retain Legacy's `FLAG_ACTIVITY_NEW_TASK`, including from application/service contexts. The modern default remains `false`. |
| `Context.startAppSettingsConfig()`, `Context.openAppNotificationSettings()` | Use `Activity.openAppSettings()` and `Activity.openAppNotificationSettings()` from `com.infomaniak.core.common.extensions` (`com.infomaniak.core:Common`). Both require an `Activity` and preserve the original intents without adding `FLAG_ACTIVITY_NEW_TASK`. |
| `Activity.requestPermissionsIsPossible(permissions)` | Use `Activity.shouldShowPermissionRationaleForAll(permissions)` from `com.infomaniak.core.common.extensions` (`com.infomaniak.core:Common`). Returns `true` if Android recommends a rationale for every permission or the array is empty. It does not check whether a permission request can be launched. |
| `safeNavigate(resId, ..., currentClassName = ...)` | `com.infomaniak.core.fragmentnavigation.navigateWithLegacyCurrentClassName` is a deprecated compatibility bridge. Keep the arguments unchanged. Prefer `safelyNavigate` from the actual current destination when possible. |
| `NotificationUtilsCore.buildNotification(channelId, icon, title, description)` | `com.infomaniak.core.notifications.buildNotification`, returning a customizable `NotificationCompat.Builder` without requiring an intent or icon color. |
| `NotificationUtilsCore.PENDING_INTENT_FLAGS` | `com.infomaniak.core.notifications.PENDING_INTENT_FLAGS` (immutable + update-current). Remove `NotificationUtilsCore` inheritance after migrating all its members. |
| `Fragment.safeBinding()` | `com.infomaniak.core.fragmentnavigation.safeBinding`; writable delegate, cleared at view destruction, fails on reads before assignment or after destruction. Assignments made while no view is being created or alive (e.g. late async callbacks) are ignored. |
| `View.showKeyboard()`, `View.hideKeyboard()`, `Dialog.showKeyboard()` | `com.infomaniak.core.ui.view.extension.showKeyboard` / `hideKeyboard` in `Ui:View`. |
| `String.removeAccents()` | `com.infomaniak.core.common.extensions.removeAccents`; preserves Legacy's NFD + combining-diacritical-mark removal (not general transliteration). |
| `Utils.createRefreshTimer(milliseconds, onTimerFinish)` | `com.infomaniak.core.common.createRefreshTimer` in `com.infomaniak.core:Common`; returns an unstarted `CountDownTimer` with the same 600 ms default. Keep the existing `start()` and `cancel()` calls. |
| `Utils.getDefaultAcceptedLanguage()` | `com.infomaniak.core.network.utils.Utils.getDefaultAcceptedLanguage` in `Network`; returns the first supported language from the adjusted locale list, or `en`. This is not the HTTP `Accept-Language` header. |
| `Intent.hasSupportedApplications(context)` | `com.infomaniak.core.common.extensions.hasSupportedApplications` in `Common`; retains package-manager resolution and its package-visibility limits. |
| `String.toEnumOrThrow<T>()` | Kotlin's `enumValueOf<T>(value)` needs no Core module and requires an exact enum name. Audit call sites that accept lowercase or mixed-case input and explicitly map their input format before migrating; do not rely on Legacy's implicit case conversion. |
| `Activity.lockOrientationForSmallScreens()` | `com.infomaniak.core.common.extensions.lockOrientationForSmallScreens` in `Common`; preserves the physical-size threshold and leaves the existing orientation unchanged when the screen does not qualify. |
| `SingleLiveEvent<T>` | `com.infomaniak.core.livedata.SingleLiveEvent` in the dedicated `LiveData` module (`com.infomaniak.core:LiveData`), so Common stays free of LiveData. Deprecated, migration only: preserves constructors, `call()`, single-consumer lifecycle observation, and non-replay of consumed events. Use Flow for new code. |
| `DividerItemDecorator(divider, shouldIgnoreView)` | Add `com.infomaniak.core:RecyclerView` and import `com.infomaniak.core.recyclerview.DividerItemDecorator`. Constructor arguments and rendering are unchanged. The Legacy import still works but is deprecated. |

`currentClassName` in Legacy replaces the **observed** destination: if non-null, it is compared only
to the receiver fragment's class name. In contrast, `safelyNavigate(substituteClassName = ...)`
replaces the **expected** class and still checks the actual destination. Do not substitute these
parameters mechanically. The deprecated bridge intentionally retains the former behavior without
weakening either modern `safelyNavigate` overload. It does not catch invalid navigation actions.

Confirmed migration consumers include kDrive's `Context.openSupport`, `FileListFragment`, `FileInfoActionsBottomSheetDialog`,
`MainViewModel`, `FileController`, and `NotificationUtils`; and kMail's `NavigationExt`,
`EncryptionUtils.onReadMoreClicked`, `InputAlertDialog`, and `NotificationUtils`. Apps must update their pinned Core revision separately.
This does not remove all remaining Legacy dependencies or resources from either app.

### Confetti

Confetti has moved from `Legacy/Confetti` to the standalone `Ui/View/Confetti` module.
It uses the shared Android library configuration and does not depend on Legacy.
Animation APIs and dimension resource names are unchanged, but the module path and package have changed.

After updating the app's pinned Core revision:

1. Replace `implementation(project(":Core:Legacy:Confetti"))` with
   `implementation(core.infomaniak.core.ui.view.confetti)` (equivalently,
   `implementation("com.infomaniak.core:Ui.View.Confetti")`).
2. Remove `":Core:Legacy:Confetti"` from the host's `settings.gradle.kts` includes.
   The composite plugin resolves the new module automatically; no replacement include is needed.
3. Replace the `com.infomaniak.core.legacy.confetti` package prefix with
   `com.infomaniak.core.ui.view.confetti` in imports, including `CommonConfetti`, `ConfettiSource`,
   `R`, and any `confetto` classes.

Keep `":Core:Legacy"` included if the app still uses other Legacy APIs.

### Loader views

`LoaderTextView`, `LoaderCardView`, and `LoaderImageView` are available in the standalone `Ui/View/Loader` module.
They render and animate like the Legacy versions and do not depend on Legacy. The module owns the `loader_corner`
and `loader_useDarkColor` attributes and the `loaderDefault` and `loaderDarkerDefault` colors (including their night
values). As in Legacy, only `LoaderTextView` reads `loader_corner` and `loader_useDarkColor`; `LoaderCardView` and
`LoaderImageView` ignore them.

Legacy now depends on this module: its `LoaderTextView`, `LoaderCardView`, and `LoaderImageView` are deprecated
subclasses of the module classes, so existing layouts keep inflating them with the same behavior. The loader attributes and colors are no longer
declared by Legacy, so `com.infomaniak.core.legacy.R` no longer exposes them.

To migrate:

1. Add `implementation(core.infomaniak.core.ui.view.loader)` (equivalently,
   `implementation("com.infomaniak.core:Ui.View.Loader")`). The composite plugin resolves it automatically.
2. Replace `com.infomaniak.core.legacy.views.LoaderTextView`, `LoaderCardView`, and `LoaderImageView` with
   `com.infomaniak.core.ui.view.loader.LoaderTextView`, `LoaderCardView`, and `LoaderImageView` in Kotlin imports
   and XML layouts.
3. Replace any `com.infomaniak.core.legacy.R.color.loader*`, `R.attr.loader_*`, or `R.styleable.LoaderTextView*`
   references with their `com.infomaniak.core.ui.view.loader.R` equivalents. XML references (`@color/loaderDefault`,
   `app:loader_corner`, …) need no change.

`LoaderAdapter` and `item_loading` are not part of this module.

## What does Core contain?

* Modules with shared code (extensions, helpers, features, etc.)
* Infomaniak base colors
* Common string resources
* Data models

## Documentation

* **Core composite integration**:
  [com.infomaniak.core.composite.CoreCompositePlugin](build-logic/composite/src/main/kotlin/com/infomaniak/core/composite/CoreCompositePlugin.kt)
  (KDoc)

This class documents:

* Dependency substitution rules
* Module name mapping
* Custom Core root paths
* Legacy integration behavior

## License

    Copyright 2021-2025 Infomaniak Network SA

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
