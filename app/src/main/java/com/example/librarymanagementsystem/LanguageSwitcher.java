package com.example.librarymanagementsystem;

import android.app.Activity;
import android.widget.Button;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/** زر تبديل اللغة بين العربية والإنجليزية (بيعيد فتح الشاشة باللغة الجديدة). */
public class LanguageSwitcher {

    public static void bind(Activity activity, int buttonId) {
        Button b = activity.findViewById(buttonId);
        if (b == null) return;
        boolean arabic = "ar".equals(
                activity.getResources().getConfiguration().getLocales().get(0).getLanguage());
        // الزر بيعرض اللغة اللي هنبدّل ليها
        b.setText(arabic ? "English" : "العربية");
        b.setOnClickListener(v -> AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(arabic ? "en" : "ar")));
    }
}
