## 1. Объектно-ориентированная реализация на Java

### 1.1. Окружение и сборка

| Параметр | Значение |
|---|---|
| JDK | OpenJDK 21.0.13 (в репозиториях Debian на боксе нет пакета 17); в `pom.xml` указано `maven.compiler.release = 17`, поэтому код компилируется под Java 17 и не использует ничего новее |
| Сборка | Maven 3.9.9, `mvn package` → `target/zhbi-order-0.1.0-SNAPSHOT.jar` (Main-Class `ru.mirea.zhbi.Main`) |
| Тесты | JUnit 5.10.2 (maven-surefire 3.2.5) |
| Стиль | Google Java Style, проверка `mvn checkstyle:check` (maven-checkstyle-plugin 3.3.1, конфигурация `google_checks.xml`, предупреждения считаются ошибками; плагин запускается из командной строки, в `pom.xml` не прописан): **0 нарушений**; `mvn javadoc:javadoc` — BUILD SUCCESS |
| Запуск | `java -jar target/zhbi-order-0.1.0-SNAPSHOT.jar --demo` (демо) или без аргументов (меню) |

Объём: 48 файлов `.java` в `src/main` (1 186 строк кода без комментариев и пустых строк, 681 строка комментариев и Javadoc) и 1 тестовый файл (108 строк, 6 тестов). Подсчёт — `cloc`, см. раздел 2.

### 1.2. Пакеты

| Пакет | Что лежит | Файлов |
|---|---|---|
| `ru.mirea.zhbi.model` | предметная область: изделия, оборудование, заказы, план, склад, рейсы | 25 |
| `ru.mirea.zhbi.repository` | интерфейс `Repository<K, T>`, хранилище в памяти, репозиторий изделий | 3 |
| `ru.mirea.zhbi.factory` | `ProductFactory` — создание изделия нужного класса по марке | 1 |
| `ru.mirea.zhbi.service` | алгоритмы А1–А5 и операции с заказами | 13 |
| `ru.mirea.zhbi.exception` | собственные исключения | 3 |
| `ru.mirea.zhbi.util` | таблицы ГОСТ 18105-2018 и интерполяция | 1 |
| `ru.mirea.zhbi.data` | условные демо-данные (те же, что в Python на этапе 2) | 1 |
| `ru.mirea.zhbi` | `Main` — демо-прогон и меню | 1 |

Соответствие логической модели этапа 2: сущность «Изделие» → `PrecastProduct` и подклассы; «Форма», «Камера ТВО» → `Form`, `CuringChamber` (общий родитель `Equipment`); «Заказ», «Позиция заказа» → `Order`, `OrderItem`; «Строка плана формования» → `PlanRow`; «Партия/испытание» → `StrengthResult`; «Штабель», «Единица на складе» → `StorageStack`, `StoredUnit`; «Транспортное средство», «Рейс» → `Vehicle`, `Trip`.

### 1.3. Диаграммы классов

Одна диаграмма на всё получается нечитаемой, поэтому их три (PlantUML, исходники `.puml` лежат рядом с картинками в `docs/etap3/uml/`):

![Диаграмма классов 1 — model](uml/01_model.png)

![Диаграмма классов 2 — repository, factory, exception, util, data](uml/02_infra.png)

![Диаграмма классов 3 — service](uml/03_service.png)

Обозначения: треугольная стрелка со сплошной линией — наследование (`extends`), с пунктирной — реализация интерфейса (`implements`), ромб — агрегация/композиция («штабель содержит единицы»), пунктирная стрелка — зависимость («использует/создаёт»). `«record»` — неизменяемый класс-запись Java.

### 1.4. Концепции ООП на примерах из кода (коротко)

**Класс и объект.** Класс — это чертёж, объект — конкретная вещь по чертежу. `Vehicle` — класс «машина», `new Vehicle("А123ВС77", 20.0)` — конкретная машина грузоподъёмностью 20 т.

