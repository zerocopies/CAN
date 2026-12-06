# AppTrust (working name)

**Know what your apps *do*, not what they *ask*.**

An on-device agent that grades every installed app with a Data Rent Score:
does it earn what it takes? It reads Android's own access logs (AppOps +
UsageStats), never touches content, and never touches the network — the app
has no INTERNET permission and cannot phone home.

## Build

```bash
./gradlew :app:assembleDebug
```

Requires JDK 17 and an Android SDK with platform 35.

## Architecture

```
scan/     AppScanner — AppOps history + UsageStats, per-app behavior
score/    ScoreEngine — deterministic Data Rent Score (no ML, no network)
data/     Room store with the API-forward anonymized event schema
work/     ScanWorker — daily re-scan via WorkManager
ui/       Compose onboarding + report screens
```

## Principles

- Behavior, not declarations: scores are based on what apps did, not what
  they requested. When evidence is unavailable, copy says "may have", never "did".
- Nothing leaves the phone: no account, no cloud, no analytics.
- Smallest possible permission surface: one special access (usage access),
  justified in-app before the system prompt.
