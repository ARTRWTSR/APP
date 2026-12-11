package il.co.callrecorder;

import android.app.Service;
import android.content.Intent;
import android.media.MediaRecorder;
import android.os.Environment;
import android.os.IBinder;
import android.content.pm.PackageManager;
import android.provider.ContactsContract;
import android.database.Cursor;
import android.net.Uri;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class RecordingService extends Service {
    public static final String ACTION_START = "il.co.callrecorder.START";
    public static final String ACTION_STOP = "il.co.callrecorder.STOP";
    private MediaRecorder recorder;
    private File currentFile;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopRecording();
            stopSelf();
            return START_NOT_STICKY;
        }
        startRecording();
        return START_NOT_STICKY;
    }

    private void startRecording() {
        if (recorder != null) return;

        if (checkCallingOrSelfPermission("android.permission.CAPTURE_AUDIO_OUTPUT") != PackageManager.PERMISSION_GRANTED) {
            status("אין הרשאת מערכת להקלטת קול השיחה. יש להתקין כאפליקציית מערכת במחיצת /system/app במכשיר עם Root.");
            stopSelf();
            return;
        }
        if (checkCallingOrSelfPermission("android.permission.RECORD_AUDIO") != PackageManager.PERMISSION_GRANTED) {
            status("חסרה הרשאת הקלטת שמע.");
            stopSelf();
            return;
        }
        if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
            status("אין כרטיס אחסון זמין לשמירת ההקלטה.");
            stopSelf();
            return;
        }

        MediaRecorder r = new MediaRecorder();
        try {
            String rawNumber = getSharedPreferences("call_recorder", MODE_PRIVATE).getString("last_number", "");
            String contact = contactName(rawNumber);
            File base = new File(Environment.getExternalStorageDirectory(), "CallRecordings");
            File folder = new File(base, safeName(contact));
            if (!folder.exists() && !folder.mkdirs()) throw new Exception("לא ניתן ליצור תיקיית הקלטות");
            String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
            currentFile = new File(folder, stamp + ".3gp");

            // VOICE_CALL records the phone-call uplink and downlink; there is intentionally no microphone fallback.
            r.setAudioSource(MediaRecorder.AudioSource.VOICE_CALL);
            r.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            r.setOutputFile(currentFile.getAbsolutePath());
            r.prepare();
            r.start();
            recorder = r;
            status("מקליט שיחה: " + contact + "\n" + currentFile.getAbsolutePath());
        } catch (Exception e) {
            try { r.reset(); } catch (Exception ignored) { }
            try { r.release(); } catch (Exception ignored) { }
            recorder = null;
            if (currentFile != null && currentFile.exists() && currentFile.length() == 0) currentFile.delete();
            status("ההקלטה לא התחילה: " + e.getClass().getSimpleName() + " — " + String.valueOf(e.getMessage()));
            currentFile = null;
        }
    }

    private String contactName(String number) {
        if (number == null || number.length() == 0) return "מספר לא מזוהה";
        if (checkCallingOrSelfPermission("android.permission.READ_CONTACTS") == PackageManager.PERMISSION_GRANTED) {
            Cursor cursor = null;
            try {
                Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
                cursor = getContentResolver().query(uri, new String[] { ContactsContract.PhoneLookup.DISPLAY_NAME }, null, null, null);
                if (cursor != null && cursor.moveToFirst()) {
                    String name = cursor.getString(0);
                    if (name != null && name.length() > 0) return name;
                }
            } catch (Exception ignored) {
            } finally {
                if (cursor != null) cursor.close();
            }
        }
        return number;
    }

    private String safeName(String input) {
        String s = input == null ? "מספר לא מזוהה" : input.trim();
        s = s.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (s.length() == 0) s = "מספר לא מזוהה";
        return s;
    }

    private void stopRecording() {
        if (recorder == null) {
            statusIfNoRecording();
            return;
        }
        try {
            recorder.stop();
            status("ההקלטה נשמרה:\n" + (currentFile == null ? "" : currentFile.getAbsolutePath()));
        } catch (Exception e) {
            status("השיחה הסתיימה, אך קובץ ההקלטה לא נסגר כראוי.");
            if (currentFile != null && currentFile.exists() && currentFile.length() == 0) currentFile.delete();
        } finally {
            try { recorder.reset(); } catch (Exception ignored) { }
            try { recorder.release(); } catch (Exception ignored) { }
            recorder = null;
            currentFile = null;
        }
    }

    private void statusIfNoRecording() {
        String old = getSharedPreferences("call_recorder", MODE_PRIVATE).getString("last_status", "");
        if (old.length() == 0 || old.startsWith("מקליט")) status("אין שיחה פעילה להקלטה.");
    }

    private void status(String value) {
        getSharedPreferences("call_recorder", MODE_PRIVATE).edit()
            .putString("last_status", value).putLong("status_time", System.currentTimeMillis()).commit();
    }

    @Override public void onDestroy() {
        if (recorder != null) stopRecording();
        super.onDestroy();
    }
}