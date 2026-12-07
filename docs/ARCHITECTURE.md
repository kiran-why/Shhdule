# Shhdule — architecture

The Android app is a single Gradle module (`android/app`), native Kotlin / Android Views.
The package ID and Kotlin package declarations are intentionally unchanged; subdirectories
organize source files by responsibility, not Gradle module boundaries.

```
android/app/src/main/
  java/org/example/rsreuwidget/
    MainActivity.kt       # activity lifecycle and shared UI state
    ai/
      chat/              # messages, transport, prompt routing
      rag/               # ingestion, SQLite, OCR, vectors
      persona/           # persona definitions
      memory/            # manual notes and triggers
      help/              # app-help retrieval
      settings/          # provider configuration and usage
      export/ web/ format/
    ui/
      common/ navigation/ settings/
      assistant/         # chat, library, export, settings, memory
      themes/            # theme editor, image import
      schedule/ tasks/ makeups/
      contacts/ library/ journal/ campus/ games/
    pets/
      core/              # sprite display, catalog, movement
      custom/            # private storage of user pets
      tux/ dino/         # special behaviors
    themes/
      core/              # theme definitions and palette
      custom/            # custom theme/background storage
      shhware/ softpaw/ scenes/
    schedule/
      sources/ storage/ model/ time/ links/ tasks/ makeups/
    contacts/ library/ journal/ campus/
    widgets/ workers/ terminal/ settings/ effects/ games/
  assets/
    pets/<key>/<action>.png  # each built-in sprite family in its own folder
    pets/licenses/           # original notices
    assistant/app-help.md    # single current help asset
    fonts/ licenses/ ocr/
  feature-res/
    pets/<key>/res/         # Android drawables/audio per pet
    themes/<key>/res/       # theme-specific Android resources
  res/                     # shared Android resources and layouts
```

Android resource filenames and R.* identifiers are preserved. The Gradle main source
set explicitly includes each `feature-res` resource root. Do not put arbitrary nested
directories under `res/drawable*`; Android resource directories have a prescribed format.
`assets/pets` uses relative paths instead of R identifiers. Custom user assets remain
in private app storage, with the original preference keys.

## Where to change things

- New built-in pet: `pets/core/PetCatalog.kt`, `assets/pets/<key>/`; special actions under `pets/tux/` or another feature directory.
- Theme definitions: `themes/core/Theme.kt`; customization: `themes/custom/`, `ui/themes/`.
- Menu icons: `ui/common/InterfaceIcons.kt`, `ui/navigation/`, shared `res/drawable*`; user icons are theme-local.
- Contacts, library, journal screens: `ui/contacts/ContactsScreen.kt`, `ui/library/LibraryScreen.kt`, `ui/journal/JournalScreen.kt`; repositories in corresponding backend folders.
- Assistant: `ai/chat/AssistantPrompt.kt`, `ai/persona/AiPersona.kt`, `ai/rag/RagLibrary.kt`, `ui/assistant/`.
- Release: `scripts/publish.sh`; version in `android/app/build.gradle.kts`.
- Tests and private agent context: `gpt/` (local, not auto-published).

Keep closely related helpers together. Split by coherent responsibility, not by function
count; do not create one-file-per-trivial-helper. Future changes should gradually separate
large stateful classes (`CatView`, `AiChat`, `RagScreen`) with Android regression tests.

Legacy source copies, old APKs, design drafts and superseded bundled help are not runtime
inputs. Migration keeps originals outside the repository instead of deleting them permanently.
