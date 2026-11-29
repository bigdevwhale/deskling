# Google Play — всё для ручной публикации

Тексты лежат в `listing/<язык>/*.txt` (копируйте как есть), графика — в `graphics/`, пост о выходе — в `post/`.
Ниже — что вписать в каждое поле Play Console и в каком порядке.

## 0. Перед стартом

- **Нужен AAB, не APK.** Релизный workflow уже кладёт в GitHub Release `Deskling-v<версия>.aab` рядом с
  `Deskling.apk`. Для первой загрузки — **`Deskling-v1.2.0.aab`** из v1.2.0 (календарь на месяц, любые повторы,
  шаги по дням, предупреждение о занятом часе — #8, #9, #10, #14).
- **Языки.** AAB собирается без разбиения по языкам (`bundle.language.enableSplit = false`), иначе Play
  ставит только язык телефона и переключение языка в настройках перестаёт работать. Не удаляйте этот блок.
- **Регистрация имени пакета.** Play Console при создании приложения пишет «You can't use this package
  name because it hasn't been registered». Порядок
  ([справка Google](https://support.google.com/googleplay/android-developer/answer/16761053)):
  1. Play Console → **Android developer verification** → **Package names** → **Register package name** → `app.deskling`.
  2. **Select key** → ключ с SHA-256 `da3127e90d2fdcfc7c1928bb8bb208d2940d30d1d8a0d94546237c3897582f7c`
     (сертификат CN=Deskling, O=StillCraft — им подписаны все релизы, проверено по `Deskling.apk` из v1.2.0).
  3. **Upload APK** → скопировать сниппет и запустить workflow **Package registration proof**
     (Actions → Run workflow → вставить сниппет). Он соберёт релизный APK с файлом
     `assets/adi-registration.properties`, подпишет тем же ключом и проверит отпечаток; APK — в артефактах запуска.
  4. Дождаться письма о регистрации, потом создавать приложение.
- **Подпись (Play App Signing).** При первой загрузке выберите **«Использовать свой ключ»** и загрузите ключ
  из того же keystore через PEPK (инструкция в самом диалоге). Тогда APK из GitHub и версия из Play
  обновляют друг друга. Если оставить «Google создаст ключ подписи», они друг на друга не встанут.
  (Мост в Lingvale от этого не зависит: Контора проверяет подпись Lingvale, а не свою.)
- **versionCode** берётся из номера запуска workflow (`github.run_number`), он только растёт — Play это устраивает.
- **Новый личный аккаунт разработчика** (создан после ноября 2023): перед выходом в production нужен
  закрытый тест — минимум 12 тестировщиков, которые не выходят из теста 14 дней подряд. Если аккаунт уже
  прошёл это требование с другими приложениями StillCraft, можно сразу в production.
- **Политика конфиденциальности** — `PRIVACY.md` в корне (на двух языках). После push ссылка:
  `https://github.com/bigdevwhale/deskling/blob/main/PRIVACY.md`
- **Автозагрузка из CI** (`.github/workflows/play.yml`) — после каждого успешного Release берёт AAB из
  релиза и отправляет в Play. «What's new»: en-US — из текста релиза (раздел версии в `CHANGELOG.md`),
  ru-RU — из скрытого блока `<!-- tg ... -->` того же раздела, обрезается до 500 символов. Если такой релиз
  на треке уже есть, обновляются только заметки. До первой ручной загрузки workflow не нужен, поэтому:
  1. В репозитории Settings → Environments → создать **`google-play`** с Required reviewer (вы) —
     иначе job запустится без подтверждения сразу после релиза.
  2. Play Console → Users and permissions → пригласить `play-publisher@intense-context-514611-h3.iam.gserviceaccount.com`
     с правом выпускать релизы для Deskling.
  3. В Google Cloud у пула `github` (Workload Identity Federation) разрешить репозиторию
     `bigdevwhale/deskling` действовать от имени этого сервисного аккаунта — как для остальных приложений.
  Пока это не сделано, отклоняйте запуск «Google Play» после релиза (или он упадёт на авторизации — без вреда).
  По умолчанию workflow выкладывает в **production**; пока идёт закрытый тест, запускайте его вручную
  с треком `alpha` (closed testing). Графику листинга потом можно перезаливать workflow **Google Play listing**
  (`play-listing.yml`).

## 1. Создание приложения

| Поле | Значение |
|---|---|
| App name | `Deskling: Tasks & Time Tracker` |
| Default language | English (United States) – en-US |
| App or game | **App** |
| Free or paid | Free |
| Declarations | обе галочки (Developer Program Policies, US export laws) |

**App, а не Game.** Зверьки-сотрудники и мебель — оформление; суть — список рабочих дел и учёт времени. В
Productivity его найдут по «to-do list», «task manager», «time tracker»; среди игр он бы терялся.

**Название.** «Tasks & Time Tracker» — две вещи, которые ищут, ровно в 30 символов. В ru-RU —
«Deskling: дела и учёт времени» — то же имя, что в en-US, и на баннерах тоже Deskling (на иконке телефона по-русски пока «Контора»).

## 2. Store listing → Main store listing

| Поле | en-US | ru-RU (Add translations → Russian) |
|---|---|---|
| App name (≤30) | `listing/en-US/title.txt` | `listing/ru-RU/title.txt` |
| Short description (≤80) | `listing/en-US/short_description.txt` | `listing/ru-RU/short_description.txt` |
| Full description (≤4000) | `listing/en-US/full_description.txt` | `listing/ru-RU/full_description.txt` |
| App icon 512×512 | `graphics/icon-512.png` | та же |
| Feature graphic 1024×500 | `graphics/feature-graphic-en.png` | `graphics/feature-graphic-ru.png` |
| Phone screenshots (2–8) | `graphics/screenshots-en/1…8.png` | `graphics/screenshots-ru/1…8.png` |
| Tablet screenshots | можно не загружать (только телефон, портрет) | — |
| Video | пусто | — |

Длины: названия 30 и 29, короткие описания 71 и 67, полные около 2800 символов.

Скриншоты 1080×1920 собирает `tools/play.py` из снимков README (`docs/screenshots/<язык>/*.png`, 1179×2619,
рендер демо-данных `RenderScreens`): Play не берёт картинки длиннее двух ширин, поэтому экран уходит за нижний край
под подписью. Оформление — контора: стена цвета шалфея в полоску, подпись PT Serif чернилами и строка от руки
(Caveat) красным штемпельным, экран лежит на стене листом бумаги со скрепкой на углу. Порядок: сегодня, запись
фразой, дела с сотрудниками папок, время, по важности, утренняя летучка, контора, пятничная планёрка. Баннер и пост —
сама контора: стол, шкафы, клетчатый пол, на полу Курьер, Секретарь и Часовщик. Иконка — папка со штампом на
чернильно-синем фоне: средние две трети адаптивной иконки, квадрат без скругления (Play скругляет сам).
Как пересобрать:

```bash
./gradlew testDebugUnitTest -Prender --tests '*RenderScreens*'   # если экраны поменялись, затем в docs/screenshots
python tools/play.py   # графика для Play (нужен pip install pillow)
```

Какие экраны и с какими подписями идут в магазин — список `PAGES` в `tools/play.py`.

## 3. Store settings

| Поле | Значение |
|---|---|
| App category | App → **Productivity** |
| Tags (до 5) | **Productivity**, **Calendar**, **Clock, alarm & timer**, **Notebook**, **Self-help** |
| Email address | *ваш публичный email* — обязательно, его увидят все |
| Website | `https://bigdevwhale.github.io/stillcraft/apps/deskling/` |
| Phone | пусто |
| External marketing | можно оставить включённым |

**Теги.** Productivity — суть: дела, сроки, планирование дня. Calendar — месяц как календарь, сроки, повторы, встречи
из календаря в свободных часах. Clock, alarm & timer — секундомер учёта времени и напоминания. Notebook — быстрые
записи, заметки, виджет «Заметка». Self-help — привычки: лягушка первой, штампы, утренний и пятничный разбор.
Если в списке Play найдётся тег вроде «To-do list» или «Task management» — ставьте его вместо Self-help.
Не брать Business и Finance: счетов и платежей нет, ставка в час — только для подсчёта.

**Имя разработчика** (Settings → Developer account) — **StillCraft**, одинаковое для всех приложений:
тогда Play сам покажет под карточкой «Другие приложения этого разработчика».

## 4. App content (Policy → App content)

**Privacy policy** — URL выше.

**App access** — *All functionality is available without any access restrictions.* (Аккаунтов нет.)

**Ads** — *No, my app does not contain ads.*

**Content rating** (анкета IARC)
- Email — ваш; категория — **All Other App Types** (это не игра).
- Насилия, страха, сексуального контента, ненормативной лексики, наркотиков — **No**.
- **Gambling / simulated gambling** — **No**. Скрепки только зарабатываются делами, за деньги ничего не купить;
  яйца сотрудников появляются от работы в папках, а не случайным выигрышем.
- **Users interact / share content** — **No** (табели уходят через системное «Поделиться»).
  **Shares location** — **No**.
- **Digital purchases** — No. **Web browser / unrestricted internet** — No.
- Ожидаемый результат: Everyone / PEGI 3 / 0+.

**Target audience and content**
- Target age: **18 and over** (можно добавить **16–17**). Это рабочий инструмент: клиенты, проекты, ставка в час.
  Младше 13 не отмечать: иначе действует политика Families с отдельными требованиями.
- *Could your store listing unintentionally appeal to children?* → **No**: это список рабочих дел и учёт времени
  для счетов клиентам; пиксельные зверьки — оформление. Если Google не согласится, ответ меняется на Yes без
  последствий для 13+.

**News apps** — No. **COVID-19** — My app is not a publicly available COVID-19 app.
**Government apps** — No. **Health apps** — No.
**Financial features** — *My app doesn't provide any financial features.* (Ставка в час только умножается на часы.)

**Data safety**

У Конторы нет разрешения `INTERNET`, так что с телефона она ничего не может отправить. Обработка на устройстве
сбором не считается.
- *Does your app collect or share any of the required user data types?* → **No**.
- Итог в карточке: «No data collected», «No data shared with third parties».
- События календаря (`READ_CALENDAR`) читаются и считаются на телефоне, никуда не уходят — это не сбор.
  Голосовой ввод — системный распознаватель речи; приложение получает только текст. Мост в Lingvale — обмен между
  двумя приложениями на телефоне, без сети. Файл резервной копии, CSV и табели пользователь отправляет сам — по
  определению Google это не сбор. Системное резервное копирование Android делает система, его не декларируем.

**Advertising ID** — *No* (рекламы и SDK аналитики нет, разрешения `AD_ID` в сборке нет).

**Разрешения** — в release-сборке: `POST_NOTIFICATIONS` (напоминания, утренний список, секундомер),
`SCHEDULE_EXACT_ALARM` (напоминание точно в назначенное время), `RECEIVE_BOOT_COMPLETED` (напоминания после
перезагрузки), `READ_CALENDAR` (по желанию, встречи вычитаются из свободных часов) и от WorkManager — `WAKE_LOCK`,
`ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`.
- **Exact alarms.** Используется `SCHEDULE_EXACT_ALARM` (его даёт пользователь), а не `USE_EXACT_ALARM`, так что
  отдельной декларации не нужно. Если Play всё же спросит: «Task reminders at the time the user sets (a to-do and
  calendar app); without the permission reminders still come, a little less punctually.»
- **Calendar.** Читаются только время событий для подсчёта свободных часов, запрос — только когда пользователь
  включит «Take out meetings». Отдельной формы нет; если спросят — это и есть ответ.
- **Foreground service permissions** — если Play покажет форму: приложение не запускает своих фоновых служб,
  разрешение пришло из библиотеки WorkManager.
- Местоположения, микрофона, контактов, SMS и `QUERY_ALL_PACKAGES` нет.

## 5. Pricing & distribution

- Countries / regions: все доступные.
- Free, без встроенных покупок.

## 6. Релиз

1. Testing → **Closed testing** (для нового аккаунта; иначе сразу Production или Internal testing) → Create new release.
2. Загрузить `Deskling-v1.2.0.aab` из GitHub Release. В диалоге подписи — **свой ключ** (см. раздел 0).
3. Release name — `1.2.0`. Release notes:

```
<en-US>
(listing/en-US/release_notes.txt)
</en-US>
<ru-RU>
(listing/ru-RU/release_notes.txt)
</ru-RU>
```

   В `release_notes.txt` сейчас «First release on Google Play» и главное из 1.2.0 (≤500 символов).
4. Review release → Start rollout. Первая проверка Google обычно занимает от нескольких дней до недели.
5. После установки из Play проверьте: Настройки → Язык → Русский/English — экран переключается сразу; дело,
   записанное фразой («позвонить завтра в 15:00»), встаёт на нужный день и время; напоминание приходит вовремя;
   секундомер идёт в шторке при закрытом приложении; виджеты добавляются; резервная копия сохраняется и читается;
   Lingvale из Play видит контору.

## Следующие версии

- Ничего отдельно писать не нужно: `play.yml` берёт «What's new» из раздела версии в `CHANGELOG.md`
  (en-US — видимый текст, ru-RU — блок `<!-- tg -->`). Релиз уходит в Play после подтверждения в
  окружении `google-play`.
- Скриншоты переснимать, только если поменялись показанные экраны: рендер → `python tools/play.py`, затем
  workflow **Google Play listing**.

## После публикации

Добавьте в README бейдж и ссылку `https://play.google.com/store/apps/details?id=app.deskling`, строку
«Get it on Google Play» — в заметки релиза (`release.yml`, как в Glow и Windup), ссылку — на страницу сайта.
Пост о выходе — `post/en.md`, `post/ru.md` с картинками `graphics/post-en.png`, `graphics/post-ru.png`.
