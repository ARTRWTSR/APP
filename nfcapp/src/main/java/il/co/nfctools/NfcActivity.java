package il.co.nfctools;

import android.app.Activity;
import android.os.Bundle;
import android.nfc.NfcAdapter;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;

public class NfcActivity extends Activity {
    private TextView status;
    private TextView detail;
    private NfcAdapter adapter;

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView text(String value, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(Color.rgb(35, 45, 60));
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        return t;
    }

    private Button button(String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(16);
        b.setOnClickListener(listener);
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(18), dp(24), dp(18), dp(18));
        root.setBackgroundColor(Color.rgb(244, 247, 251));

        TextView title = text("כלי NFC", 26, true);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        status = text("", 21, true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(22);
        root.addView(status, sp);

        detail = text("", 16, false);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
        dp.topMargin = dp(8);
        root.addView(detail, dp);

        Button settings = button("פתיחת הגדרות NFC", new View.OnClickListener() {
            @Override public void onClick(View v) { openSettings("android.settings.NFC_SETTINGS"); }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(24);
        root.addView(settings, bp);

        Button beam = button("הגדרות שיתוף NFC", new View.OnClickListener() {
            @Override public void onClick(View v) { openSettings("android.settings.NFCSHARING_SETTINGS"); }
        });
        LinearLayout.LayoutParams bp2 = new LinearLayout.LayoutParams(-1, -2);
        bp2.topMargin = dp(10);
        root.addView(beam, bp2);

        Button refresh = button("בדיקה מחדש", new View.OnClickListener() {
            @Override public void onClick(View v) { refreshStatus(); }
        });
        LinearLayout.LayoutParams bp3 = new LinearLayout.LayoutParams(-1, -2);
        bp3.topMargin = dp(10);
        root.addView(refresh, bp3);

        TextView note = text("האפליקציה אינה משנה הגדרות מערכת ללא הרשאה. אם המכשיר אינו כולל שבב NFC, התקנת אפליקציה לא תוסיף לו את החומרה.", 14, false);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(26);
        root.addView(note, np);

        setContentView(root);
        refreshStatus();
    }

    private void openSettings(String action) {
        try {
            Intent i = new Intent(action);
            if (i.resolveActivity(getPackageManager()) != null) startActivity(i);
            else {
                status.setText("מסך ההגדרות אינו זמין");
                detail.setText("בגרסת התוכנה המותקנת אין מסך הגדרות NFC נגיש.");
            }
        } catch (Exception e) {
            status.setText("לא ניתן לפתוח את ההגדרות");
            detail.setText("אפשר לבדוק את אפשרויות החיבור דרך הגדרות המכשיר.");
        }
    }

    private void refreshStatus() {
        boolean feature = getPackageManager().hasSystemFeature(PackageManager.FEATURE_NFC);
        adapter = NfcAdapter.getDefaultAdapter(this);
        if (!feature || adapter == null) {
            status.setText("לא זוהה רכיב NFC");
            detail.setText("בדגם GT-S6310 הרגיל לא קיים NFC לפי מפרטי הדגם. בדוק אם מספר הדגם שלך מסתיים באות N: GT-S6310N.");
            return;
        }
        if (adapter.isEnabled()) {
            status.setText("NFC קיים ופועל");
            detail.setText("רכיב ה-NFC זוהה והוא מופעל במכשיר.");
        } else {
            status.setText("NFC קיים אך כבוי");
            detail.setText("לחץ על פתיחת הגדרות NFC והפעל אותו במסך המערכת.");
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (status != null) refreshStatus();
    }
}