**Инкапсуляция** — данные объекта закрыты (`private`), менять их можно только через методы, которые следят за правилами. Пример — `model/StorageStack.java`: сам стек `units` закрыт (строка 18), положить изделие можно только через `push()` (строки 53–58), а `push()` не даст положить в однородный штабель чужую марку и бросит `IllegalStateException`. В Python-версии штабель был просто списком в словаре, и испортить его мог любой код.

**Наследование** — общий код пишется один раз в родителе. `PrecastProduct` (абстрактный) хранит марку, объём, массу, класс бетона и т. д. и проверяет их в конструкторе (`model/PrecastProduct.java:29–44`); `HollowCoreSlab`, `FoundationBlock`, `Pile`, `WellRing`, `Lintel` только вызывают `super(spec)` и добавляют своё. Аналогично `Equipment` → `Form`, `CuringChamber`.

**Абстрактный класс и абстрактный метод** — «родитель знает, что метод должен быть, но не знает, как он работает». `PrecastProduct.category()` и `storageRule()` объявлены `abstract` (строки 51, 58): у плиты правило складирования «плашмя на подкладках, до 8 рядов» (`HollowCoreSlab.java:21–23`), у кольца — своё. Создать объект просто «изделие» нельзя — только конкретный вид.

**Полиморфизм** — один вызов, разное поведение в зависимости от реального класса объекта. `Equipment.formsPerDay()`: форма даёт 1 оборот в сутки, камера — столько, сколько в неё входит форм. Метод объявлен один раз в `Equipment`, а `Main.java:59` и `:62` вызывают его у форм и у камер — вызов одинаковый, результат разный, проверять «что это за оборудование» не нужно. Ещё пример — `StrengthAssessmentService.assess()` (`service/StrengthAssessmentService.java:30–38`): перебирает стратегии и вызывает `evaluate()`, не зная, схема В это или Г.

**Интерфейс** — «договор»: какие методы должны быть, без реализации. `Scheduler` (метод `schedule`), `LoadPlanner` (`plan`), `StrengthEvaluator` (`supports`, `evaluate`), `Repository<K, T>` (`save`, `findById`, `findAll`). Плюс: можно написать другой планировщик (например, с учётом переналадки форм) и подставить его вместо `EddScheduler`, не трогая `Main`.

**Обобщения (generics)** — `Repository<K, T>`: один код хранилища для любых типов. `InMemoryRepository<String, Order>` хранит заказы по номеру, `ProductRepository extends InMemoryRepository<String, PrecastProduct>` — изделия по марке. Ключ достаётся функцией `keyExtractor` (`repository/InMemoryRepository.java:18, 31`), например `Order::id`.

**enum** — фиксированный набор значений, каждое может иметь поля: `ConcreteClass.B25` знает свою прочность 25,0 МПа, `ProductCategory.SLAB` — название и номер ГОСТ, `OrderStatus` — «принят / в производстве / отгружен». Опечатка вроде `"B52"` невозможна — компилятор не пропустит.

**record** — короткая запись неизменяемого класса-«носителя данных»: Java сама генерирует конструктор, геттеры, `equals`, `hashCode`, `toString`. `record Vehicle(String plate, double capacityT)` — одна строка вместо ~40. В компактном конструкторе можно проверить данные: `FormType` не даст создать форму с 0 мест.

**Исключения** — `ZhbiException extends RuntimeException` и наследники `UnknownProductException` (неизвестная марка, бросает `ProductRepository.require` и `ProductFactory.create`) и `InsufficientDataException` (меньше 2 значений прочности — нельзя посчитать СКО). В Python неизвестная марка приводила к `KeyError` где-то в глубине словаря `PRODUCTS[mark]`; в Java — исключение своего типа с понятным текстом, которое можно отдельно перехватить (`catch (UnknownProductException e)`).

**Коллекции** (где и зачем):

