package com.fishbowl.app;

import android.app.LocaleManager;
import android.content.Context;
import android.os.Build;
import android.os.LocaleList;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pocketfin is in English. When English is the phone's first language, the app's language list is
 * narrowed to English, so that its web view does not offer Jellyfin a later language instead:
 * Jellyfin has no English (India), for example, and would answer in the next one on the list.
 * A phone whose first language is not English is left alone.
 */
final class AppLanguage {

    private AppLanguage() {}

    /** The app's languages for these phone languages, or null to follow the phone. */
    static List<String> english(List<String> phone) {
        if (phone.isEmpty() || !isEnglish(phone.get(0))) return null;
        List<String> list = new ArrayList<>();
        for (String tag : phone) {
            if (isEnglish(tag)) list.add(tag);
        }
        if (!list.contains("en-US")) list.add("en-US");
        return list;
    }

    private static boolean isEnglish(String tag) {
        return "en".equals(Locale.forLanguageTag(tag).getLanguage());
    }

    static void apply(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return; // no per-app languages before
        try {
            LocaleManager manager = context.getSystemService(LocaleManager.class);
            LocaleList phone = manager.getSystemLocales();
            List<String> tags = new ArrayList<>();
            for (int i = 0; i < phone.size(); i++) tags.add(phone.get(i).toLanguageTag());
            List<String> wanted = english(tags);
            LocaleList locales = wanted == null ? LocaleList.getEmptyLocaleList()
                    : LocaleList.forLanguageTags(String.join(",", wanted));
            if (!locales.equals(manager.getApplicationLocales())) manager.setApplicationLocales(locales);
        } catch (RuntimeException e) {
            Log.w("AppLanguage", "Could not set the app's language: " + e.getMessage());
        }
    }
}
