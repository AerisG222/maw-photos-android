# AGENTS.md

## Project Overview
MawPhotos is an Android application that allows users to view photos and videos from a variety of categories.

## Key Guidelines for Agents
1. **Compose First**: adhere to modern Jetpack Compose best practices.
2. **Material 3**: The app uses Material 3. Look for ways to use Material 3 Expressive components where appropriate.
3. **Preview**: Create @Preview functions for your Composables to ensure they render correctly.
4. Place all business logic in ViewModels.
5. Always follow official architecture recommendations, including use of a layered architecture. Use a unidirectional data flow (UDF), ViewModels, lifecycle-aware UI state collection, and other recommendations.

## Code map
Single app module `MaWPhotos/` (package `us.mikeandwan.photos`) plus `baselineprofile/`.
- `data/` - `api` (Retrofit), `database` (Room, schemas exported to `MaWPhotos/schemas`), `datastore` (user preferences), `repository`.
- `domain/` - `models` and `services` shared across screens (e.g. `MediaListService` behind the pagers).
- `ui/` - `screens/<area>` (Route + Screen + ViewModel), shared `components`, `navigation` (Navigation 3), `widgets` (Glance).
- `di/` - Hilt modules. Inject `@IoDispatcher` / `@ApplicationScope` from `CoroutinesModule` rather than using `Dispatchers.IO` or ad-hoc scopes, so tests can substitute them. Classes Hilt can't inject (Glance widgets, receivers) use an `@EntryPoint` - see `ui/widgets/RefreshWidgetAction.kt`.
- Flavors: `development` (dev servers, trusts the dev CA) and `production`.

More docs: `README.md` (emulator setup, git hooks, baseline profiles), `docs/web-parity.md` (what differs from the web app and why).

## Verifying changes
- Run `./gradlew check` (what CI runs) before calling a change clean; fix formatting with `./gradlew :MaWPhotos:ktlintFormat`.
- Faster loop: `./gradlew :MaWPhotos:testDevelopmentDebugUnitTest` for JVM tests. The Room migration tests are instrumented and not part of `check`: `./gradlew :MaWPhotos:connectedDevelopmentDebugAndroidTest` (needs a device or emulator).
- Kotlin formatting is enforced by the `ktlintCheck` task, not spotless - spotless only fixes whitespace, so `spotlessCheck` passes on misindented code. See the comment in the root `build.gradle.kts`.

## Testing on the emulator
- Large photos in the pager can intermittently stay blank on the x86_64 emulator (API 34), with `HeifDecoderImpl: decode: videoFrame is a nullptr` in logcat, while the same photos work on a real device. On its own that is not a regression. When verifying pager changes there, go by the title and the `n / total` counter and say the image itself was not confirmed. A blank photo on a real device *is* a bug.