| Коллекция | Где | Зачем |
|---|---|---|
| `PriorityQueue` (двоичная куча) | `EddScheduler.java:82`, `WarehouseService.java:89` | очередь позиций по сроку (EDD); отбор со склада — самая ранняя партия сверху штабелей (FIFO) за O(log n) |
| `TreeMap` / `NavigableMap` | `GostTables.java:33, 48–49`; `WarehouseService.java:21`; `MaterialPlanner.java:55` | таблицы ГОСТ с поиском соседних точек `floorEntry`/`ceilingEntry` для интерполяции; штабели по номеру; материалы по алфавиту |
| `ArrayDeque` (как стек) | `StorageStack.java:18` | штабель: кладём и снимаем сверху за O(1) |
| `HashMap` / `LinkedHashMap` | `EddScheduler.java:85–88`, `InMemoryRepository.java:17` | поиск за O(1); `Linked…` сохраняет порядок добавления — вывод совпадает с Python |
| `HashSet` | `Main.java:151` | множество «активных» статусов для фильтра заказов |
| `ArrayList` | везде для результатов | обычный список |
| `LinkedList` | `FirstFitDecreasingPlanner.java:17` | очередь свободных машин (берём из начала) |

### 1.5. Паттерны проектирования

1. **Стратегия (Strategy) + Шаблонный метод (Template Method)** — оценка прочности по ГОСТ 18105-2018. Интерфейс `StrengthEvaluator`, две стратегии: `BatchVariationEvaluator` (схема В, n ≥ 20, K_T по коэффициенту вариации из таблицы) и `FixedCoefficientEvaluator` (схема Г, n < 20, K_T = 1,28). Общая часть — расчёт R_T = K_T · B_норм и проверка условий приёмки — написана один раз в `AbstractStrengthEvaluator.evaluate()` (`service/AbstractStrengthEvaluator.java:37–51`, метод `final`, подклассы его не переопределяют), подклассы задают только `scheme()`, `kt()` и `rejectReason()`.
   *Обоснование:* в ГОСТ есть ещё схемы А и Б (по текущему контролю производства); при необходимости добавляется новый класс-стратегия, а `StrengthAssessmentService` и `Main` не меняются (принцип открытости/закрытости). В Python выбор схемы — это `if n >= 20 … else …` внутри одной функции, и новая схема означает правку этой функции.
2. **Репозиторий (Repository)** — `Repository<K, T>` / `InMemoryRepository`. Сервисы работают с интерфейсом и не знают, где лежат данные. Сейчас — в памяти; на следующем этапе можно написать `JdbcOrderRepository` поверх PostgreSQL (схема БД есть с этапа 2), и сервисы останутся прежними; в тестах — подставлять память.
3. Дополнительно — **Фабрика (Simple Factory)** `ProductFactory.create()` (`factory/ProductFactory.java:28–38`): по буквенному индексу марки (ПК, ФБС, С, КС, ПБ) создаёт объект нужного подкласса; остальной код не пишет `new HollowCoreSlab(…)` сам.

### 1.6. Соответствие алгоритмам этапа 2

| Алгоритм (этап 2, Python) | Java |
|---|---|
| А1 `scheduling.schedule_edd` | `Scheduler` → `EddScheduler` (+ внутренний класс `Task`), результат `Schedule(rows, summaries)` |
| А2 `materials.calc_requirements`, `check_stock` | `MaterialPlanner.requirements()`, `deficits()` → `record Deficit` |
| А3 `strength.assess_batch` | `StrengthAssessmentService` + стратегии В/Г, `SeriesStats.of()` |
| А4 `warehouse.place_batch`, `pick_units` | `WarehouseService.place()` → `record Placement`, `pick()` |
| А5 `shipping.pack_ffd` | `LoadPlanner` → `FirstFitDecreasingPlanner`, `Trip`, `record Result` |
| `orders.py` (сортировка, бинарный поиск, фильтр) | `OrderService.sortedByDue()`, `find()` (`Collections.binarySearch`), `byStatus(Set)` |
