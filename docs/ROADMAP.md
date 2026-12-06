# AppTrust — Product Audit & Roadmap

Granular audit of the idea: every feature the concept implies, grouped by
theme, marked by phase. Phases: **V1** (this MVP), **V2** (post-validation),
**V3/API** (the long-term play).

## A. Intelligence

| # | Feature | Phase | Status |
|---|---------|-------|--------|
| A1 | Behavior-vs-grant gap scoring (Data Rent Score) | V1 | ✅ built |
| A2 | Background-share detection ("the 3am test") | V1 | ✅ built |
| A3 | Hour-of-day access pattern (24h clock) | V1 | ✅ built |
| A4 | App size / "storage rent" | V1 | ✅ built |
| A5 | Score history per app (sparkline, daily snapshots) | V1 | ✅ built |
| A6 | Anomaly alerts: sudden score drop after app update (diff snapshots on PACKAGE_REPLACED) | V2 | ❌ |
| A7 | Category baselines ("contacts apps average 2 reads/mo; this does 40×") | V2 | ❌ |
| A8 | Peer comparison from anonymized fleet data ("vs. 10,000 phones") | V3 (API) | ❌ |
| A9 | On-device LLM written explanations | V2 | ❌ (deterministic templates now) |
| A10 | Risk stories ("this app can infer where you live and work") | V2 | ❌ |

## B. Actions & automation

| # | Feature | Phase | Status |
|---|---------|-------|--------|
| B1 | One-tap downgrade deep-link | V1 | ✅ |
| B2 | Uninstall intent | V1 | ✅ |
| B3 | Auto-downgrade with self-healing rollback | V2 | ❌ |
| B4 | Auto-Guard rules (notify + one-tap fix when unused app reads location while closed) | V2 | ❌ |
| B5 | Weekly digest notification (one number, worst mover) | V2 | ❌ |
| B6 | New-install auto-grading (monitor PACKAGE_ADDED, grade immediately) | V2 | ❌ |
| B7 | PWA/web replacement engine ("this app's website does the same with 0 permissions") | V3 | ❌ |
| B8 | Uninstall receipts (data reclaimed, access stopped) | V2 | ❌ |

## C. Trust & UX

| # | Feature | Phase | Status |
|---|---------|-------|--------|
| C1 | 4-screen onboarding with justification | V1 | ✅ |
| C2 | Tab navigation: Home / Apps / Insights / Settings | V1 | ✅ |
| C3 | Searchable, filterable app list | V1 | ✅ |
| C4 | Full app-detail page (evidence, history, actions) | V1 | ✅ |
| C5 | Insights tab (3am clock, totals, storage rent) | V1 | ✅ |
| C6 | Settings & data controls (erase all local data) | V1 | ✅ |
| C7 | Dark theme | V1 | ✅ |
| C8 | Score history persisted across scans | V1 | ✅ (Room v2, destructive) |
| C9 | Weekly digest notification | V2 | ❌ |
| C10 | Widget ("3 apps overcharging") | V2 | ❌ |
| C11 | Accessibility audit (TalkBack, dynamic type) | V2 | ❌ |

## D. The API play (why V1 data schema matters)

- On-device event schema is already anonymous-by-construction
  (signature hash + op + day bucket + fg/bg). V2 adds k-anonymity enforcement
  and the opt-in research consent flow. The Data Safety form must be amended
  *before* any opted-in build ships.
- Fleet Trust Score API: enterprises (BYOD vetting), journalists/regulators,
  developers benchmarking.

## Kill/scale gates (unchanged)

- >70% first-scan completion, >25% act within 48h, 2–4% conversion.
- If act-rate < 10%, iterate explanation cards before anything else.
