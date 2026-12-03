# Kotlin Flow: как остановить и продолжить загрузку

Импорт читает список файлов по страницам. `ReaderImpl.readLines` возвращает холодный `Flow<FileData>`: страница запрашивается только тогда, когда нужна следующая запись. `SenderImpl` передаёт каждое совпадение в индексатор `lab.fixed.Indexer` и публикует состояние в `progress: StateFlow<ImportProject>`. Состояние относится к одному запуску импорта.

## Структура

| Путь | Что внутри |
| --- | --- |
| `fixed/src/main/kotlin/lab/fixed/flow/Repository.kt` | Три страницы из таблицы задания (`RepositoryImpl`). |
| `fixed/src/main/kotlin/lab/fixed/flow/PageLoader.kt` | Загрузка страницы по номеру, журнал запросов `getHistory()`, имитация сбоя страницы `problemPage`. |
| `fixed/src/main/kotlin/lab/fixed/flow/Reader.kt` | Холодный `Flow`: фильтр по расширению и лимит файлов, остановка после лимита, запоминание страницы с ошибкой `errorPage`. |
| `fixed/src/main/kotlin/lab/fixed/flow/Sender.kt` | Сбор потока в индексатор, статусы `AT_WORK`, `DONE`, `ERROR`, `CANCELLED`, `restart()`, `repeatWithLastCorrectPage()`. |
| `fixed/src/main/kotlin/lab/fixed/flow/FileData.kt` | Модели `FileData`, `Page`, `Status`, `ImportProject` (с полем `problemPage`). |
| `proof/src/test/kotlin/lab/proof/flowlab/` | JUnit-тесты: `Check4Point`, `Check5Point`, `Check6Point`, а также вспомогательный `TestLoaders.kt` (`BlockingPageLoader`). |

## Запуск тестов

В PowerShell (Windows):

```powershell
.\gradlew.bat :proof:cleanTest :proof:test --tests "lab.proof.flowlab.*"
```

В Linux и macOS:

```bash
./gradlew :proof:cleanTest :proof:test --tests "lab.proof.flowlab.*" --console=plain
```

Полная сборка всего проекта, включая остальные тесты:

```powershell
.\gradlew.bat build
```

`cleanTest` нужен, чтобы тесты выполнялись заново, а не брались из кэша Gradle.

## Как устроен повтор и продолжение

- `reader.fixPage()` исправляет страницу с ошибкой: запоминает её как точку старта и снимает сбой в загрузчике.
- `sender.repeatWithLastCorrectPage()` повторяет последний запуск (то же расширение и лимит) с текущего места. Без `fixPage()` ошибка на той же странице повторится.
- `sender.restart()` сбрасывает прогресс, индексатор и страницу старта. Следующий `sendLines` начинает импорт с нуля.
- Если `sendLines` вызван с другим расширением, чем у предыдущего запуска, импорт тоже начинается заново.

## Что проверяют тесты

| Тест | Проверка |
| --- | --- |
| `check cold flow point 1` | Создание холодного потока не запускает загрузку: прогресс пустой, журнал пуст. Каждый сбор потока начинается с первой страницы. |
| `check kt limit 3 files` | Расширение `kt`, лимит 3: `DONE`, 3 файла, 24 строки, страницы `[1, 2]`. |
| `check java limit 3 files` | Нет файлов с расширением `java`: `DONE`, 0 файлов, 0 строк, страницы `[1, 2, 3]`. |
| `check second observer` | Наблюдатель, подписавшийся во время ожидания страницы 2, видит `AT_WORK`, 1 файл, 12 строк. После разрешения: `DONE`, 3 файла, 24 строки. |
| `check when client throw exception on 2 page` | Ошибка на странице 2: `ERROR`, 1 файл, 12 строк, `problemPage = 2`. |
| `check when client await second page` | Отмена во время ожидания страницы 2: `CANCELLED`, 1 файл, 12 строк, корутина отменена. |
| `user click stop` (`Check4Point`) | То же для отмены, с проверкой состояния после завершения корутины. |
| `check after continue` | Продолжение после `fixPage()`: `DONE`, 3 файла, 24 строки, страницы `[1, 2, 2]`. |
| `check full repeat` (`Check5Point`) | Повтор без исправления страницы снова падает на странице 2: журнал `[1, 2, 1, 2]`. |
| `check after restart` | Новый импорт после `fixPage()` и `restart()`: страницы 1 и 2 запрашиваются заново, 24 строки. |
| `test where we have 2 kt files with limit 3` | В данных ровно два подходящих файла: `DONE`, 2 файла, 3 строки, страницы `[1, 2]`. |

## Результат запуска тестов

```text
> Task :proof:compileKotlin NO-SOURCE
> Task :fixed:compileKotlin UP-TO-DATE
> Task :proof:compileTestKotlin UP-TO-DATE
> Task :proof:test UP-TO-DATE

BUILD SUCCESSFUL
```

## Сценарии запуска

Ниже описано поведение, которое проверяют тесты: какие страницы запрашиваются и какое состояние видит пользователь. Эти значения задаёт тестовый репозиторий (`RepositoryImpl`), а не консольный вывод программы.

### Обычный запуск

Импорт `kt`, лимит 3:

```text
запрошенные страницы: [1, 2]
индексатор: Main.kt (12), Parser.kt (7), Report.kt (5)
состояние для пользователя: ImportProject(status=DONE, recorderLines=24, files=3, problemPage=null)
```

После второго файла на второй странице лимит достигнут, поэтому страница 3 не запрашивается.

### Прерванный запуск: ошибка на странице 2

Клиент выбрасывает ошибку при загрузке страницы 2:

```text
запрошенные страницы: [1, 2]
индексатор: Main.kt (12)
состояние для пользователя: ImportProject(status=ERROR, recorderLines=12, files=1, problemPage=2)
```

Продолжение после исправления страницы (`reader.fixPage()` и `sender.repeatWithLastCorrectPage()`):

```text
запрошенные страницы: [1, 2, 2]
состояние для пользователя: ImportProject(status=DONE, recorderLines=24, files=3, problemPage=null)
```

### Прерванный запуск: пользователь нажал «Стоп»

Корутина отменяется, пока страница 2 ждёт ответа:

```text
запрошенные страницы: [1, 2]
состояние для пользователя: ImportProject(status=CANCELLED, recorderLines=12, files=1, problemPage=null)
```

Отмена доходит до вызывающего кода как отмена корутины. Новые файлы после неё не учитываются.

## Ограничения

- Состояние хранится только в памяти и теряется при завершении программы.
- Ошибка и отмена сохраняют частичный результат. Продолжить можно с той же страницы, на которой произошёл сбой; перезапуск начинает импорт заново.