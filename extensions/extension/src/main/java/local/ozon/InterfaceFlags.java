package local.ozon;

import java.util.LinkedHashMap;
import java.util.Map;

/** UI-only boolean keys confirmed in FeatureServiceImpl consumers. */
final class InterfaceFlags {
    private static final String CATALOG = "mobile_catalog";
    private static final String PDP = "mobile_pdp";
    private static final String FRESH = "mobile_express";
    private static final String TRAVEL = "mobile_travel";

    static final Map<String, InterfaceFlags> ALL = new LinkedHashMap<>();
    final String section, service, key, title, description;
    volatile Boolean observed;
    volatile Boolean override;

    private InterfaceFlags(String section, String service, String key, String title, String description) {
        this.section = section;
        this.service = service;
        this.key = key;
        this.title = title;
        this.description = description;
        if (ALL.put(key, this) != null) throw new IllegalStateException(key);
    }

    static InterfaceFlags find(String key, String service) {
        InterfaceFlags entry = ALL.get(key);
        return entry != null && entry.service.equals(service) ? entry : null;
    }

    boolean resolve(boolean original) {
        observed = original;
        Boolean local = override;
        return local == null ? original : local;
    }

    static {
        String search = "Поиск";
        new InterfaceFlags(search, CATALOG, "redesigned_search_bar_enabled",
                "Новая строка поиска",
                "Меняет оформление поля поиска, скругление углов и вид подсказок под строкой.");
        new InterfaceFlags(search, CATALOG, "keepSuggestions",
                "Сохранять подсказки",
                "При возврате из результатов поиска оставляет на экране предыдущие подсказки.");
        new InterfaceFlags(search, CATALOG, "hide_keyboard_after_returning_to_abandoned_search",
                "Скрывать клавиатуру при возврате",
                "Если вы прервали поиск и вернулись к нему, клавиатура остаётся скрытой до касания строки.");
        new InterfaceFlags(search, CATALOG, "hide_tabbar_completely_seller_miniapp",
                "Больше места для товаров продавца",
                "Скрывает нижнюю панель в результатах поиска внутри витрины продавца.");

        String product = "Карточка товара";
        new InterfaceFlags(product, PDP, "pdp_widget_image_placeholder",
                "Заглушки для изображений",
                "Показывает место под изображение, пока оно загружается в карточке товара.");
        new InterfaceFlags(product, PDP, "rich_content_zoom_onboarding_enabled",
                "Подсказка об увеличении",
                "Разрешает подсказку о том, как увеличить иллюстрации в описании товара. Уже просмотренная подсказка может не появиться снова.");
        new InterfaceFlags(product, PDP, "installment_shimmer_scroll_pause_enabled",
                "Пауза анимации при прокрутке",
                "Приостанавливает мерцание загружаемого блока рассрочки, пока вы листаете карточку.");
        new InterfaceFlags(product, PDP, "characteristics_compose_enabled",
                "Новый блок характеристик",
                "Переключает характеристики на версию с Jetpack Compose. Набор характеристик остаётся прежним.");

        String common = "Навигация и фото";
        new InterfaceFlags(common, "mobile_config", "smooth_atom_scroll_to_widget",
                "Плавные переходы по странице",
                "При переходе к разделу внутри страницы плавно прокручивает её до нужного блока.");
        new InterfaceFlags(common, CATALOG, "android_navigation_slider_optimization_enabled",
                "Подготовка карусели категорий",
                "Заранее подготавливает элементы горизонтальной ленты категорий, чтобы уменьшить задержку при прокрутке.");
        new InterfaceFlags(common, CATALOG, "camera_first_media_pick",
                "Камера при выборе фото",
                "При добавлении фото сначала предлагает сделать снимок. Разрешение на доступ к камере выдаётся отдельно.");

        String fresh = "Ozon fresh";
        new InterfaceFlags(fresh, FRESH, "is_fresh_tabbar_visible",
                "Нижнее меню Fresh",
                "Показывает панель разделов внизу главной страницы Fresh.");
        new InterfaceFlags(fresh, FRESH, "is_fav_in_tabbar_enabled",
                "Избранное в меню Fresh",
                "Добавляет вкладку «Избранное», когда в Fresh доступно нижнее меню.");
        new InterfaceFlags(fresh, FRESH, "fresh_turn_off_tabbar_elevation",
                "Панель без тени",
                "Убирает тень над нижней панелью Fresh.");

        String hotels = "Отели";
        new InterfaceFlags(hotels, TRAVEL, "hotels_gallery_zoom_enabled",
                "Увеличение фотографий отеля",
                "Позволяет приближать фотографии в полноэкранной галерее отеля.");
        new InterfaceFlags(hotels, TRAVEL, "gallery_overscroll_transition_enabled",
                "Переход за край галереи",
                "Позволяет перейти к следующему экрану галереи, если продолжить листать за краем подборки фото отеля.");
    }
}
