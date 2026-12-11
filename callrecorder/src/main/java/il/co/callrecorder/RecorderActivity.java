package il.co.callrecorder;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

public class RecorderActivity extends Activity {
    private LinearLayout list;
    private TextView status;
    private TextView permission;

    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(5), dp(8), dp(5));
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private GradientDrawable back(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(9));
        return d;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(10), dp(10), dp(10), dp(8));
        root.setBackgroundColor(Color.rgb(237, 242, 239));

        TextView title = text("מקליט שיחות פנימי", 20, Color.rgb(24, 58, 47), true);
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(42)));

        permission = text("", 13, Color.rgb(140, 55, 45), true);
        permission.setBackgroundDrawable(back(Color.rgb(255, 235, 230)));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(4);
        root.addView(permission, pp);

        status = text("", 12, Color.rgb(44, 68, 58), false);
        status.setBackgroundDrawable(back(Color.rgb(255, 255, 255)));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(5);
        root.addView(status, sp);

        LinearLayout actions = new LinearLayout(this);
        Button refresh = new Button(this);
        refresh.setText("רענון רשימה");
        Button help = new Button(this);
        help.setText("הוראות התקנה");
        actions.addView(refresh, new LinearLayout.LayoutParams(0, dp(42), 1));
        actions.addView(help, new LinearLayout.LayoutParams(0, dp(42), 1));
        root.addView(actions);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { refreshList(); }
        });
        help.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showInstallHelp(); }
        });

        TextView heading = text("הקלטות לפי איש קשר ותאריך", 15, Color.rgb(30, 62, 50), true);
        root.addView(heading, new LinearLayout.LayoutParams(-1, dp(32)));

        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        refreshList();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshList();
    }

    private void refreshList() {
        boolean granted = checkCallingOrSelfPermission("android.permission.CAPTURE_AUDIO_OUTPUT") == PackageManager.PERMISSION_GRANTED;
        if (granted) {
            permission.setText("הרשאת הקלטת שיחה פנימית: ניתנה");
            permission.setTextColor(Color.rgb(20, 115, 69));
            permission.setBackgroundDrawable(back(Color.rgb(224, 246, 232)));
        } else {
            permission.setText("לא ניתנה הרשאת מערכת. בהתקנה רגילה לא ניתן להקליט את שני צדדי השיחה.");
            permission.setTextColor(Color.rgb(140, 55, 45));
            permission.setBackgroundDrawable(back(Color.rgb(255, 235, 230)));
        }
        String saved = getSharedPreferences("call_recorder", MODE_PRIVATE).getString("last_status", "ממתין לשיחה.");
        status.setText(saved);

        list.removeAllViews();
        File base = new File(Environment.getExternalStorageDirectory(), "CallRecordings");
        if (!base.exists() || !base.isDirectory()) {
            list.addView(text("עדיין אין הקלטות. הקבצים יופיעו כאן אחרי שיחה מוקלטת.", 13, Color.GRAY, false));
            return;
        }
        File[] folders = base.listFiles();
        if (folders == null || folders.length == 0) {
            list.addView(text("עדיין אין הקלטות.", 13, Color.GRAY, false));
            return;
        }
        Arrays.sort(folders, new Comparator<File>() {
            @Override public int compare(File a, File b) { return a.getName().compareToIgnoreCase(b.getName()); }
        });
        int count = 0;
        for (File folder : folders) {
            if (!folder.isDirectory()) continue;
            TextView contact = text(folder.getName(), 14, Color.rgb(27, 86, 63), true);
            contact.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            list.addView(contact);
            File[] files = folder.listFiles();
            if (files == null) continue;
            Arrays.sort(files, new Comparator<File>() {
                @Override public int compare(File a, File b) { return b.getName().compareTo(a.getName()); }
            });
            for (final File file : files) {
                if (!file.isFile() || !file.getName().toLowerCase().endsWith(".3gp")) continue;
                count++;
                Button item = new Button(this);
                item.setAllCaps(false);
                item.setText(file.getName().replace(".3gp", "") + "  ·  " + readableSize(file.length()));
                item.setTextSize(11);
                item.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { play(file); }
                });
                list.addView(item, new LinearLayout.LayoutParams(-1, dp(42)));
            }
        }
        if (count == 0) list.addView(text("לא נמצאו קובצי הקלטה.", 13, Color.GRAY, false));
    }

    private String readableSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        return (bytes / 1024) + " KB";
    }

    private void play(File file) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.fromFile(file), "audio/3gpp");
            startActivity(intent);
        } catch (Exception e) {
            new AlertDialog.Builder(this).setMessage("לא נמצא נגן מתאים לקובץ. הקובץ נשמר ב:\n" + file.getAbsolutePath())
                .setPositiveButton("סגור", null).show();
        }
    }

    private void showInstallHelp() {
        new AlertDialog.Builder(this)
            .setTitle("התקנה כאפליקציית מערכת")
            .setMessage("כדי לגשת לקול הפנימי של השיחה, Android 4.1.2 דורש CAPTURE_AUDIO_OUTPUT. הרשאה זו אינה ניתנת בהתקנה רגילה. יש להתקין את קובץ ה-APK במחיצת /system/app במכשיר עם Root, להגדיר הרשאות קובץ 0644 ולהפעיל מחדש. בלי הרשאת המערכת האפליקציה לא תקליט את השיחה. אין כאן הקלטת מיקרופון חלופית.")
            .setPositiveButton("הבנתי", null).show();
    }
}