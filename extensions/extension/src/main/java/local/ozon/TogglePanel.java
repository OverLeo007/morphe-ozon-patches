package local.ozon;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

public final class TogglePanel {
    private static final String STORE = "local.ozon.interface.v1";
    private static volatile SharedPreferences prefs;
    private static volatile Object reader;
    private static final WeakHashMap<ViewGroup, Boolean> watched = new WeakHashMap<>();
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private TogglePanel() {}

    public static void init(Context context) {
        if (prefs != null) return;
        try {
            SharedPreferences storage = context.getApplicationContext().getSharedPreferences(STORE, 0);
            for (InterfaceFlags flag : InterfaceFlags.ALL.values()) {
                if (storage.contains(flag.key)) flag.override = storage.getBoolean(flag.key, false);
            }
            prefs = storage;
        } catch (RuntimeException unavailable) {
            // Device-protected startup. Retry when settings open.
        }
    }

    public static boolean resolve(Object tool, String key, String service, boolean original) {
        if (reader == null) reader = tool;
        InterfaceFlags flag = InterfaceFlags.find(key, service);
        return flag == null ? original : flag.resolve(original);
    }

    // Read the same namespace as getBooleanKey, below our hook. Never write to Ozon's store.
    private static void refresh() {
        Object tool = reader;
        if (tool == null) return;
        try {
            Class<?> ns = Class.forName("ru.ozon.app.android.abtool.AbToolNamespace");
            Object standard = ns.getField("DEFAULT").get(null);
            Method get = tool.getClass().getMethod("getBoolean", String.class, String.class, ns);
            for (InterfaceFlags flag : InterfaceFlags.ALL.values()) {
                try {
                    flag.observed = (Boolean) get.invoke(tool, flag.key, flag.service, standard);
                } catch (ReflectiveOperationException ignored) {
                    // Keep the last value observed during normal use.
                }
            }
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            // Unread flags are explicitly marked as unknown.
        }
    }

