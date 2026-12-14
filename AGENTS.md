# Finans — инструкция для агента

Локальное Android-приложение учёта расходов (только русский, без сети и аккаунтов).
Пакет `ru.rashody.app` (переименован из `com.ivan.finans` перед публикацией;
пользовательские данные между пакетами не переносятся — только JSON-экспорт/импорт).

## Карта проекта (читать это вместо исследования кода)

**Стек:** Kotlin, Jetpack Compose + Material3 (без XML-макетов), Room, DataStore
Preferences, Navigation Compose, kotlinx.serialization. DI вручную — `AppContainer`
в `FinansApp.kt`; ViewModel'ы получают его через `viewModelFactory` в
`companion object { val Factory }`. Без Hilt, сетевых и chart-библиотек
(график отчёта — Canvas). Версии в `gradle/libs.versions.toml`:
Kotlin 2.0.21, AGP 8.8.2, Compose BOM 2024.06.00, Room 2.6.1, minSdk 26, compileSdk 34.

**Исходники:** `app/src/main/java/ru/rashody/app/`
- `data/db/` — Room: `AppDatabase` (версия 3, миграции в companion:
  образец добавления FK-колонки — `MIGRATION_2_3`, SQLite не умеет FK через
  ALTER TABLE, таблицы перестраиваются «копия → DROP → RENAME»), DAO
  (`ExpenseDao` + `ExpenseWithCategory` и `person`, `CategoryDao`,
  `PlannedExpenseDao` + `PlannedWithCategory`, `PersonDao`),
  entity в `data/db/entity/`: `Expense` (amount в копейках, `categoryId`
  FK RESTRICT, `note` nullable, `personId` nullable FK), `Category`
  (уникальное имя, color ARGB, emoji), `Person` (уникальное имя, emoji),
  `PlannedExpense` (`periodicity` — enum, Room хранит имя как TEXT).
  10 стандартных категорий сеет `SeedCallback` при создании базы.
- `data/repo/` — `ExpenseRepository`, `CategoryRepository`, `PersonRepository`,
  `PlannedExpenseRepository` (в нём `processDue(today)` — списание планов
  в `db.withTransaction`, переносит personId плана в расход),
  `BalanceRepository` (DataStore «settings»: начальный баланс, месячный
  бюджет), `BackupRepository` (автобэкап: SAF-папка из настроек, недельная
  JSON-копия при запуске; DataStore «backup»: папка, время последней
  копии, «не напоминать до»).
- `data/export/` — `JsonExporter`/`JsonImporter` (снимок **version 3**:
  `persons` + `personId` у расходов и `planned` — планы; файлы v1/v2
  читаются; режимы MERGE/REPLACE; REPLACE восстанавливает планы из файла,
  MERGE их не трогает), `XlsxExporter` (столбец «Кто»).
- `data/xlsx/` — `XlsxImporter` (`.xls`/`.xlsx`, столбец «Кто»: незнакомое имя
  создаёт человека; повторы сверяются с учётом количества и personId),
  `XlsReader`/`XlsxReader`/`XlsxWriter` (.xlsx без библиотек: zip + XML;
  kxml2 — только в JVM-тестах).
- `util/` — `MoneyFormat` (все суммы — копейки; `parseToKopecks`/`formatRub`/
  `formatPlain`), `DateUtils` (все даты — «начало дня, местная зона»;
  конверсия UTC↔local для DatePicker; `todayFlow()` — эмит в полночь),
  `ReportPeriod` + `ReportUtils` (отчёты, `groupByPerson` — person null =
  «Без отметки»), `Calc` (калькулятор поля суммы), `ExpenseFilter` (поиск
  по заметкам + фильтр по категории в «Расходах»), `BackupPolicy` (интервалы
  автобэкапа и напоминания о копии), `Periodicity`, `Plurals`.
- `ui/` — `navigation/FinansNavHost.kt` (маршруты: `home`, `expenses`, `plans`,
  `report`, `settings`, `categories`, `persons`; боковое меню 300 dp),
  `home/`+`expenses/` (общий `HomeViewModel`), `planned/`, `report/`,
  `categories/`, `persons/`, `settings/`, `expense/` (`ExpenseSheet`,
  базовый `ExpenseEditingViewModel` — наследуют `HomeViewModel`
  и `ReportViewModel`), `components/` (`MonthHeader` — карточка месяца,
  при заданном бюджете с полосой «потрачено из лимита», красной при
  превышении; `CalculatorDialog`).
