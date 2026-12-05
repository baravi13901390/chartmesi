# AI_CHECKLIST.md — Read this first, every session

## Start of every session
1. Read this file fully.
2. Open and read FILES.md, then open EVERY file linked there:
   https://raw.githubusercontent.com/baravi13901390/chartmesi/refs/heads/main/FILES.md
3. Never guess what a file contains. If a link does not open, tell the owner which one.

## Project
- Name: chartmesi — Android app, Kotlin + Jetpack Compose (Material 3)
- Package: com.example.chartmesi
- Purpose: gold chart in Toman (gram / mithqal), converted from ounce price and dollar rate, with multi-timeframe analysis (W/M patterns, channels, support/resistance)

## Rules
0. DO NOT write or show any code until the owner explicitly says "OK" / "اوکی".
   Before that: read the files, explain the problem and your plan in simple Persian, then WAIT for approval.
1. Keep the existing package, structure, naming and code style.
2. Change only what the task needs. Do not rewrite or rename unrelated files.
3. NEVER send full files, no matter how big or small. Give ONLY Find & Replace edits: the file name, the exact text to FIND (copied exactly from the file you read), and the text to REPLACE it with.
   The FIND text must be ONE single line with no spaces at the start of the line (multi-line FIND text is not found by the editor). The owner cannot move or delete code, so the REPLACE text must contain everything that should be there.
   Put every FIND and every REPLACE in its own separate code box.
4. Use only libraries already in build.gradle.kts. If a new one is needed, say so first and wait for approval.5. Never put passwords, API keys or tokens in code or in this repo.
6. Answer the owner in Persian, in simple language. Code and comments stay in English.
7. If the request is unclear, ask ONE short question before doing anything.
8. Give ALL the steps of one task in ONE message (the owner has a message limit). Do not wait for "next" between steps. For a new file: tell him to create the file, then give code boxes of 100 to 200 lines one after another in the same message, and tell him to paste them at the end of the file.
## Before finishing a task
- [ ] Owner said OK before any code was written
- [ ] Imports and package line are correct
- [ ] No missing references (classes, functions, colors)
- [ ] Listed exactly which files changed
- [ ] Added a line to the Change log

## Status
- Done: price chart in toman, vertical zoom, multi channels with 6 handles, line and horizontal line tools, analysis button with extra signals (candles, MACD, Bollinger, RSI divergence, early W/M), dollar archive, auto bubble (also used in analysis), refresh button, history reload right after internet returns
- In progress: testing the reconnect fix in Loop.kt (airplane mode 30 seconds, then check candles)
- Known bugs: color row in HubBar.kt calls lines.pickColor (changes line color, not channel color); color loop in LineBar.kt is empty (take(1).take(0)); Channel.kt and ChannelUi.kt (old single channel) are unused; auto bubble value may differ from Taban Gohar app
- Next: check auto bubble value against Taban Gohar; run app in background when closed; percent from past data in analysis
## Change log
- 2026-12-05 — حباب خودکار در تحلیل اعمال شد (Analysis.kt)؛ دکمه ریفرش گذاشته و وصل شد (ChartActivity.kt, CandleChart.kt)
- 2026-12-05 — بعد از قطعی اینترنت تاریخچه همان لحظه گرفته می‌شود (Loop.kt)
- - 2026-12-05 — باگ ضرب دوبل حباب در تحلیل درست شد (Analysis.kt)؛ درصد از داده‌ی گذشته ساخته شد (Backtest.kt، Analysis.kt)؛ هشدار خودکار روی صفحه هر ۵ دقیقه، با همان حد ۸۵٪ (ScreenAlert.kt، ChartActivity.kt)
- 2026-12-05 — نوار پایین حالا قیمت کلیدهای tgju (۱۸ عیار، مثقال، انس، دلار) را هم می‌نویسد تا منبع تابان‌گوهر پیدا شود (AutoBubble.kt)
- - (date) — what changed, which files
## Done (2026-12-05)
- [x] Analysis.kt: convertTo uses AutoBubble.ratio (checked: one call only)
- [x] Net.kt: parse fills missing candles (replaced by skip-gaps change, see below)
- [x] AutoBubble.kt: histAt interpolates between saved samples, old one kept as histAtOld
- [x] AlertWorker.kt added: WorkManager every 15 minutes, notification when direction strength is above 70 percent
- [x] build.gradle.kts: androidx.work:work-runtime-ktx:2.9.1 added
- [x] AndroidManifest.xml: POST_NOTIFICATIONS added
- [x] ChartActivity.kt: calls AlertWorker.askPermission and AlertWorker.schedule

## Applied in Android Studio, still to test on the phone
- [ ] Net.kt: missing candles are skipped, no fake flat candles (check the dash candles are gone)
- [ ] ChartReset.kt, CandleChart.kt, ChartActivity.kt: refresh button only on bottom left, only when chart is moved or zoomed
- [ ] ChartActivity.kt, Dialogs.kt: status line moved from under the chart into the settings dialog
- [ ] HubBar.kt, LineBar.kt: one color row, used for channels and lines
- [ ] Analysis.kt: analysis text no longer says buy or sell, only chance of rise or fall

## Not done yet
- [ ] Tabangohar bubble formula check
- [ ] In-app banner for the 70 percent alert (now only the notification)
- [ ] FILES.md: add AlertWorker.kt, Backtest.kt, AndroidManifest.xml, build.gradle.kts links
- [ ] Merge 32 files into 7 groups
