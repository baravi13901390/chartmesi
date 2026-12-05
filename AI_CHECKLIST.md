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
- Done: (TODO)
- In progress: (TODO)
- Known bugs: (TODO)
- Next: (TODO)

## Change log
- 2026-12-05 — حباب خودکار در تحلیل اعمال شد (Analysis.kt)؛ دکمه ریفرش گذاشته و وصل شد (ChartActivity.kt, CandleChart.kt)
- (date) — what changed, which files
