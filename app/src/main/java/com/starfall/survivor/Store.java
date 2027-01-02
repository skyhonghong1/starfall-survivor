package com.starfall.survivor;

import android.content.Context;
import android.content.SharedPreferences;

import com.starfall.survivor.core.App;

import java.util.HashMap;
import java.util.Map;

/** 只保存设置与最佳记录。 */
final class Store {
    private final SharedPreferences settings, record;

    Store(Context context) {
        settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
        record = context.getSharedPreferences("record", Context.MODE_PRIVATE);
    }

    void load(App app) {
        app.settings.load(read(settings));
        app.record.load(read(record));
    }

    void saveIfDirty(App app) {
        if (app.settingsDirty) {
            write(settings, app.settings.save());
            app.settingsDirty = false;
        }
        if (app.recordDirty) {
            write(record, app.record.save());
            app.recordDirty = false;
        }
    }

    private static Map<String, String> read(SharedPreferences prefs) {
        Map<String, String> out = new HashMap<>();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) out.put(e.getKey(), String.valueOf(e.getValue()));
        return out;
    }

    private static void write(SharedPreferences prefs, Map<String, String> values) {
        SharedPreferences.Editor editor = prefs.edit();
        for (Map.Entry<String, String> e : values.entrySet()) editor.putString(e.getKey(), e.getValue());
        editor.apply();
    }
}
