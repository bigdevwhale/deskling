<p align="center"><img src="docs/logo.png" width="128" alt="Deskling"></p>

<h1 align="center">Deskling</h1>

<p align="center">Work tasks and time tracking, with a small office of pet clerks.<br>
<a href="https://bigdevwhale.github.io/stillcraft/apps/deskling/">Website</a> · <a href="https://play.google.com/store/apps/details?id=app.deskling">Google Play</a> · <a href="https://github.com/bigdevwhale/deskling/releases/latest/download/Deskling.apk">Download APK</a> · <a href="README.ru.md">Русский</a></p>

A to-do list for work, kept by little office creatures. The Secretary in round glasses writes down what you tell her – «call the client on Friday at 3pm», «report by the 15th», «the appraisal – remind me in March». Every folder, a client or a project, gets its own clerk: it works while you time your work and grows with every task done.

<p align="center">
<img src="docs/screenshots/en/1-today.png" width="200" alt="Today">
<img src="docs/screenshots/en/4-office.png" width="200" alt="The office">
<img src="docs/screenshots/en/4t-time.png" width="200" alt="Time">
</p>

## Inside

- **Today, one task at a time.** One card lies on the desk: the task to do now. Stamp it done and the next one comes up. The day starts with the hardest task.
- **Write it the way you say it.** By voice or text. Dates, times, deadlines, «in March», trips («business trip March 3–5»), repeats, `#folder` and `~30m` are understood in English and Russian.
- **All tasks in tabs.** Inbox, today, upcoming, anytime, waiting for, put off, someday – and a filter by folder. Other views too: by importance (the Eisenhower matrix), a board, a month.
- **Free hours.** Sleep, meals, the commute, rest and calendar meetings come out of the day first. If there is more to do than time left, you hear it in the morning, with an offer to move the extra.
- **Time tracking.** Time a task, a folder and a stage of the job; the clock keeps going with the app closed. A dial shows where the week went, and with an hourly rate in the folder you see the money too. The table exports to CSV for an invoice.
- **Morning briefing and Friday review.** In the morning: sort the inbox one by one, check the day fits, pick the hardest task. On Friday: the week in numbers, overdue tails, who you're waiting on, and what matters next week.
- **The staff.** Secretary, Courier, Archivist, Clockmaker, Accountant and Watchman hatch when their work first comes up and rise from intern to director. Every folder has its own clerk – 18 kinds.
- **The game.** Paperclips, rubber stamps for good habits, daily and weekly tasks, a furniture shop for an office that grows from a booth to a department, report cards for social media.
- **Reminders** on time, a morning list and the Watchman's word at closing time.
- **Lingvale.** The office joins the Lingvale village next to the other StillCraft pets.
- **Move to another phone** with one file.

<p align="center">
<img src="docs/screenshots/en/2-tasks.png" width="200" alt="Tasks">
<img src="docs/screenshots/en/5-task.png" width="200" alt="A task">
<img src="docs/screenshots/en/7-brief.png" width="200" alt="The morning briefing">
</p>

## Install

Download [Deskling.apk](https://github.com/bigdevwhale/deskling/releases/latest/download/Deskling.apk) on a phone with Android 9 or newer, open it and allow installs from this source when Android asks.

## Privacy

No ads, no account, no analytics, no internet. Tasks, time entries and settings stay on the phone. See [PRIVACY.md](PRIVACY.md).

## Build

JDK 17+ (Android Studio's JBR is fine) and the Android SDK.

```
git clone https://github.com/bigdevwhale/deskling.git
cd deskling
./gradlew assembleDebug
./gradlew assembleDebug -Pdemo -Pdemolang=ru   # app.deskling.demo: three months of work
./gradlew testDebugUnitTest -Prender --tests '*RenderScreens*'   # screens to app/build/art
```

Kotlin, Jetpack Compose, Room, DataStore. The phrase parser is `Parse.kt`, the lists, free hours and growth are in `Engine.kt`, stamps and tasks in `Quests.kt`, the stopwatch in `notify/Timer.kt`. The clerks, the office and the things were drawn by an image model (`tools/gen_art.py`, `tools/cut.py`); the icon is made by `tools/icon.py`.

## License

MIT. Fonts Nunito, PT Serif, PT Mono and Caveat (SIL OFL).

Deskling is one of the [StillCraft](https://bigdevwhale.github.io/stillcraft/) apps.
