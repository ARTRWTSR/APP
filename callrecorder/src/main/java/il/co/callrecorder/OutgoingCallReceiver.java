package il.co.callrecorder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class OutgoingCallReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String number = getResultData();
        if (number == null || number.length() == 0) {
            number = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER);
        }
        if (number != null && number.length() > 0) {
            context.getSharedPreferences("call_recorder", Context.MODE_PRIVATE)
                .edit().putString("last_number", number).commit();
        }
    }
}