    public static void onHeader(View avatar) {
        avatar.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                if (!(view.getParent() instanceof ViewGroup)) return;
                ViewGroup list = (ViewGroup) view.getParent();
                if (watched.put(list, true) == null) new SettingsList(list);
            }
            @Override public void onViewDetachedFromWindow(View view) {}
        });
    }

    private static final class SettingsList implements ViewTreeObserver.OnGlobalLayoutListener,
            View.OnAttachStateChangeListener, Runnable {
        final ViewGroup list;
        final int titleId;
        boolean queued;
        SettingsList(ViewGroup list) {
            this.list = list;
            Context c = list.getContext();
            titleId = c.getResources().getIdentifier("cell_center_title", "id", c.getPackageName());
            list.addOnAttachStateChangeListener(this);
            list.getViewTreeObserver().addOnGlobalLayoutListener(this);
            onGlobalLayout();
        }
        @Override public void onGlobalLayout() {
            if (!queued && titleId != 0) queued = list.post(this);
        }
        @Override public void onViewAttachedToWindow(View view) {}
        @Override public void onViewDetachedFromWindow(View view) {
            list.removeCallbacks(this);
            list.removeOnAttachStateChangeListener(this);
            list.getViewTreeObserver().removeOnGlobalLayoutListener(this);
            watched.remove(list);
        }
        @Override public void run() {
            queued = false;
            if (!list.isAttachedToWindow()) return;
            for (int i = 0; i < list.getChildCount(); i++) {
                View item = list.getChildAt(i);
                if (!(item instanceof FrameLayout)) continue;
                FrameLayout frame = (FrameLayout) item;
                View label = frame.findViewById(titleId);
                boolean theme = label instanceof TextView && "Тема".contentEquals(((TextView) label).getText());
                Row row = null;
                for (int j = 0; j < frame.getChildCount(); j++) {
                    if (frame.getChildAt(j) instanceof Row) row = (Row) frame.getChildAt(j);
                }
                if (!theme && row != null) frame.removeView(row);
                if (!theme || row != null || frame.getHeight() == 0) continue;
                int height = frame.getHeight() - frame.getPaddingTop() - frame.getPaddingBottom();
                if (height <= 0) continue;
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(MATCH, WRAP);
                lp.topMargin = height;
                frame.addView(new Row((TextView) label, frame), lp);
            }
        }
    }

    private static final class Row extends LinearLayout {
        Row(TextView sample, FrameLayout frame) {
            super(sample.getContext());
            Context c = getContext();
            int[] start = new int[2], parent = new int[2];
            sample.getLocationInWindow(start);
            frame.getLocationInWindow(parent);
            int inset = Math.max(dp(c, 16), start[0] - parent[0] - frame.getPaddingLeft());
            setPadding(inset, dp(c, 10), inset, dp(c, 10));
            setMinimumHeight(dp(c, 52));
            setGravity(Gravity.CENTER_VERTICAL);
            setOrientation(HORIZONTAL);
            setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x22808080), null,
                    new android.graphics.drawable.ColorDrawable(Color.WHITE)));
            TextView title = new TextView(c);
            title.setText("Фича-тогглы");
            title.setTextColor(sample.getTextColors());
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sample.getTextSize());
            title.setTypeface(sample.getTypeface());
            addView(title, new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView next = new TextView(c);
            next.setText("›");
            next.setTextSize(25);
            next.setTextColor(sample.getCurrentTextColor());
            next.setAlpha(.48f);
            next.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(next, new LinearLayout.LayoutParams(WRAP, WRAP));
            setFocusable(true);
            setOnClickListener(v -> {
                init(c);
                if (prefs == null) {
                    Toast.makeText(c, "Не удалось открыть локальные настройки", Toast.LENGTH_SHORT).show();
                    return;
                }
                refresh();
                int rgb = sample.getCurrentTextColor();
                new Sheet(c, Color.red(rgb) + Color.green(rgb) + Color.blue(rgb) > 400).open();
            });
        }
    }

    private static int dp(Context c, int amount) {
        return Math.round(c.getResources().getDisplayMetrics().density * amount);
    }
    private static final class Sheet {
        final Context c;
        final Dialog dialog;
        final int bg, ink, muted, accent, track, divider;
        final List<Choice> choices = new ArrayList<>();
        final TextView reset;
        final TextView count;

        Sheet(Context context, boolean dark) {
            c = context;
            dialog = new Dialog(c, dark ? android.R.style.Theme_Material_Dialog_NoActionBar :
                    android.R.style.Theme_Material_Light_Dialog_NoActionBar);
            bg = dark ? 0xff191b21 : 0xffffffff;
            ink = dark ? 0xfff5f6fa : 0xff151820;
            muted = dark ? 0xffaeb7c9 : 0xff545e71;
            accent = dark ? 0xff93baff : 0xff0055dc;
            track = dark ? 0xff2b303b : 0xffedf1f8;
            divider = dark ? 0xff353b46 : 0xffe6eaf0;
            reset = label("Сбросить все", 15, accent, true);
            count = label("", 13, muted, false);
        }

        int px(int n) { return dp(c, n); }
        GradientDrawable surface(int color, int radius) {
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(color);
            shape.setCornerRadius(px(radius));
            return shape;
        }
        TextView label(String value, int sp, int color, boolean bold) {
            TextView t = new TextView(c);
            t.setText(value);
            t.setTextSize(sp);
            t.setTextColor(color);
            if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            t.setIncludeFontPadding(false);
            return t;
        }
        LinearLayout box(int direction) {
            LinearLayout b = new LinearLayout(c);
            b.setOrientation(direction);
            return b;
        }
        void line(LinearLayout parent) {
            View v = new View(c);
            v.setBackgroundColor(divider);
            parent.addView(v, MATCH, Math.max(1, px(1)));
        }

        void open() {
            LinearLayout root = box(LinearLayout.VERTICAL);
            root.setBackground(surface(bg, 24));
            root.setPadding(px(20), px(19), px(20), px(10));
            TextView head = label("Фича-тогглы", 23, ink, true);
            root.addView(head);
            count.setPadding(0, px(5), 0, px(15));
            root.addView(count);
            line(root);

            ScrollView scroll = new ScrollView(c);
            scroll.setVerticalScrollBarEnabled(false);
            LinearLayout body = box(LinearLayout.VERTICAL);
            scroll.addView(body, MATCH, WRAP);
            root.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
            TextView hint = label("«Как в Ozon» возвращает выбор приложению. Изменения действуют только на этом устройстве. Если вы не видите разницы, откройте нужный экран заново или перезапустите Ozon.", 14, muted, false);
            hint.setPadding(0, px(13), 0, 0);
            body.addView(hint);
            String section = null;
            for (InterfaceFlags flag : InterfaceFlags.ALL.values()) {
                if (!flag.section.equals(section)) {
                    section = flag.section;
                    TextView heading = label(section, 19, accent, true);
                    heading.setPadding(0, px(22), 0, px(2));
                    body.addView(heading);
                } else {
                    line(body);
                }
                choices.add(new Choice(flag, body));
            }
            line(root);
            LinearLayout footer = box(LinearLayout.HORIZONTAL);
            footer.setPadding(0, px(10), 0, 0);
            reset.setGravity(Gravity.CENTER_VERTICAL);
            reset.setMinHeight(px(48));
            reset.setOnClickListener(v -> {
                SharedPreferences.Editor edit = prefs.edit();
                for (InterfaceFlags f : InterfaceFlags.ALL.values()) {
                    edit.remove(f.key);
                    f.override = null;
                }
                edit.apply();
                redraw();
            });
            footer.addView(reset, new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView done = label("Готово", 16, Color.WHITE, true);
            done.setBackground(surface(0xff005bff, 14));
            done.setGravity(Gravity.CENTER);
            done.setPadding(px(24), px(10), px(24), px(10));
            done.setMinHeight(px(48));
            done.setOnClickListener(v -> dialog.dismiss());
            footer.addView(done);
            root.addView(footer);
            redraw();
            dialog.setContentView(root);
            Window w = dialog.getWindow();
            if (w == null) return;
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.show();
            android.util.DisplayMetrics metrics = c.getResources().getDisplayMetrics();
            w.setLayout(Math.min(metrics.widthPixels - px(24), px(520)), (int) (metrics.heightPixels * .86f));
        }

        void redraw() {
            int manual = 0;
            for (Choice choice : choices) {
                if (choice.flag.override != null) manual++;
                choice.show();
            }
            count.setText("OverLeo's patches  ·  Вручную " + manual + " из " + choices.size());
            reset.setEnabled(manual != 0);
            reset.setAlpha(manual == 0 ? .45f : 1f);
        }

        final class Choice {
            final InterfaceFlags flag;
            final TextView[] buttons = new TextView[3];
            Choice(InterfaceFlags f, LinearLayout body) {
                flag = f;
                TextView name = label(f.title, 16, ink, true);
                name.setPadding(0, px(14), 0, px(4));
                body.addView(name);
                TextView description = label(f.description, 14, muted, false);
                description.setPadding(0, 0, 0, px(7));
                body.addView(description);
                String state = f.observed == null ? "ещё не получено" : f.observed ? "включено" : "выключено";
                TextView original = label("В Ozon — " + state, 13, muted, false);
                original.setPadding(0, 0, 0, px(9));
                body.addView(original);
                LinearLayout modes = box(LinearLayout.HORIZONTAL);
                modes.setBackground(surface(track, 13));
                modes.setPadding(px(3), px(3), px(3), px(3));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
                lp.bottomMargin = px(15);
                body.addView(modes, lp);
                String[] names = {"Как в Ozon", "Вкл", "Выкл"};
                for (int i = 0; i < buttons.length; i++) {
                    final int index = i;
                    TextView b = buttons[i] = label(names[i], 14, ink, true);
                    b.setGravity(Gravity.CENTER);
                    b.setMinHeight(px(42));
                    b.setPadding(px(4), px(6), px(4), px(6));
                    b.setFocusable(true);
                    b.setContentDescription(f.title + ", " + names[i]);
                    b.setOnClickListener(v -> {
                        SharedPreferences.Editor edit = prefs.edit();
                        if (index == 0) {
                            flag.override = null;
                            edit.remove(f.key);
                        } else {
                            flag.override = index == 1;
                            edit.putBoolean(f.key, index == 1);
                        }
                        edit.apply();
                        redraw();
                    });
                    modes.addView(b, new LinearLayout.LayoutParams(0, MATCH, i == 0 ? 1.65f : 1));
                }
            }

            void show() {
                int selected = flag.override == null ? 0 : flag.override ? 1 : 2;
                for (int i = 0; i < buttons.length; i++) {
                    TextView b = buttons[i];
                    b.setSelected(i == selected);
                    b.setTextColor(i == selected ? Color.WHITE : ink);
                    b.setBackground(i == selected ? surface(0xff005bff, 10) : null);
                }
            }
        }
    }
}
