# AGENTS.md

## Project Overview
MawPhotos is an Android application that allows users to view photos and videos from a variety of categories.

## Key Guidelines for Agents
1. **Compose First**: adhere to modern Jetpack Compose best practices.
2. **Material 3**: The app uses Material 3. Look for ways to use Material 3 Expressive components where appropriate.
3. **Preview**: Create @Preview functions for your Composables to ensure they render correctly.
4. Place all business logic in ViewModels.
5. Always follow official architecture recommendations, including use of a layered architecture. Use a unidirectional data flow (UDF), ViewModels, lifecycle-aware UI state collection, and other recommendations.

## Verifying changes
- Run `./gradlew check` (what CI runs) before calling a change clean; fix formatting with `./gradlew :MaWPhotos:ktlintFormat`.
- Kotlin formatting is enforced by the `ktlintCheck` task, not spotless - spotless only fixes whitespace, so `spotlessCheck` passes on misindented code. See the comment in the root `build.gradle.kts`.

## Testing on the emulator
- Large photos in the pager can intermittently stay blank on the x86_64 emulator (API 34), with `HeifDecoderImpl: decode: videoFrame is a nullptr` in logcat, while the same photos work on a real device. On its own that is not a regression. When verifying pager changes there, go by the title and the `n / total` counter and say the image itself was not confirmed. A blank photo on a real device *is* a bug.
