# Чистая витрина

Шесть независимых патчей для Ozon на Android. Проект совместим с Morphe Manager. Его поддерживает [OverLeo007](https://github.com/OverLeo007). Это сторонний источник, не связанный с Ozon или командой Morphe.

<a href="https://morphe.software/add-source?github=OverLeo007/morphe-ozon-patches">
  <img src=".github/assets/add-to-morphe.svg" alt="Добавить источник в Morphe Manager" height="48">
</a>

## Установка на Android

1. Установите [Morphe Manager](https://github.com/MorpheApp/morphe-manager/releases/latest).
2. Откройте [ссылку на источник](https://morphe.software/add-source?github=OverLeo007/morphe-ozon-patches) на телефоне. Подтвердите добавление и выберите **Ozon**. Для ручного добавления в разделе источников вставьте `https://github.com/OverLeo007/morphe-ozon-patches`.
3. Выберите исходный APK **Ozon 19.48.1** с кодом версии **2738** (`ru.ozon.app.android`, Android 8.0 или новее). [Официальная ссылка Ozon](https://ir.ozone.ru/s3/release-app/ozonapp_android/stable.apk) ведёт на текущую версию. Если версия изменилась, проверьте список поддерживаемых версий ниже. В репозитории нет APK Ozon.
4. Отметьте нужные патчи, запустите обработку и дождитесь завершения. Установите результат через Manager.

Если ссылка на источник не открывается, скачайте файл `.mpp` из [стабильного выпуска](https://github.com/OverLeo007/morphe-ozon-patches/releases/latest) и откройте его в Manager. Для автоматического получения обновлений используйте источник GitHub.

**При первой установке проверьте подпись.** Manager подписывает результат своим ключом. Android не установит его поверх Ozon с другой подписью. Удаление приложения стирает его локальные данные. Заранее убедитесь, что сможете снова войти в аккаунт. Для следующих обновлений сохраните ключ Manager и используйте его повторно.

## Что меняется

Фильтры интерфейса убирают рекламные карточки, баннеры, плавающий промоблок и подсказку «Товары за 1 ₽». На главной товары заполняют свободные места в исходном порядке. Строки категорий сохраняются. Продвигаемые товары без отдельной рекламной разметки могут остаться в выдаче.

Патчи приватности ограничивают AppsFlyer и отключают отправку отчётов Sentry. События самого Ozon и запросы рекомендаций сохраняются. Некоторые рекламные ссылки могут открываться иначе. Для изменения только интерфейса отключите **Limit AppsFlyer attribution** и **Disable Ozon Sentry reports**.

## Поддерживаемые версии и патчи

<!-- PATCHES_START -->
> **[v1.0.1-dev.1](https://github.com/OverLeo007/morphe-ozon-patches/releases/tag/v1.0.1-dev.1)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`dev`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**6 patches** across **1 app**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Ozon**](PATCHES.md#ozon-ruozonappandroid) | 6 | `19.48.1` | [`ru.ozon.app.android`](https://play.google.com/store/apps/details?id=ru.ozon.app.android) |
<!-- PATCHES_END -->

## Автоматическая проверка Ozon

[Check Ozon](https://github.com/OverLeo007/morphe-ozon-patches/actions/workflows/check-ozon.yml) дважды в сутки, в 03:23 и 15:23 UTC, скачивает стабильный APK с сайта Ozon. Задача проверяет подпись издателя, имя пакета, минимальную версию Android и номер сборки. Если версия и код сборки совпадают с [Target.kt](patches/src/main/kotlin/local/ozon/Target.kt), повторного выпуска нет.

Для новой сборки GitHub Actions запускает тесты раскладки, собирает пакет и проверяет каталог для Manager. Morphe Desktop применяет все шесть патчей с `--validate`. Скрипт проверяет отчёт, структуру и версию пересобранного APK. Автоматический выпуск из `main` разрешён только после успешной проверки. В GitHub Releases попадает пакет `.mpp`. Исходный и изменённый APK остаются на временной машине.

Если проверка не прошла, откройте журнал задачи `verify`. Для повторного запуска выберите **Run workflow** в ветке `main`. По умолчанию ручной запуск проверяет даже текущую версию и ничего не публикует. Для выпуска совместимой новой версии установите флажок **Publish a compatible newer build from main**.

Проверка не запускает Ozon на устройстве. После обновления проверьте на телефоне прокрутку ленты, отступы карточек, поиск и открытие товара. После 60 дней без активности в публичном репозитории [GitHub отключает расписание](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule). Возобновить его можно через **Actions → Check Ozon → Enable workflow**.

## Сборка и обновление

Нужны JDK 21 и Android SDK. Выполните `./gradlew buildAndroid` (в Windows — `.\gradlew.bat buildAndroid`). Результат появится в `patches/build/libs/`.

Если новая версия Ozon несовместима, адаптируйте патчи и [Target.kt](patches/src/main/kotlin/local/ozon/Target.kt) в ветке `dev`. Проверьте APK с помощью [Morphe Desktop](https://github.com/MorpheApp/morphe-desktop/releases/latest) и параметра `patch --validate`.

Изменения вносите в ветку `dev`. Коммиты с префиксом `feat:` или `fix:` запускают предварительный выпуск. Для стабильного выпуска объедините `dev` с `main` через merge commit. [Процесс выпуска](.github/workflows/release.yml) проверяет раскладку, собирает пакет и обновляет каталог Manager.

Основа проекта — [официальный шаблон](https://github.com/MorpheApp/morphe-patches-template). Действуют [GPLv3](LICENSE) и [дополнительные условия](NOTICE).
