# Thrissur Gold (Android)

Shows today's 916 (22K) and 24K RTGS gold rates, cash (no-GST) value, USD value, daily / monthly charts,
and a 7-day forecast with support and resistance levels. Everything runs on free services.

## How it works
```
GitHub Actions (every 3h) --> scripts/update_prices.py --> data/prices.json (in your repo)
                                 spot gold: api.gold-api.com   USD/INR: open.er-api.com
Android app --> downloads data/prices.json (raw.githubusercontent.com) --> charts, forecast, S/R
```
Rate = spot USD/oz / 31.1035 x USD/INR x **factor**; 916 = 24K x 0.916.
The app shows the 3%-GST price on the 916/24K cards and the no-GST value on the Cash card.

## Daily calibration (keeps it close to the posted Kerala rate)
Edit `data/calibration.json` on github.com (pencil icon) once a day, or whenever the posted rate moves:
```json
{"date":"2026-12-17","rate_916_per_gram":11500}
```
Use the posted 22K/916 rate per gram (pavan rate / 8, no GST). Committing triggers the workflow; it solves the
factor and keeps it until the next entry. Change `date` each time; an unchanged date is ignored.

## One-time setup
1. Create a GitHub account and a **public** repo named `thrissur-gold`; push this folder to it.
2. In `gradle.properties` replace `albertraphel` with your username (commit it).
3. Repo > Actions: run "Update gold data" once, then "Build Android" (downloads a debug APK in Artifacts to test).
4. Repo > Settings > Actions > General: Workflow permissions = Read and write.

## Release to Google Play – see PLAY_STORE.md
