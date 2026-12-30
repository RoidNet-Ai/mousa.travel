package com.mousa.travel;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Travel Checklist: a simple, fully offline packing checklist.
 * Zero permissions, no ads, no account, no data collection.
 * Everything the user adds stays on the device and can be edited or deleted.
 */
public class MainActivity extends Activity {
    private static final int TEAL = Color.rgb(15, 118, 110);
    private static final int BLUE = Color.rgb(37, 99, 235);
    private static final int ORANGE = Color.rgb(249, 115, 22);
    private static final int INK = Color.rgb(18, 38, 51);
    private static final int MUTED = Color.rgb(92, 110, 122);
    private static final int BG = Color.rgb(255, 247, 237);
    private static final int CARD = Color.WHITE;

    private enum Screen { HOME, TYPE, LIST, READY, SETTINGS }

    private SharedPreferences prefs;
    private Screen screen = Screen.HOME;
    private long lastBackAt = 0;
    private boolean arabic = false;
    private String tripType = "city";
    private final Set<String> checked = new HashSet<>();
    private final List<String> customItems = new ArrayList<>();

    // Category -> items, English and Arabic in the same order.
    private static final Map<String, String[][]> DATA = new LinkedHashMap<>();
    static {
        DATA.put("Documents", new String[][]{
            {"Passport or ID card", "Ticket or booking", "Wallet", "Bank card", "Travel insurance papers"},
            {"جواز السفر أو الهوية", "التذكرة أو الحجز", "المحفظة", "البطاقة البنكية", "أوراق تأمين السفر"}});
        DATA.put("Clothes", new String[][]{
            {"Shirts", "Trousers or skirts", "Underwear", "Socks", "Sleepwear", "Comfortable shoes", "Light jacket"},
            {"قمصان", "بناطيل أو تنانير", "ملابس داخلية", "جوارب", "ملابس نوم", "حذاء مريح", "جاكيت خفيف"}});
        DATA.put("Care", new String[][]{
            {"Toothbrush and toothpaste", "Soap and shampoo", "Deodorant", "Hair brush", "Sunscreen", "Personal medicine"},
            {"فرشاة ومعجون أسنان", "صابون وشامبو", "مزيل عرق", "فرشاة شعر", "واقي شمس", "الأدوية الشخصية"}});
        DATA.put("Tech", new String[][]{
            {"Phone charger", "Power bank", "Earphones", "Charging cable", "Plug adapter"},
            {"شاحن الهاتف", "بطارية خارجية", "سماعات", "سلك الشحن", "محول قابس"}});
        DATA.put("In your bag", new String[][]{
            {"Water bottle", "Snacks", "Tissues", "Small bag for dirty clothes", "Pen"},
            {"قارورة ماء", "وجبات خفيفة", "مناديل", "كيس صغير للملابس المتسخة", "قلم"}});
    }
    private static final Map<String, String> CAT_AR = new LinkedHashMap<>();
    static {
        CAT_AR.put("Documents", "الأوراق");
        CAT_AR.put("Clothes", "الملابس");
        CAT_AR.put("Care", "العناية");
        CAT_AR.put("Tech", "الأجهزة");
        CAT_AR.put("In your bag", "في الحقيبة");
        CAT_AR.put("My items", "أغراضي");
    }
    private static final Map<String, String[][]> TRIP_EXTRA = new LinkedHashMap<>();
    static {
        TRIP_EXTRA.put("beach", new String[][]{{"Swimsuit", "Beach towel", "Sunglasses", "Sandals"},
            {"ملابس سباحة", "منشفة شاطئ", "نظارة شمسية", "صندل"}});
        TRIP_EXTRA.put("city", new String[][]{{"City map or saved places", "Small day bag", "Umbrella"},
            {"خريطة المدينة أو أماكن محفوظة", "حقيبة نهار صغيرة", "مظلة"}});
        TRIP_EXTRA.put("family", new String[][]{{"Kids clothes", "Kids snacks", "Wet wipes", "Favorite toy"},
            {"ملابس الأطفال", "وجبات الأطفال", "مناديل مبللة", "اللعبة المفضلة"}});
        TRIP_EXTRA.put("work", new String[][]{{"Laptop and charger", "Work papers", "Formal shirt", "Notebook"},
            {"اللابتوب والشاحن", "أوراق العمل", "قميص رسمي", "دفتر ملاحظات"}});
    }

