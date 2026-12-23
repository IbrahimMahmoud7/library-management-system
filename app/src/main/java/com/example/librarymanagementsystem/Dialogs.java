package com.example.librarymanagementsystem;

import android.app.Activity;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

/** رسايل مشتركة بين الشاشات. */
public class Dialogs {

    /** بعد الإرجاع: لو في غرامة بنظهرها في رسالة، وإلا Toast بسيط. */
    public static void returnResult(Activity a, double fine) {
        if (fine > 0) {
            new MaterialAlertDialogBuilder(a)
                    .setTitle(R.string.return_done)
                    .setMessage(a.getString(R.string.return_fine_msg,
                            String.format(Locale.US, "%.2f", fine)))
                    .setPositiveButton(R.string.ok, null)
                    .show();
        } else {
            Toast.makeText(a, R.string.return_done, Toast.LENGTH_SHORT).show();
        }
    }
}
