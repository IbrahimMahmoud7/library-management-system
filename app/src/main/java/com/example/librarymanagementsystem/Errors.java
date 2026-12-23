package com.example.librarymanagementsystem;

import android.content.Context;

/** بيحوّل مفتاح الخطأ اللي بترجّعه قاعدة البيانات (زي err_no_copies) لرسالة بلغة المستخدم. */
public class Errors {
    public static String localize(Context context, String key) {
        int id = context.getResources().getIdentifier(key, "string", context.getPackageName());
        return id != 0 ? context.getString(id) : key;
    }
}
