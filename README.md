# Deskling

Little office creatures for your work. A Secretary in round glasses writes down what you tell her – «call the client on Friday at 3pm», «report by the 15th», «the appraisal – in March» – and the office in the hollow oak takes it from there.

- **Jot down** by voice or text: dates, times, deadlines, «in March», trips («business trip March 3–5»), repeats, `#folder`, `@context`, `~30m`, `!` are understood in Russian and English.
- **Lists (GTD):** today, inbox, upcoming, anytime, waiting for, shelved till a month, someday.
- **The desk:** Eisenhower trays, a kanban cork board per folder, the **timesheet** (a reverse calendar: sleep, meals, the commute, rest and calendar meetings come out first; a plan that won't fit gets stamped and unloaded to days with room), a month view.
- **The staff:** Secretary, Courier (waiting for), Archivist (shelved, someday), Clockmaker (timesheet), Accountant (Friday review), Watchman (home on time) – they hatch when their work first comes up and grow as things get done. Every project folder has its own clerk (18 kinds).
- **Gamification:** the morning briefing, the hardest task of the day (done first), honest days, paperclips, 16 ladders of rubber stamps, daily and weekly tasks, an office that grows from a booth to a department, a shop of furniture, report cards to share.
- **Lingvale:** the office stands in the village of all the -ling pets.

Everything stays on the phone. Part of [StillCraft](https://bigdevwhale.github.io/stillcraft/).

## Build

```
./gradlew assembleDebug                      # app.deskling.dev
./gradlew assembleDebug -Pdemo -Pdemolang=ru # app.deskling.demo with three months of work
./gradlew testDebugUnitTest -Prender --tests '*RenderScreens*'   # screens to app/build/art
```

Art: `python tools/gen_art.py` (Codex, Wildling's moon cat as the style reference) → `python tools/cut.py` → `python tools/icon.py`.
