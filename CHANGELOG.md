# Changelog

<!--
Telegram: end each version's section with a hidden block for the StillCraft chat. Start it with a
line "<!-- tg", then 2-4 short lines in Russian for users (what is new, what is fixed), no markdown,
then close it like any HTML comment. The release notes carry it, and the chat bot posts those lines.
-->

## [1.8.0] - 2026-12-22

### Added
- **Move all the steps at once (#49).** The checklist has «+1 day / +2 days / + a week» for every step not done yet, with their own due dates; a working day moves to a working day. If the steps run past the task's due date, the app says so and offers to move it.
- **Call off one time of a repeating task (#48).** «Skip it» on the task goes on to the next date, and any date ahead can be called off in the calendar. The task and its other repeats stay.
- **A step can be the hardest thing of the day (#47).** The morning briefing offers today's steps next to the tasks; the task they belong to keeps its day. A step done counts for the quests and the stamps.
- **A reminder about an answer (#52).** «Waiting for» takes a day to ask about it: a notification comes and the task shows under «Any answer?» on Today. Tick «Answered» when it has come – the task goes on.
- **Time for any month or year (#46).** «All» in Time gave way to «Period»: a month or a year paged by arrows, or everything.
- **«When» from the steps (#37).** Give a step a day in a task with no date, and the task takes the day of its nearest step. A day set by hand stays.

### Fixed
- **A day past the due date is no longer let through in silence (#53).** «When» says so and offers to fix the day or the due date; so does moving a task to tomorrow.
- **«Tomorrow →» at the briefing for every task (#51),** urgent ones and those there for a step too: then just the step moves.
- **Tasks with nothing to do today leave Today (#50).** With all the remaining steps set for later days a task waits in «Upcoming» till the nearest one. On its due date it's still there.

<!-- tg
В «Конторе» все этапы дела можно сдвинуть разом: на день, на два или на неделю. А один повтор – отменить, не трогая остальные: например, один урок.
Трудным делом дня теперь может быть и шаг. Ждёте ответа – поставьте день, и Контора напомнит, если его всё ещё нет.
Время можно посмотреть за любой месяц или год.
Если на сегодня у дела нет этапов, в «Сегодня» оно больше не висит, а день позже срока приложение молча не пропустит.
-->

## [1.7.0] - 2026-12-16

### Added
- **Checklists unfold in the lists (#39).** Tap «☑ 1/4 ▾» on a task to see its steps right in the list and tick them there, without opening the task; each step shows its day and due date.
- **A step's own due date (#40).** On the checklist, a step's date opens «When to do / Due by»: a step can be due before the task itself. It shows in «Today» and in the calendar on that day, turns red when close, and a late step makes the task late. A repeating task moves its steps' due dates with it.
- **How far a quest has got (#45).** Countable quests («Three hardest tasks this week», «Three honest days», «Get three things done»…) show a bar and «1 of 3».

### Fixed
- **A done task's due date no longer burns red (#43).** Also the logged time «⏱ 27,5 h» no longer breaks onto two lines.
- **The painting and the map hang straight (#44).** The forest painting no longer sits on the cornice and the old map no longer sticks out of the card catalogue: both hang on the free wall left of the clock.

<!-- tg
В «Конторе» пункты дела теперь раскрываются прямо в списке – отмечайте их, не заходя в дело. А у пункта может быть свой срок, раньше срока всего дела.
У заданий со счётом видно, сколько уже сделано: «1 из 3».
Срок у сделанного дела больше не горит красным, а картина и карта висят ровно на стене.
-->

## [1.6.0] - 2026-12-11

### Added
- **Notes that aren't tasks (#42):** short notes in a folder, pinned to it or to one of its tasks – a figure, a detail, a thought. A task's card shows its notes.
- **Off the clock (#34):** mark an evening talk or a weekend lecture as off the clock – it isn't overtime and doesn't spoil «Home on time».

### Fixed
- A task became a business trip just for the word in its title (#38); now only when the title begins with it. Such tasks are put right once.
- A tag no longer vanishes from the choice when all its tasks are done (#35).
- No more rare colours by chance (#36): clerks who got them at random are back in their own colours, with 300 paperclips each. Shine ink still recolours for good.

<!-- tg
Записки к делам и папкам: детали, цифры, мысли – то, что не дело.
Дела вне рабочего времени: вечерняя презентация или лекция в выходной больше не переработка и не «не успела».
Дело больше не становится командировкой из-за одного слова в названии.
Тег не пропадает из выбора, когда все его дела сделаны.
Случайного редкого окраса больше нет: делопроизводители вернулись к своим цветам, за каждого – 300 скрепок.
-->

## [1.5.1] - 2026-12-08

### Changed
- **Save first after an edit (#32):** once an open task's card is changed, the big button at the bottom is «Save» and «Done» moves up to the small button by the bin, so a habit of pressing the bottom button no longer closes a task by mistake. Unchanged cards keep «Done» below.
- **The whole day on the widget (#33):** «Today» lists all of the day's tasks and scrolls, in place of «N more →»; each slip is softly tinted with its folder's colour.

<!-- tg
После правки дела внизу теперь «Сохранить», а «Исполнено» переехало наверх – чтобы не закрыть дело по привычке
Виджет «Сегодня» показывает все дела дня с прокруткой, плашки окрашены в цвет папки
-->

## [1.5.0] - 2026-12-04

### Added
- **The Night guard (#28):** a new post. Grumble wakes after closing time, on days off and at night, grows on overtime and grumbles while you work late.
- **Several people to wait for (#29)** and **several contexts on one task (#26).**
- **Time by steps (#27):** with no estimate of its own, a task takes the sum of its steps' minutes.

### Fixed
- **Shine ink looks the same everywhere (#31):** in the office, on task cards, folder filters and every small avatar, with richer colours.
- **A new task lands in the open folder (#19)** when jotted down from a folder's list.

<!-- tg
Новый сотрудник – Ночной сторож Бурчун: просыпается после работы, в выходные и ночью и ворчит на переработки
В деле можно ждать ответа сразу от нескольких людей и выбрать несколько контекстов
Если у дела нет своей оценки, время считается по пунктам
Чернила блеска одинаково видны везде: в конторе, на карточках дел и в фильтрах папок
Дело, записанное из открытой папки, сразу попадает в эту папку
-->

## [1.4.1] - 2026-12-02

### Fixed
- **The briefing's hours add up (#25):** tasks put off or kept for someday take no time; the bar and the list show every task the sum is made of, with where its minutes come from.
- **Typing no longer lags (#24)** on a new task.

<!-- tg
Летучка считает часы честно: в списке видно каждое дело, из которого сложена сумма, а отложенные дела время больше не занимают
Текст больше не отстаёт, когда пишешь новое дело
-->

## [1.4.0] - 2026-12-01

- **Undo «Done» (#7)**, and a «Save» button on the task card (#22).
- **Not overdue while there's time (#18):** a due date ahead or steps on schedule.
- **Hours by step (#21):** each day counts only its own steps.
- **Shift work (#23):** day, night, sleep off, day off, 2 on 2 off, your own cycle.
- **A livelier office (#20):** the clock ticks, a calendar knows the holidays, snow or rain outside; the lamp, globe, radio and samovar answer a tap.

<!-- tg
«Исполнено» можно отменить – кнопка «Отменить» в подсказке сверху; в карточке дела появилась кнопка «Сохранить»
Дело со сроком впереди или с шагами по дням больше не помечается просроченным
У шагов дела может быть своё время: Табель и летучка считают только шаги этого дня
Сменный график: день, ночь, отсыпной, выходной, 2 через 2, сутки через трое – в «Мой день»
Контора ожила: часы идут, календарь знает праздники, за окном снег или дождь, лампа включается, глобус крутится
-->

## [1.3.0] - 2026-11-30

- **Working days by date (#15).** Shifts, a working Saturday, a day off: mark dates in «My day» → «By date», or on a day of the month calendar. Repeats, steps and the Watchman follow them.
- **Done on another day (#12).** Forgot to tick it? «Done earlier?» on the task's card puts it into that day's record.
- **The Watchman knows the weekend (#11):** on Friday the rest waits «till Monday», not «till tomorrow».
- **Sunday fits (#16):** the row of weekdays no longer runs off a narrow screen.

<!-- tg
Рабочие дни можно задать по датам: смены, рабочая суббота, отгул – в «Мой день» или прямо в календаре месяца
Забыли отметить дело вовремя? «Сделано раньше?» в карточке дела запишет его тем днём
Сторож в пятницу прощается до понедельника, а не до завтра
Воскресенье в рабочих днях больше не прячется за краем экрана
-->

## [1.2.1] - 2026-11-29

### Fixed
- **The village from Google Play sees this app:** Lingvale installed from Google Play is signed with Google's key, and the bridge answered only the one from GitHub, so its house stood with "signed differently". Now both are answered.

<!-- tg
Lingvale из Google Play теперь видит это приложение: раньше дом в деревне стоял с пометкой «собран другим ключом».
-->

## [1.2.0] - 2026-11-29

- **A calendar (#14).** The «Month» view is a calendar now, like the one on a wall or in a phone: every day with its tasks as strips in the folder's colour, done ones crossed out, due dates in a red outline, repeats to come in outline, steps of longer tasks; weekends dimmed, «today» to jump back. A tap on a day lists it, with «+ a task for this day».
- **Any repeat (#9).** «Repeat» has the first and the last working day of the month (your own working days) and a rule of your own: every N days, weeks, months or years; chosen weekdays, every week or every few; a date of the month or its last day; the 2nd Wednesday or the last Friday of the month. The next dates are shown before it's set, and a task moves onto the rule's first day.
- **Steps over the days (#10).** Each step of a checklist can have its own day, and «Spread over the days till the due date» lays them out over the working days. Today's steps (and ones left from earlier days) show on «Today», to tick right there.
- **Two things at one hour (#8).** Picking an hour already taken, the secretary says what is there and offers «after it», «to tomorrow», «hand it over» or «urgent – keep it».

<!-- tg
Месяц стал настоящим календарём: дела в клетках цветом папки, сроки, повторы и шаги видны на каждый день
Повторы теперь любые: каждые N дней или недель, по выбранным дням недели, такого-то числа, во вторую среду, в первый или последний рабочий день месяца
Шаги дела можно разложить по дням до срока – каждый появится в «Сегодня» в свой день
Если ставишь дело на занятое время, секретарь подскажет и предложит перенести или поручить
-->

## [1.1.0] - 2026-11-27

- Folders take tags («clients», «promotion»), typed in the folder or picked from the ones already used; the folder page shows them.
- Tasks take tags too: «+promotion» in the line, or one tap on a tag already in use in the task's card; a task carries its folder's tags as well. «#tag» means the tag when there's no such folder.
- The task lists filter by tag; a folder picked in the filter opens with «open the folder →».
- «All» comes first among the lists: every open task at once, in sections by list with their counts (a section's head opens that list); picking a folder or a tag shows it first (#3).
- The Time tab counts by tag too: the hours and the tasks done with each tag over the period, the task's own tags and its folder's (#1).
- Repeats are easy to find: «Repeat» is on every task's card (under «More» until set), a task with no date starts today, and «every 2 weeks» is new (#4).
- The hardest task's frog got a face.
- A checklist's steps can be dragged up and down by the handle on the right (#6).
- Ready lists of steps: save a checklist under a name and put it into any task in one tap; a folder can give its ready list to every new task in it (#5).
- The keyboard's tick adds a checklist step.
- Home-screen widgets (#2): «Today» lists today's tasks to tick off right there, tap one to open it, «+» to write a new one; «Quick note» puts a thought straight into the inbox. Both write over the home screen without opening the app, by voice too.

<!-- tg
Теги у папок и у дел: например, «клиенты» или «продвижение». В строке записи – «+продвижение».
На вкладке «Время» видно, сколько часов и дел ушло на каждый тег за период.
В «Делах» новая вкладка «Все»: все открытые дела папки сразу, по разделам.
Повтор дела теперь есть у любого дела, появился вариант «раз в 2 недели».
Пункты можно перетаскивать, а повторяющиеся шаги – сохранить готовым списком и вставлять в одно касание; у папки может быть свой список для новых дел.
Виджеты: «Сегодня» – отмечать сделанное и добавлять дела прямо с рабочего стола, «Заметка» – мысль сразу во входящие.
-->

## [1.0.0] - 2026-11-26

First release.

- Today as one card on the desk at a time, the clerk of its folder behind it; the hardest task first.
- A new task is written as a plain phrase (voice or text): dates, times, deadlines, months, trips, repeats, #folder, ~duration, in English and Russian.
- Tasks in tabs (inbox, today, upcoming, anytime, waiting for, put off, someday) with a folder filter; views by importance (Eisenhower), board, month and free hours.
- Free hours: sleep, meals, the commute, rest and calendar meetings come out first; an overfull day is flagged and can be unloaded to days with room.
- Time tracking by task, folder and stage, a stopwatch in the notification shade, a dial by folder, hourly rates and a CSV export.
- Morning briefing and Friday review one sheet at a time; six staff posts and 18 folder clerks that grow; paperclips, stamps, quests, a furniture shop, report cards.
- Reminders, a backup file, the Lingvale bridge. English and Russian.

<!-- tg
Первая версия «Конторы»: рабочие дела и учёт времени вместе со зверьками-сотрудниками.
Дело записывается обычной фразой: «позвонить заказчику в пятницу в 15:00 #Ремонт» – дату, время и папку приложение поймёт само.
На день перед тобой одна карточка, а у каждой папки свой сотрудник: он работает, пока ты засекаешь время, и растёт от сделанных дел.
Это первая версия – пишите, если что-то работает не так.
-->