- UI-строки по-русски захардкожены в коде; в ресурсах только название приложения.

## Конвенции

- Суммы — Long-копейки, даты — «начало дня, местная зона».
- Месячные итоги: `todayFlow().flatMapLatest { observeTotalBetween(начало месяца,
  начало следующего) }` — границы месяца перевычисляются при смене суток.
- observe-методы DAO → Flow → `stateIn(WhileSubscribed(5000))` в ViewModel.
- Удаление используемой категории/человека запрещено на уровне БД (RESTRICT).
- Раздел «Кто (необязательно)» в листах виден, только когда справочник людей непуст.
- Коммит: тема с «;» для нескольких фич + буллеты по-русски
  (см. `git log`); сообщения с кириллицей — через `git commit -F <файл>`.

## Сборка, установка, тесты

```bash
./gradlew :app:assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease      # release: app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest    # юнит-тесты (перед коммитом должны быть зелёные)
```

- `finans.apk` в корне — свежий debug-билд для телефона; обновлять после каждого
  изменения (`cp app/build/outputs/apk/debug/app-debug.apk finans.apk`), в git не входит.
- `finans-release.apk` — подписанный release (R8, ~1,8 МБ): `cp app/build/outputs/apk/release/app-release.apk`.
  Ключ `keystore/rashody-release.jks` (RSA 2048, CN=Rashody), пароли в `keystore.properties`;
  оба в git не входят. Ключ хранить вечно — потеря = невозможность обновлять приложение
  в сторе; бэкапить папку `keystore/` и `keystore.properties` вне репозитория.
  PKCS12: пароль ключа = пароль хранилища (keytool игнорирует отдельный keypass).
- Debug и release подписаны по-разному и не ставятся поверх друг друга:
  смена направления = удалить приложение и перенести данные JSON-экспортом.
- `store/` — ассеты витрины: `icon-512.png` (иконка), `listing.md` (тексты карточки
  RuStore/Play), `privacy.html` (политика конфиденциальности; опубликована на
  GitHub Pages — paranoik-via.github.io, публичный repo-сайт без кода приложения);
  `tools/MakeStoreIcon.java` — генератор иконки (`java tools/MakeStoreIcon.java
  store/icon-512.png 512`).
  Иконка приложения — адаптивная: фон #0E9F6E, монета ₽ (вектор
  `ic_launcher_foreground.xml`, monochrome-слой для Android 13+).
- Эмулятор AVD `Pixel_3a_API_33_x86_64`; adb — `C:/Users/ivan/AppData/Local/Android/Sdk/platform-tools/adb.exe`.
- В Git Bash для adb-путей вида `/data/...` нужен `MSYS_NO_PATHCONV=1`.
- НЕ использовать `android_build_and_run` для установки — ставит не тот APK;
  ставить app-debug.apk через `android_install_app`.

## Режим работы

- Тестирование приложения всегда делает пользователь. Я: реализую, собираю,
  обновляю `finans.apk`, описываю сценарии проверки в `TEST_PLAN.md`.
- `TEST_PLAN.md` — статусы ручных сценариев по фичам (§7 отчёт, §8 планы,
  §9 Excel/JSON, §10 калькулятор, §11 люди, §12 «Повторить», §13 месячный
  бюджет, §14 поиск/фильтр, §15 автобэкап); пользователь отмечает результаты.
- Гит-хостинг (с 2026-12-13): GitHub, remote `origin` = **публичный**
  `paranoik-via/finans` (github.com/paranoik-via/finans). История начата
  заново 2026-12-14 — один коммит «Расходы 1.0»; хеши коммитов в старых
  заметках и TEST_PLAN относятся к прежней приватной истории, на GitHub их нет.
  Release v1.0 с APK: /releases/tag/v1.0. Прежний remote Gitea на NAS сохранён
  как `nas`. Рабочие скриншоты — в `_screens/` (вне git).
