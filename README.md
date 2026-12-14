# Світло UA · Svitlo UA

[Osvald Studio](https://osvald-studio.com/) · [Українська](#українська) · [English](#english) · [Releases / Завантаження](https://github.com/osvaldai/svitlo-ua/releases)

## Українська

**Світло UA** — застосунок для Android 8+ з графіками погодинних відключень. Це не офіційний застосунок обленерго. Дані відображають опублікований графік, а не фактичний стан електропостачання.

### Встановлення й налаштування

1. У розділі **Releases** завантажте `Svitlo-UA-0.2.6.apk`. Відкрийте файл на телефоні. Якщо Android запитає дозвіл на встановлення з цього джерела, дозволяйте його лише для застосунку, з якого відкриваєте довірений APK. Після встановлення дозвіл можна вимкнути.
2. У застосунку натисніть **+ Адреса**, оберіть регіон або оператора. Де доступний адресний довідник, укажіть населений пункт, вулицю й будинок; інакше знайдіть свою чергу в довіднику оператора й оберіть її вручну.
3. За потреби дайте адресі коротку назву (наприклад, «Дім», «Робота»). Можна зберегти до 12 адрес.
4. Відкрийте меню **⋯ → Додати віджет** або додайте **Світло** через меню віджетів Android. Малий розмір показує найближчий час, середній — шкалу сьогодні, великий — і завтра, якщо опубліковано. Щоб змінити розмір, затисніть віджет і потягніть його рамку. Мінімальний розмір залежить від лаунчера.
5. Для точнішого часу надайте дозволи **Сповіщення** та **Точні нагадування**, якщо Android їх пропонує. Сповіщення плануються за 15 хв і в момент початку й завершення планового інтервалу. Система може їх затримувати.

Кнопка **Більше ↗** відкриває [сайт Osvald Studio](https://osvald-studio.com/) у браузері.

### Покриття та приватність

- У меню 17 регіонів або зон операторів; це не повне покриття України.
- Автопошук черги за адресою: Миколаївщина, Київ, Львівська й Тернопільська області та зона ДТЕК Дніпровські електромережі. Інші доступні зони — ручний вибір черги.
- Зелений: у графіку немає вимкнення. Червоний: планове. Бурштиновий: можливе. Сірий: немає даних. Аварійні вимкнення не прогнозуються.
- Адреси й кеш зберігаються на пристрої; для пошуку застосунок звертається до джерел відповідного оператора. ПІБ, телефон, особовий рахунок або акаунт не потрібні.
- [Джерела графіків та відомі обмеження](SOURCES.md).

### Збірка

Відкрийте проект в Android Studio з JDK 17 та Android SDK 35. Для CLI використайте Gradle 8.9 і `gradle assembleDebug`. Linux-скрипт `./build-local.sh` підтримує SDK Build Tools 35.0.0 та JDK або ECJ. APK із Releases не є релізом Google Play. Починаючи з 0.2.6 він підписаний постійним релізним ключем, тому попередню версію треба спершу видалити. Ключ підпису не публікується; локальна збірка з іншим ключем не встановиться поверх бінарного релізу. Без `SVITLO_KEYSTORE_PROPERTIES` скрипт підписує APK тестовим ключем.

## English

**Svitlo UA** is an Android 8+ app for planned outage schedules. It is not an official utility app and does not detect whether your power is actually on.

### Install and set up

1. Download `Svitlo-UA-0.2.6.apk` from **Releases** and open it on your phone. If Android asks for permission to install from that source, enable it only for the app opening the trusted APK. You can turn the permission off afterwards.
2. Choose **+ Адреса** (Add address), then the region or utility. Where a lookup is available, select your settlement, street and building. Otherwise, check the utility’s published lookup and select your outage group manually.
3. Add an optional label such as Home or Work. You can keep up to 12 addresses.
4. Use **⋯ → Додати віджет** (Add widget) or pick **Світло** in your launcher. The small widget shows the next transition, the medium widget adds today’s timeline, and the large widget adds tomorrow when published. Long-press the widget and drag its sizing handles. Actual minimum size depends on the launcher.
5. Enable the app’s notification and exact alarm permissions when offered by Android. Reminders are scheduled for 15 minutes before and at the planned start and end. Android may delay reminders or background refresh.

The **Більше ↗** (More) button opens the [Osvald Studio website](https://osvald-studio.com/) in your browser.

### Coverage and privacy

- Schedules for 17 region or utility areas, not all of Ukraine.
- Automatic address lookup in Mykolaiv Oblast, Kyiv city, Lviv Oblast, Ternopil Oblast, and the DTEK Dnipro service area. Other supported areas use manual group selection.
- Green: no outage shown in the published schedule. Red: planned outage. Amber: possible outage. Grey: unavailable data. Emergency outages are not predicted.
- Addresses and cached schedules are kept on the device. Lookup sends the relevant address search to its data provider. No name, phone number, utility account number or sign-in is required.
- See [data sources and known limitations](SOURCES.md).

### Build

Open the project in Android Studio with JDK 17 and Android SDK 35. On the command line use Gradle 8.9 and `gradle assembleDebug`. The optional Linux `./build-local.sh` uses Build Tools 35.0.0 and JDK or ECJ. The APK in Releases is not a Google Play release. From 0.2.6 it is signed with a permanent release key, so remove any earlier version first. The signing key is not published; builds signed with a different key cannot update the binary release in place. Without `SVITLO_KEYSTORE_PROPERTIES` the script signs the APK with a test key.
