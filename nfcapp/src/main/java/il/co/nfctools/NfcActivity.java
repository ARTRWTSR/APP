package il.co.nfctools;

import android.app.Activity;
import android.os.Bundle;
import android.nfc.NfcAdapter;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.graphics.Typeface;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Button;

public class NfcActivity extends Activity {
    private TextView status;
    private TextView detail;

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView makeText(String value, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(Color.rgb(35, 45, 60));
        view.setGravity(Gravity.CENTER);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setPadding(dp(8), dp(8), dp(8), dp(8));
        return view;
    }

    private Button makeButton(String label, final String action) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(16);
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                openSettings(action);
            }
        });
        return button;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(20));
        root.setBackgroundColor(Color.rgb(244, 247, 251));

        TextView title = makeText("כלי NFC", 26, true);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        status = makeText("בודק את רכיב ה-NFC…", 21, true);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(18);
        root.addView(status, statusParams);

        detail = makeText("", 16, false);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(8);
        root.addView(detail, detailParams);

        Button settings = makeButton("פתיחת הגדרות NFC", "android.settings.NFC_SETTINGS");
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1, -2);
        buttonParams.topMargin = dp(22);
        root.addView(settings, buttonParams);

        Button sharing = makeButton("הגדרות שיתוף NFC", "android.settings.NFCSHARING_SETTINGS");
        LinearLayout.LayoutParams sharingParams = new LinearLayout.LayoutParams(-1, -2);
        sharingParams.topMargin = dp(10);
        root.addView(sharing, sharingParams);

        Button refresh = new Button(this);
        refresh.setText("בדיקה מחדש");
        refresh.setTextSize(16);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                refreshStatus();
            }
        });
        LinearLayout.LayoutParams refreshParams = new LinearLayout.LayoutParams(-1, -2);
        refreshParams.topMargin = dp(10);
        root.addView(refresh, refreshParams);

        TextView note = makeText(
            "האפליקציה בודקת את רכיב ה-NFC ומפנה להגדרות המערכת. היא אינה יכולה להפעיל NFC בכוח. אם אין במכשיר רכיב NFC, אפליקציה לא תוכל להוסיף אותו.",
            14, false
        );
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(22);
        root.addView(note, noteParams);

        scroll.addView(root);
        setContentView(scroll);
        refreshStatus();
    }

    private void openSettings(String action) {
        try {
            Intent intent = new Intent(action);
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
                return;
            }
        } catch (Exception ignored) {
            // Try the general wireless settings screen below.
        }

        try {
            Intent fallback = new Intent(Settings.ACTION_WIRELESS_SETTINGS);
            startActivity(fallback);
        } catch (Exception e) {
            if (status != null) status.setText("לא ניתן לפתוח את ההגדרות");
            if (detail != null) detail.setText("פתח ידנית: הגדרות המכשיר > חיבורים / רשתות אלחוטיות.");
        }
    }

    private void refreshStatus() {
        if (status == null || detail == null) return;

        try {
            boolean hasFeature = getPackageManager().hasSystemFeature(PackageManager.FEATURE_NFC);
            if (!hasFeature) {
                status.setText("לא זוהה רכיב NFC");
                detail.setText("המערכת אינה מדווחת על חומרת NFC במכשיר.");
                return;
            }

            NfcAdapter adapter = NfcAdapter.getDefaultAdapter(this);
            if (adapter == null) {
                status.setText("רכיב NFC אינו זמין");
                detail.setText("המכשיר מדווח על NFC, אך מערכת ההפעלה לא החזירה מתאם NFC.");
                return;
            }

            if (adapter.isEnabled()) {
                status.setText("NFC קיים ופועל");
                detail.setText("רכיב ה-NFC זוהה והוא מופעל במכשיר.");
            } else {
                status.setText("NFC קיים אך כבוי");
                detail.setText("פתח את הגדרות NFC והפעל את הרכיב.");
            }
        } catch (SecurityException e) {
            status.setText("חסרה הרשאת NFC");
            detail.setText("התקן את הגרסה המעודכנת של האפליקציה. היא כוללת את הרשאת NFC הנדרשת.");
        } catch (RuntimeException e) {
            status.setText("בדיקת NFC נכשלה");
            detail.setText("לא ניתן לקרוא את מצב ה-NFC במערכת הזו. אפשר לנסות לפתוח את הגדרות המערכת.");
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStatus();
    }
}
