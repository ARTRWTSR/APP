package il.co.callrecorder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;

public class CallStateReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) return;
        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        String number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
        if (number != null && number.length() > 0) {
            context.getSharedPreferences("call_recorder", Context.MODE_PRIVATE)
                .edit().putString("last_number", number).commit();
        }
        Intent service = new Intent(context, RecordingService.class);
        if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
            service.setAction(RecordingService.ACTION_START);
            context.startService(service);
        } else if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)) {
            service.setAction(RecordingService.ACTION_STOP);
            context.startService(service);
        }
    }
}