    private String t(String en, String ar) { return arabic ? ar : en; }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        prefs = getSharedPreferences("travel_checklist", MODE_PRIVATE);
        arabic = prefs.getBoolean("arabic", false);
        tripType = prefs.getString("tripType", "city");
        checked.addAll(prefs.getStringSet("checked", new HashSet<>()));
        try {
            JSONArray arr = new JSONArray(prefs.getString("custom", "[]"));
            for (int i = 0; i < arr.length(); i++) customItems.add(arr.getString(i));
        } catch (Exception ignored) { }
        show(Screen.HOME);
    }

    private void save() {
        JSONArray arr = new JSONArray();
        for (String s : customItems) arr.put(s);
        prefs.edit().putBoolean("arabic", arabic).putString("tripType", tripType)
            .putStringSet("checked", new HashSet<>(checked)).putString("custom", arr.toString()).apply();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }
    private GradientDrawable heroBg() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{TEAL, BLUE});
        g.setCornerRadius(dp(24));
        return g;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setLineSpacing(0, 1.15f);
        return v;
    }
    private Button bigButton(String s, int bg, int fg) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(18); b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(round(bg, 16));
        b.setAllCaps(false);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        b.setLayoutParams(lp);
        return b;
    }
    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(CARD, 20));
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        c.setLayoutParams(lp);
        c.setElevation(dp(2));
        return c;
    }
    private void space(LinearLayout parent, int h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h)));
        parent.addView(v);
    }

    private List<String> allItemKeys() {
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, String[][]> e : DATA.entrySet())
            for (String item : e.getValue()[0]) keys.add(e.getKey() + "|" + item);
        String[][] extra = TRIP_EXTRA.get(tripType);
        if (extra != null) for (String item : extra[0]) keys.add("Trip|" + item);
        for (String item : customItems) keys.add("My items|" + item);
        return keys;
    }
    private int percent() {
        List<String> keys = allItemKeys();
        if (keys.isEmpty()) return 0;
        int done = 0;
        for (String k : keys) if (checked.contains(k)) done++;
        return done * 100 / keys.size();
    }
    private int doneCount() {
        int done = 0;
        for (String k : allItemKeys()) if (checked.contains(k)) done++;
        return done;
    }
    private String tripName(String type) {
        switch (type) {
            case "beach": return t("Beach trip", "رحلة شاطئ");
            case "family": return t("Family trip", "رحلة عائلية");
            case "work": return t("Work trip", "رحلة عمل");
            default: return t("City trip", "رحلة مدينة");
        }
    }

    private void show(Screen s) {
        screen = s;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setLayoutDirection(arabic ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(20), dp(20), dp(24));
        scroll.addView(body);
        root.addView(scroll);
        root.addView(bottomBar());

        switch (s) {
            case HOME: home(body); break;
            case TYPE: type(body); break;
            case LIST: list(body); break;
            case READY: ready(body); break;
            case SETTINGS: settings(body); break;
        }
        setContentView(root);
    }

    private View bottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.WHITE);
        bar.setPadding(dp(6), dp(4), dp(6), dp(6));
        bar.setElevation(dp(6));
        String[][] tabs = {
            {t("Home", "الرئيسية"), "HOME"},
            {t("Checklist", "القائمة"), "LIST"},
            {t("Ready", "الجاهزية"), "READY"},
            {t("Settings", "الإعدادات"), "SETTINGS"}};
        for (String[] tab : tabs) {
            Button b = new Button(this);
            b.setText(tab[0]); b.setTextSize(15); b.setAllCaps(false);
            boolean active = screen.name().equals(tab[1])
                || (screen == Screen.TYPE && tab[1].equals("HOME"));
            b.setTextColor(active ? Color.WHITE : TEAL);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setBackground(round(active ? TEAL : Color.rgb(230, 244, 241), 14));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            b.setLayoutParams(lp);
            final Screen target = Screen.valueOf(tab[1]);
            b.setOnClickListener(v -> show(target));
            bar.addView(b);
        }
        return bar;
    }

    private void hero(LinearLayout body, String title, String sub) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackground(heroBg());
        h.setPadding(dp(22), dp(24), dp(22), dp(24));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        h.setLayoutParams(lp);
        TextView plane = text("✈  🧳  ✓", 30, Color.WHITE, true);
        h.addView(plane);
        space(h, 8);
        h.addView(text(title, 30, Color.WHITE, true));
        space(h, 6);
        h.addView(text(sub, 17, Color.rgb(219, 242, 238), false));
        body.addView(h);
    }

    private void home(LinearLayout body) {
        hero(body, t("Travel Checklist", "قائمة السفر"),
            t("Pack step by step. Nothing important stays behind.",
              "جهّز حقيبتك خطوة بخطوة، ولا تنسَ شيئًا مهمًا."));
        LinearLayout c = card();
        c.addView(text(t("Your trip", "رحلتك"), 15, MUTED, true));
        c.addView(text(tripName(tripType), 24, INK, true));
        space(c, 8);
        int pct = percent();
        c.addView(text(t("Packed: ", "تم تجهيز: ") + doneCount() + " / " + allItemKeys().size()
            + "  (" + pct + "%)", 18, TEAL, true));
        space(c, 8);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); bar.setProgress(pct);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));
        c.addView(bar);
        body.addView(c);

        Button start = bigButton(t("1  Choose your trip type", "1  اختر نوع الرحلة"), ORANGE, Color.WHITE);
        start.setOnClickListener(v -> show(Screen.TYPE));
        body.addView(start);
        Button open = bigButton(t("2  Open the checklist", "2  افتح القائمة"), TEAL, Color.WHITE);
        open.setOnClickListener(v -> show(Screen.LIST));
        body.addView(open);
        Button ready = bigButton(t("3  Check you are ready", "3  تأكد أنك جاهز"), BLUE, Color.WHITE);
        ready.setOnClickListener(v -> show(Screen.READY));
        body.addView(ready);

        LinearLayout note = card();
        note.addView(text(t("Works without internet. Your list stays on your phone only.",
            "يعمل دون إنترنت، وقائمتك تبقى على هاتفك فقط."), 16, MUTED, false));
        body.addView(note);
    }

    private void type(LinearLayout body) {
        hero(body, t("What kind of trip?", "ما نوع رحلتك؟"),
            t("Pick one. We add the right extra items for you.",
              "اختر واحدًا، ونضيف لك الأغراض المناسبة."));
        String[][] types = {
            {"beach", "🏖", "Beach trip", "رحلة شاطئ", "Swimsuit, towel, sunglasses", "ملابس سباحة ومنشفة ونظارة"},
            {"city", "🏙", "City trip", "رحلة مدينة", "Day bag, umbrella, saved places", "حقيبة نهار ومظلة وأماكن محفوظة"},
            {"family", "👨‍👩‍👧", "Family trip", "رحلة عائلية", "Kids clothes, snacks, wipes", "ملابس الأطفال ووجبات ومناديل"},
            {"work", "💼", "Work trip", "رحلة عمل", "Laptop, papers, formal shirt", "لابتوب وأوراق وقميص رسمي"}};
        for (String[] ty : types) {
            LinearLayout c = card();
            boolean selected = tripType.equals(ty[0]);
            if (selected) c.setBackground(round(Color.rgb(220, 245, 238), 20));
            c.addView(text(ty[1] + "  " + t(ty[2], ty[3]) + (selected ? "  ✓" : ""), 22, INK, true));
            space(c, 4);
            c.addView(text(t(ty[4], ty[5]), 16, MUTED, false));
            c.setOnClickListener(v -> {
                tripType = ty[0]; save();
                Toast.makeText(this, t("Trip type saved", "تم حفظ نوع الرحلة"), Toast.LENGTH_SHORT).show();
                show(Screen.LIST);
            });
            body.addView(c);
        }
    }

    private void itemRow(LinearLayout parent, String category, String en, String display, boolean custom) {
        String key = category + "|" + en;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        CheckBox cb = new CheckBox(this);
        cb.setChecked(checked.contains(key));
        cb.setScaleX(1.25f); cb.setScaleY(1.25f);
        TextView label = text(display, 18, checked.contains(key) ? MUTED : INK, false);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (checked.contains(key)) label.setPaintFlags(label.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        cb.setOnCheckedChangeListener((v, isChecked) -> {
            if (isChecked) checked.add(key); else checked.remove(key);
            save(); show(Screen.LIST);
        });
        label.setOnClickListener(v -> cb.setChecked(!cb.isChecked()));
        row.addView(cb); row.addView(label);
        parent.addView(row);
        if (custom) {
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(dp(44), 0, 0, dp(8));
            Button edit = new Button(this);
            edit.setText(t("Edit", "تعديل")); edit.setAllCaps(false);
            edit.setTextColor(BLUE); edit.setBackground(round(Color.rgb(224, 236, 255), 12));
            edit.setOnClickListener(v -> editItem(en));
            Button del = new Button(this);
            del.setText(t("Delete", "حذف")); del.setAllCaps(false);
            del.setTextColor(Color.rgb(185, 28, 28));
            del.setBackground(round(Color.rgb(254, 226, 226), 12));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.setMargins(dp(10), 0, 0, 0); del.setLayoutParams(dlp);
            del.setOnClickListener(v -> confirmDelete(en));
            actions.addView(edit); actions.addView(del);
            parent.addView(actions);
        }
    }

    private void list(LinearLayout body) {
        hero(body, t("Packing checklist", "قائمة التجهيز"),
            t("Tap an item when it is in your bag. ", "اضغط على الغرض عندما تضعه في الحقيبة. ")
                + doneCount() + " / " + allItemKeys().size() + "  (" + percent() + "%)");
        for (Map.Entry<String, String[][]> e : DATA.entrySet()) {
            LinearLayout c = card();
            c.addView(text(arabic ? CAT_AR.get(e.getKey()) : e.getKey(), 21, TEAL, true));
            space(c, 4);
            String[] en = e.getValue()[0], ar = e.getValue()[1];
            for (int i = 0; i < en.length; i++)
                itemRow(c, e.getKey(), en[i], arabic ? ar[i] : en[i], false);
            body.addView(c);
        }
        String[][] extra = TRIP_EXTRA.get(tripType);
        if (extra != null) {
            LinearLayout c = card();
            c.addView(text(t("For your ", "لرحلتك: ") + tripName(tripType), 21, ORANGE, true));
            space(c, 4);
            for (int i = 0; i < extra[0].length; i++)
                itemRow(c, "Trip", extra[0][i], arabic ? extra[1][i] : extra[0][i], false);
            body.addView(c);
        }
        LinearLayout mine = card();
        mine.addView(text(t("My items", "أغراضي"), 21, BLUE, true));
        space(mine, 4);
        if (customItems.isEmpty())
            mine.addView(text(t("Add anything special below. You can edit or delete it any time.",
                "أضف أي شيء خاص بالأسفل، ويمكنك تعديله أو حذفه في أي وقت."), 16, MUTED, false));
        for (String item : new ArrayList<>(customItems))
            itemRow(mine, "My items", item, item, true);
        space(mine, 10);
        EditText input = new EditText(this);
        input.setHint(t("Write a new item, for example: gifts", "اكتب غرضًا جديدًا، مثال: هدايا"));
        input.setTextSize(17);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setBackground(round(Color.rgb(243, 244, 246), 14));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        mine.addView(input);
        Button add = bigButton(t("Add item", "إضافة غرض"), ORANGE, Color.WHITE);
        add.setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, t("Write the item name first", "اكتب اسم الغرض أولًا"),
                    Toast.LENGTH_SHORT).show();
                return;
            }
            if (!customItems.contains(name)) customItems.add(name);
            save(); show(Screen.LIST);
        });
        mine.addView(add);
        body.addView(mine);
    }

    private void editItem(String old) {
        EditText input = new EditText(this);
        input.setText(old); input.setSelection(old.length());
        input.setPadding(dp(18), dp(14), dp(18), dp(14));
        new AlertDialog.Builder(this)
            .setTitle(t("Edit item", "تعديل الغرض"))
            .setView(input)
            .setPositiveButton(t("Save", "حفظ"), (d, w) -> {
                String name = input.getText().toString().trim();
                if (!name.isEmpty()) {
                    int i = customItems.indexOf(old);
                    if (i >= 0) customItems.set(i, name);
                    if (checked.remove("My items|" + old)) checked.add("My items|" + name);
                    save(); show(Screen.LIST);
                }
            })
            .setNegativeButton(t("Cancel", "إلغاء"), null)
            .show();
    }

    private void confirmDelete(String item) {
        new AlertDialog.Builder(this)
            .setTitle(t("Delete this item?", "حذف هذا الغرض؟"))
            .setMessage(item)
            .setPositiveButton(t("Delete", "حذف"), (d, w) -> {
                customItems.remove(item);
                checked.remove("My items|" + item);
                save(); show(Screen.LIST);
            })
            .setNegativeButton(t("Cancel", "إلغاء"), null)
            .show();
    }

    private void ready(LinearLayout body) {
        int pct = percent();
        hero(body, pct == 100 ? t("You are ready! 🎉", "أنت جاهز! 🎉")
                : t("Almost there", "اقتربت من الجاهزية"),
            t("You packed ", "جهزت ") + doneCount() + " / " + allItemKeys().size()
                + t(" items.", " غرضًا."));
        LinearLayout c = card();
        TextView big = text(pct + "%", 54, TEAL, true);
        big.setGravity(Gravity.CENTER);
        c.addView(big);
        space(c, 8);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); bar.setProgress(pct);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(16)));
        c.addView(bar);
        space(c, 10);
        if (pct == 100) {
            c.addView(text(t("Everything is in your bag. Have a safe trip!",
                "كل شيء في حقيبتك. رحلة سعيدة وآمنة!"), 18, INK, false));
        } else {
            c.addView(text(t("Still to pack:", "ما زال ينقصك:"), 18, INK, true));
            int shown = 0;
            for (String key : allItemKeys()) {
                if (!checked.contains(key) && shown < 8) {
                    String name = key.substring(key.indexOf('|') + 1);
                    c.addView(text("•  " + displayName(key, name), 17, MUTED, false));
                    shown++;
                }
            }
        }
        body.addView(c);
        Button open = bigButton(t("Back to the checklist", "عودة إلى القائمة"), TEAL, Color.WHITE);
        open.setOnClickListener(v -> show(Screen.LIST));
        body.addView(open);
        Button reset = bigButton(t("Start a new trip (clear ticks)", "بدء رحلة جديدة (مسح العلامات)"),
            Color.rgb(254, 226, 226), Color.rgb(185, 28, 28));
        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle(t("Clear all ticks?", "مسح كل العلامات؟"))
            .setMessage(t("Your own items stay. Only the ticks are cleared.",
                "تبقى أغراضك الخاصة، وتُمسح العلامات فقط."))
            .setPositiveButton(t("Clear", "مسح"), (d, w) -> {
                checked.clear(); save(); show(Screen.READY);
            })
            .setNegativeButton(t("Cancel", "إلغاء"), null).show());
        body.addView(reset);
    }

    private String displayName(String key, String en) {
        if (!arabic) return en;
        String cat = key.substring(0, key.indexOf('|'));
        String[][] pair = DATA.get(cat);
        if (pair == null && cat.equals("Trip")) pair = TRIP_EXTRA.get(tripType);
        if (pair != null)
            for (int i = 0; i < pair[0].length; i++)
                if (pair[0][i].equals(en)) return pair[1][i];
        return en;
    }

    private void settings(LinearLayout body) {
        hero(body, t("Settings", "الإعدادات"),
            t("Simple settings. Nothing leaves your phone.",
              "إعدادات بسيطة، ولا شيء يغادر هاتفك."));
        LinearLayout c = card();
        c.addView(text(t("Language", "اللغة"), 21, TEAL, true));
        space(c, 6);
        Button lang = bigButton(arabic ? "Switch to English" : "التبديل إلى العربية", TEAL, Color.WHITE);
        lang.setOnClickListener(v -> { arabic = !arabic; save(); show(Screen.SETTINGS); });
        c.addView(lang);
        body.addView(c);

        LinearLayout about = card();
        about.addView(text(t("About this app", "عن التطبيق"), 21, TEAL, true));
        space(about, 6);
        about.addView(text(t("Travel Checklist helps you pack step by step. "
                + "It works without internet, has no ads and no account, and collects no data. "
                + "Your list is saved only on this phone.",
            "يساعدك تطبيق قائمة السفر على تجهيز حقيبتك خطوة بخطوة. "
                + "يعمل دون إنترنت، بلا إعلانات وبلا حساب، ولا يجمع أي بيانات. "
                + "قائمتك محفوظة على هذا الهاتف فقط."), 16, INK, false));
        space(about, 6);
        about.addView(text("Version 2.0.0", 15, MUTED, false));
        Button privacy = bigButton(t("Privacy policy", "سياسة الخصوصية"), BLUE, Color.WHITE);
        privacy.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW,
            Uri.parse("https://roidnet.com/links/app-privacy.html"))));
        about.addView(privacy);
        Button email = bigButton(t("Email support", "مراسلة الدعم"), ORANGE, Color.WHITE);
        email.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SENDTO,
                Uri.parse("mailto:info@roidnet.com"));
            i.putExtra(Intent.EXTRA_SUBJECT, "Travel Checklist support");
            try { startActivity(i); }
            catch (Exception e) {
                Toast.makeText(this, "info@roidnet.com", Toast.LENGTH_LONG).show();
            }
        });
        about.addView(email);
        body.addView(about);
    }

    @Override public void onBackPressed() {
        if (screen != Screen.HOME) {
            show(Screen.HOME);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackAt < 2000) {
            super.onBackPressed();
        } else {
            lastBackAt = now;
            Toast.makeText(this, "اضغط مرة ثانية للخروج\nPress back again to exit",
                Toast.LENGTH_SHORT).show();
        }
    }
}
