# Release 1.2.0 (versionCode 153)

Use Git Bash from the project root on Windows. Prerequisites: Python 3, Git, GitHub
CLI authenticated for origin, Android SDK, Java 17, original signing keystore.
The migration package is intentionally separate from regular ZIP updates because
a copy-only updater cannot remove obsolete paths.

1. Run the migration in preview mode, then apply it (see package README).
2. Build: `(cd android && bash ./gradlew :app:assembleDebug)`.
3. Run `python gpt/tests/rag_sql_test.py`, then the device acceptance plan
   `gpt/tests/RAG-acceptance-beta22.md`; additionally verify all built-in pets,
   themes, widgets, contact/library/journal screens and update compatibility.
4. Check `CREDITS.md`: Softpaw sprites and some sounds have unverified rights.
   Verify or replace those assets before public distribution. Do not blindly
   assert the check is complete.
5. Review `git status --short`, `git diff --stat`, and `bash scripts/publish.sh --dry-run`.
6. Only after the checks: `export SHHDULE_RELEASE_CHECKED=1`, then
   `bash scripts/publish.sh`. Type `PUBLISH` to confirm.

The existing publication workflow builds the exact selected Git tree, signs and
verifies the release APK, compares its certificate with 1.1.1 (downloaded from
GitHub, or provide `SHHDULE_PREVIOUS_APK` pointing to the official APK), commits
changes, atomically pushes main and tag and uploads the APK to a draft release
before publishing. Notes are read from `docs/releases/1.2.0.md`. It refuses
diverged history and an already published tag. Do not force push.

`SHHDULE_KEYSTORE` defaults to `~/shh-schedule.jks`, `SHHDULE_KEY_ALIAS` to
`shh-schedule`. Enter passwords at the prompt; do not add signing keys or
passwords to Git. Local `gpt/`, design drafts and old archives are excluded from
the public commit. No public release has been performed by the migration.
