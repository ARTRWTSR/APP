package il.co.offlinechat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatActivity extends Activity {
    private static final String PREFS = "offline_ai_chat";
    private static final String HISTORY = "history";
    private static final int MAX_MESSAGES = 100;

    private final ArrayList<ChatMessage> messages = new ArrayList<ChatMessage>();
    private LinearLayout root;
    private LinearLayout messageList;
    private ScrollView scroll;
    private EditText input;
    private Button detailButton;
    private boolean detailed = true;
    private String lastTopic = "";
    private String savedName = "";
    private String rememberedNote = "";

    private final int canvas = Color.rgb(239, 243, 248);
    private final int navy = Color.rgb(28, 41, 61);
    private final int blue = Color.rgb(54, 105, 176);
    private final int userBubble = Color.rgb(222, 235, 252);
    private final int botBubble = Color.WHITE;
    private final int ink = Color.rgb(36, 48, 65);
    private final int muted = Color.rgb(113, 127, 146);
    private final DecimalFormat number = new DecimalFormat("#,##0.####");

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        savedName = getSharedPreferences(PREFS, MODE_PRIVATE).getString("name", "");
        rememberedNote = getSharedPreferences(PREFS, MODE_PRIVATE).getString("note", "");
        buildUi();
        loadHistory();
        if (messages.size() == 0) {
            String hello = "שלום" + (savedName.length() > 0 ? " " + savedName : "") +
                    "! אני הצ׳אט המקומי שלך.\n\nאני עובד ישירות בטלפון, בלי אינטרנט ובלי חשבון. אפשר לשאול, לחשב, לבקש ניסוח, הסבר, רעיונות או תכנון.\n\nכדאי לדעת: זה מנוע מקומי קל, לא מודל ענק כמו ChatGPT, ולכן בידע פתוח ומעודכן יש לו מגבלות. מצב ״מפורט״ נותן תשובות ארוכות יותר.";
            addMessage(false, hello, true);
        } else {
            for (ChatMessage m : messages) addBubble(m, false);
        }
        scrollToBottom();
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private Button actionButton(String value, int bg, int fg) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextSize(10);
        b.setTextColor(fg);
        b.setAllCaps(false);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setBackgroundDrawable(shape(bg, 9, 0));
        return b;
    }

    private void buildUi() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(7), dp(5), dp(7), dp(5));
        root.setBackgroundColor(canvas);
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8), dp(3), dp(6), dp(3));
        header.setBackgroundDrawable(shape(navy, 12, 0));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = label("צ׳אט חכם", 15, Color.WHITE, true);
        TextView subtitle = label("מנוע מקומי · ללא אינטרנט", 9, Color.rgb(191, 207, 226), false);
        titleBox.addView(title);
        LinearLayout.LayoutParams subP = new LinearLayout.LayoutParams(-2, -2);
        subP.topMargin = dp(2);
        titleBox.addView(subtitle, subP);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));

        detailButton = actionButton("מפורט ✓", Color.rgb(57, 78, 105), Color.WHITE);
        header.addView(detailButton, new LinearLayout.LayoutParams(dp(61), dp(28)));
        detailButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                detailed = !detailed;
                detailButton.setText(detailed ? "מפורט ✓" : "קצר");
                Toast.makeText(ChatActivity.this, detailed ? "תשובות מפורטות" : "תשובות קצרות", Toast.LENGTH_SHORT).show();
            }
        });

        Button menu = actionButton("⋮", Color.rgb(57, 78, 105), Color.WHITE);
        LinearLayout.LayoutParams menuP = new LinearLayout.LayoutParams(dp(30), dp(28));
        menuP.leftMargin = dp(4);
        header.addView(menu, menuP);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMenu(); }
        });
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(43)));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(true);
        messageList = new LinearLayout(this);
        messageList.setOrientation(LinearLayout.VERTICAL);
        messageList.setPadding(dp(2), dp(7), dp(2), dp(7));
        scroll.addView(messageList, new ScrollView.LayoutParams(-1, -2));
        LinearLayout.LayoutParams scrollP = new LinearLayout.LayoutParams(-1, 0, 1);
        scrollP.topMargin = dp(4);
        scrollP.bottomMargin = dp(4);
        root.addView(scroll, scrollP);

        LinearLayout composer = new LinearLayout(this);
        composer.setOrientation(LinearLayout.HORIZONTAL);
        composer.setGravity(Gravity.BOTTOM);
        composer.setPadding(dp(4), dp(4), dp(4), dp(4));
        composer.setBackgroundDrawable(shape(Color.WHITE, 12, Color.rgb(220, 228, 237)));

        input = new EditText(this);
        input.setTextSize(13);
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setHint("כתוב הודעה...");
        input.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        input.setSingleLine(false);
        input.setMaxLines(3);
        input.setMinLines(1);
        input.setPadding(dp(8), dp(6), dp(8), dp(6));
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE |
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setBackgroundDrawable(shape(canvas, 9, 0));
        composer.addView(input, new LinearLayout.LayoutParams(0, dp(42), 1));

        Button send = actionButton("שלח", blue, Color.WHITE);
        LinearLayout.LayoutParams sendP = new LinearLayout.LayoutParams(dp(51), dp(42));
        sendP.leftMargin = dp(4);
        composer.addView(send, sendP);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendCurrent(); }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND ||
                        (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER &&
                         event.getAction() == android.view.KeyEvent.ACTION_UP)) {
                    sendCurrent();
                    return true;
                }
                return false;
            }
        });
        root.addView(composer, new LinearLayout.LayoutParams(-1, dp(51)));
    }

    private void sendCurrent() {
        String value = input.getText().toString().trim();
        if (value.length() == 0) return;
        input.setText("");
        hideKeyboard();
        addMessage(true, value, true);
        String reply = generateReply(value);
        addMessage(false, reply, true);
        scrollToBottom();
    }

    private void hideKeyboard() {
        try {
            InputMethodManager manager = (InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);
            manager.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Exception ignored) { }
    }

    private void addMessage(boolean user, String value, boolean persist) {
        ChatMessage m = new ChatMessage();
        m.user = user;
        m.text = value;
        m.time = System.currentTimeMillis();
        messages.add(m);
        if (messages.size() > MAX_MESSAGES) messages.remove(0);
        addBubble(m, true);
        if (persist) saveHistory();
    }

    private void addBubble(final ChatMessage message, boolean animate) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(message.user ? Gravity.RIGHT : Gravity.LEFT);

        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(9), dp(7), dp(9), dp(7));
        bubble.setBackgroundDrawable(shape(message.user ? userBubble : botBubble, 12,
                message.user ? Color.rgb(205, 222, 246) : Color.rgb(226, 232, 239)));

        TextView who = label(message.user ? "אתה" : "העוזר המקומי", 8,
                message.user ? blue : muted, true);
        who.setGravity(message.user ? Gravity.RIGHT : Gravity.LEFT);
        bubble.addView(who);

        TextView body = label(message.text, 12, ink, false);
        body.setGravity(message.user ? Gravity.RIGHT : Gravity.LEFT);
        body.setLineSpacing(dp(2), 1.0f);
        body.setTextIsSelectable(true);
        body.setText(message.text);
        LinearLayout.LayoutParams bodyP = new LinearLayout.LayoutParams(-1, -2);
        bodyP.topMargin = dp(4);
        bubble.addView(body, bodyP);
        bubble.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                copyText(message.text);
                return true;
            }
        });
        body.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                copyText(message.text);
                return true;
            }
        });

        if (message.user) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
            row.addView(bubble, new LinearLayout.LayoutParams(0, -2, 5));
        } else {
            row.addView(bubble, new LinearLayout.LayoutParams(0, -2, 5));
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        }

        LinearLayout.LayoutParams rowP = new LinearLayout.LayoutParams(-1, -2);
        rowP.bottomMargin = dp(5);
        messageList.addView(row, rowP);
        if (animate) scrollToBottom();
    }

    private void copyText(String value) {
        try {
            ClipboardManager clipboard = (ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("טקסט", value));
            Toast.makeText(this, "הטקסט הועתק", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "לא ניתן להעתיק במכשיר זה", Toast.LENGTH_SHORT).show();
        }
    }

    private void scrollToBottom() {
        if (scroll == null) return;
        scroll.post(new Runnable() {
            @Override public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
        });
    }

    private void showMenu() {
        final String[] actions = {"שיחה חדשה", "מה אפשר לשאול?", "איך הצ׳אט עובד?", "נקה את כל ההיסטוריה"};
        new AlertDialog.Builder(this).setTitle("אפשרויות").setItems(actions, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface dialog, int which) {
                if (which == 0) confirmNewChat();
                else if (which == 1) addMessage(false,
                        "אפשר לנסות אותי בחישובים, הסברים, ניסוח הודעות ומכתבים, רעיונות, תכנון משימות, סיכום טקסט שתשלח, טיפים לשימוש בטלפון וזכירת פרט שתבקש ממני לשמור.", true);
                else if (which == 2) addMessage(false,
                        "אני פועל כולו על המכשיר. אין שליחת הודעות לשרת ואין צורך בחיבור לרשת. מנוע השיחה מזהה נושאים וכוונות, משתמש בכללי שפה ובמאגר ידע קטן, ומסתייע בהקשר של ההודעות האחרונות. לכן הוא מהיר וקל, אך אינו יודע לענות על כל שאלה כמו מודל שפה גדול.", true);
                else confirmClearHistory();
            }
        }).show();
    }

    private void confirmNewChat() {
        new AlertDialog.Builder(this).setTitle("שיחה חדשה")
                .setMessage("לפתוח שיחה חדשה? ההיסטוריה הנוכחית תימחק מהמכשיר.")
                .setPositiveButton("שיחה חדשה", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        messages.clear();
                        messageList.removeAllViews();
                        lastTopic = "";
                        saveHistory();
                        addMessage(false, "פתחנו שיחה חדשה. במה אוכל לעזור?", true);
                    }
                }).setNegativeButton("ביטול", null).show();
    }

    private void confirmClearHistory() {
        new AlertDialog.Builder(this).setTitle("מחיקת היסטוריה")
                .setMessage("למחוק את כל ההודעות השמורות?")
                .setPositiveButton("מחיקה", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        messages.clear();
                        messageList.removeAllViews();
                        saveHistory();
                        addMessage(false, "ההיסטוריה נמחקה. אפשר להתחיל מחדש.", true);
                    }
                }).setNegativeButton("ביטול", null).show();
    }

    private void loadHistory() {
        try {
            String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(HISTORY, "");
            if (raw.length() == 0) return;
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                ChatMessage m = new ChatMessage();
                m.user = o.optBoolean("user", false);
                m.text = o.optString("text", "");
                m.time = o.optLong("time", 0);
                messages.add(m);
            }
        } catch (Exception ignored) {
            messages.clear();
        }
    }

    private void saveHistory() {
        try {
            JSONArray array = new JSONArray();
            int start = Math.max(0, messages.size() - MAX_MESSAGES);
            for (int i = start; i < messages.size(); i++) {
                ChatMessage m = messages.get(i);
                JSONObject o = new JSONObject();
                o.put("user", m.user);
                o.put("text", m.text);
                o.put("time", m.time);
                array.put(o);
            }
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(HISTORY, array.toString()).commit();
        } catch (Exception ignored) { }
    }

    private static class ChatMessage {
        boolean user;
        String text;
        long time;
    }

    private String generateReply(String raw) {
        String n = normalize(raw);
        if (n.length() == 0) return "כתוב לי במה תרצה שאעזור.";

        if (containsAny(n, "קוראים לי ", "שמי ")) {
            String candidate = raw.trim();
            int p = candidate.indexOf("קוראים לי ");
            if (p >= 0) candidate = candidate.substring(p + "קוראים לי ".length()).trim();
            else {
                p = candidate.indexOf("שמי ");
                if (p >= 0) candidate = candidate.substring(p + "שמי ".length()).trim();
            }
            candidate = candidate.replaceAll("[.!?،,].*$", "").trim();
            if (candidate.length() > 0 && candidate.length() < 35) {
                savedName = candidate;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("name", savedName).commit();
                return "נעים להכיר, " + savedName + "! אשמור את השם הזה במכשיר כדי שאוכל לפנות אליך כך בשיחות הבאות.";
            }
        }

        if (containsAny(n, "תזכור ש", "זכור לי ש", "תשמור ש")) {
            int p = raw.indexOf("ש");
            String note = p >= 0 && p + 1 < raw.length() ? raw.substring(p + 1).trim() : raw.trim();
            if (note.length() > 0) {
                rememberedNote = note;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("note", rememberedNote).commit();
                return "שמרתי בזיכרון המקומי: " + rememberedNote + "\n\nהמידע נשמר בטלפון בלבד.";
            }
        }
        if (containsAny(n, "מה אתה זוכר", "מה שמרת", "מה ביקשתי שתזכור")) {
            return rememberedNote.length() == 0 ? "עדיין לא ביקשת ממני לשמור פרט מסוים." : "הפרט ששמרתי: " + rememberedNote;
        }
        if (containsAny(n, "שכח את מה ששמרת", "מחק את הזיכרון", "תשכח מהזיכרון")) {
            rememberedNote = "";
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().remove("note").commit();
            return "מחקתי את הפרט ששמרתי בזיכרון המקומי.";
        }

        String math = calculate(raw, n);
        if (math != null) return math;

        if (containsAny(n, "מה השעה", "מה התאריך", "איזה יום היום", "מה היום")) {
            SimpleDateFormat date = new SimpleDateFormat("EEEE, d/M/yyyy  HH:mm", new Locale("he", "IL"));
            return "התאריך והשעה במכשיר כרגע:\n" + date.format(new Date()) +
                    "\n\nאני משתמש בשעון המקומי של הטלפון, בלי להתחבר לרשת.";
        }

        if (containsAny(n, "מי אתה", "מה אתה", "אתה ai", "אתה בינה", "האם אתה")) {
            if (containsAny(n, "אמיתי", "chatgpt", "צאט גיפיטי", "צאטגיפיטי")) {
                return "אני עוזר שיחה מקומי שנבנה במיוחד למכשיר חלש. אני לא ChatGPT ולא מודל ענק, אבל אני מסוגל לנהל שיחה פשוטה, לחשב, להסביר נושאים מוכרים, לנסח טקסטים ולזכור פרטים במכשיר.";
            }
            return "אני צ׳אט חכם מקומי. אני פועל בתוך הטלפון ללא אינטרנט, ומנסה להבין את כוונת ההודעה ולתת תשובה טבעית. אני קל ומהיר, אך הידע שלי מוגבל למנוע ולמאגר שנמצאים באפליקציה.";
        }

        if (containsAny(n, "שלום", "היי", "אהלן", "בוקר טוב", "ערב טוב", "מה נשמע", "מה קורה")) {
            String[] replies = {
                    "שלום" + (savedName.length() > 0 ? " " + savedName : "") + "! שמח לשוחח איתך. במה נתחיל?",
                    "היי! אני כאן. אפשר לשאול שאלה, לבקש חישוב או לעבוד יחד על ניסוח.",
                    "שלום וברכה! מה תרצה לעשות היום?"
            };
            return choose(replies);
        }

        if (containsAny(n, "תודה", "תודה רבה", "יישר כח", "עזרת לי")) {
            return choose(new String[] {"בשמחה! שמח שהצלחתי לעזור.", "בשמחה רבה. אפשר להמשיך מכאן לכל שאלה נוספת.", "בשמחה. אני כאן כדי לסייע."});
        }

        if (containsAny(n, "ביי", "להתראות", "לילה טוב", "סיימנו")) {
            return "להתראות! השיחה נשמרת במכשיר, ותוכל לחזור אליה כשתפתח את האפליקציה.";
        }

        if (containsAny(n, "מה אתה יודע לעשות", "מה אפשר לשאול", "איך אתה יכול לעזור", "יכולות שלך")) {
            return "אני יכול לעזור בכמה סוגי משימות:\n• חישובים ותרגילים פשוטים.\n• ניסוח הודעות, מכתבים וברכות.\n• הסברים על נושאים מוכרים.\n• תכנון יום, משימות ותקציב.\n• סיכום טקסט שתדביק כאן.\n• שמירת פרט שתבקש ממני לזכור.\n\nאני פועל ללא אינטרנט, ולכן איני יכול לבדוק חדשות או מידע שמתעדכן ברשת.";
        }

        if (containsAny(n, "מזג האוויר", "חדשות", "היום בעולם", "שער הדולר", "מחיר הביטקוין", "מה חדש היום")) {
            return "כדי לענות על מידע שמתעדכן בזמן אמת צריך חיבור למקור עדכני. האפליקציה הזאת פועלת ללא אינטרנט, ולכן לא אמציא נתון. אפשר לשאול אותי במקום זאת על הסבר כללי או על חישוב שתספק לו את המספרים.";
        }

        if (containsAny(n, "סכם", "תסכם", "תקצר", "סיכום של")) {
            String previous = lastUserTextBefore(raw);
            if (previous.length() > 0) return summarizeText(previous);
            return "בשמחה. הדבק כאן את הטקסט שתרצה לסכם, ואחזיר את הרעיונות המרכזיים בנקודות.";
        }

        if (containsAny(n, "תכתוב לי", "נסח לי", "תנסח", "כתוב לי", "מכתב", "הודעה ל", "ברכה ל")) {
            return writingHelp(raw);
        }

        if (containsAny(n, "תסביר", "הסבר לי", "מה פירוש", "מה הכוונה")) {
            String topic = extractTopic(raw);
            String known = knowledgeAnswer(n);
            if (known != null) return known;
            if (topic.length() > 1) {
                lastTopic = topic;
                return "אשמח להסביר את \"" + topic + "\".\n\nכדי לתת תשובה מדויקת ולא להמציא פרטים, כתוב באיזה תחום מדובר ומה בדיוק לא ברור לך. אוכל להסביר בהדרגה, עם דוגמה פשוטה.";
            }
            return "בשמחה. כתוב את המושג או הרעיון שתרצה שאסביר, ואנסה לפרק אותו לשלבים פשוטים.";
        }

        if (containsAny(n, "תמשיך", "עוד דוגמה", "תסביר עוד", "למה", "איך הגעת לזה", "תפרט")) {
            if (lastTopic.length() > 0) {
                return "בהמשך לנושא \"" + lastTopic + "\":\n\n" +
                        "אפשר לפרק אותו לשלושה חלקים: מה המטרה, אילו פרטים משפיעים על התוצאה, ומה עושים בפועל. אם תציין איזה חלק תרצה להעמיק, אתמקד בו ולא אחזור על כל ההסבר.";
            }
            return "כדי להמשיך בצורה מדויקת, ציין לאיזו נקודה בהודעה הקודמת אתה מתייחס.";
        }

        String knowledge = knowledgeAnswer(n);
        if (knowledge != null) return knowledge;

        if (containsAny(n, "אני עצוב", "קשה לי", "אני לחוץ", "אני מודאג", "אני שמח", "אני מתרגש")) {
            return "אני שומע אותך. תודה ששיתפת. אפשר לספר בקצרה מה קרה, ואני אנסה לעזור לך לעשות סדר במחשבות ולחשוב על צעד מעשי אחד.";
        }

        if (containsAny(n, "איך", "כיצד", "מה כדאי", "מה לעשות", "תן רעיון", "תציע")) {
            lastTopic = raw;
            return "כדי לתת תשובה שתתאים לשאלה שלך, חסר לי פרט אחד: מה המטרה או המצב שאתה מנסה לפתור?\n\nכתוב לי בקצרה מה כבר ניסית ומה התוצאה שאתה רוצה, ואציע דרך פעולה מסודרת.";
        }

        if (raw.trim().endsWith("?") || containsAny(n, "מה זה", "מי", "מתי", "איפה")) {
            lastTopic = raw;
            return "הבנתי שאתה שואל על: \"" + raw.trim() + "\".\n\nבמנוע המקומי אין מאגר ידע מלא לכל תחום. כדי שאוכל לדייק, נסה להוסיף הקשר או לנסח את השאלה באופן ממוקד יותר. אם מדובר בחישוב, אפשר לכתוב אותו ישירות.";
        }

        lastTopic = raw;
        return choose(new String[] {
                "קראתי את ההודעה שלך. אני רוצה לוודא שהבנתי נכון: מה התוצאה העיקרית שאתה מבקש לקבל?",
                "אני יכול לנסות לעזור, אבל הניסוח הזה עדיין רחב עבור המנוע המקומי. תוכל לתת דוגמה או לפרט עוד משפט אחד?",
                "כדי לענות באופן מועיל ולא לנחש, חסר לי קצת הקשר. מה חשוב לך במיוחד בנושא הזה?"
        });
    }

    private String knowledgeAnswer(String n) {
        if (containsAny(n, "בינה מלאכותית", "מה זה ai", "איך ai עובד")) {
            return "בינה מלאכותית היא שם למערכות מחשב שמבצעות משימות שדורשות בדרך כלל הבנה של מידע, זיהוי דפוסים או יצירת תשובות.\n\nיש מערכות גדולות שדורשות שרתים חזקים, ויש מנועים קטנים ופשוטים שפועלים על המכשיר. האפליקציה הזאת שייכת לסוג השני: היא משתמשת בכללים, זיהוי כוונות ומאגר תשובות מקומי.";
        }
        if (containsAny(n, "סוללה", "לחסוך בסוללה", "הסוללה נגמרת")) {
            return "כדי לצמצם צריכת סוללה בטלפון:\n1. הורד את בהירות המסך לרמה נוחה.\n2. כבה Bluetooth או Wi‑Fi כשאינם נחוצים.\n3. סגור יישומים שאינם בשימוש.\n4. קצר את זמן כיבוי המסך.\n5. הימנע מהשארת הטלפון בשמש או במקום חם.\n\nבמכשיר ישן, מצב הסוללה עצמו עשוי להיות גורם משמעותי.";
        }
        if (containsAny(n, "להאיץ", "טלפון איטי", "מכשיר איטי", "איטי מאוד")) {
            return "כמה צעדים בטוחים שיכולים לעזור למכשיר ותיק:\n1. השאר מקום פנוי באחסון.\n2. הסר יישומים שאינך משתמש בהם.\n3. סגור יישומים כבדים שרצים ברקע.\n4. הפעל מחדש מדי פעם.\n5. הימנע מרקעים חיים ומווידג׳טים רבים.\n\nאל תמחק קובצי מערכת ואל תשנה הרשאות מערכת בלי גיבוי.";
        }
        if (containsAny(n, "nfc", "תקשורת טווח קצר")) {
            return "NFC היא תקשורת אלחוטית לטווח קצר מאוד. היא משמשת, בין היתר, לקריאת תגיות ולפעולות קירבה. כדי להשתמש בה חייב להיות במכשיר רכיב NFC פיזי; אפליקציה לבדה אינה יכולה להוסיף חומרה שחסרה בטלפון.";
        }
        if (containsAny(n, "wifi", "wi-fi", "רשת אלחוטית")) {
            return "Wi‑Fi מחבר את הטלפון לרשת אלחוטית מקומית, שבדרך כלל מאפשרת גם גישה לאינטרנט דרך נתב. חיבור Wi‑Fi כשלעצמו אינו מבטיח שיש אינטרנט — ייתכן שהטלפון מחובר לנתב אך הנתב אינו מחובר לרשת.";
        }
        if (containsAny(n, "בלוטות", "bluetooth")) {
            return "Bluetooth הוא תקן תקשורת אלחוטית לטווח קצר, שמיועד לחיבור בין מכשירים כמו אוזניות, רמקולים ומקלדות. הוא שונה מ־Wi‑Fi, שמיועד בדרך כלל להעברת נתונים ברשת מקומית.";
        }
        if (containsAny(n, "גיבוי", "לגבות נתונים", "לשמור נתונים")) {
            return "גיבוי טוב שומר עותק נוסף של המידע במקום נפרד מהמכשיר. כדאי לגבות תמונות, אנשי קשר ומסמכים, ולוודא מדי פעם שאפשר לפתוח את קובצי הגיבוי. לפני איפוס או החלפת מכשיר, בדוק שהגיבוי הושלם.";
        }
        if (containsAny(n, "תקציב", "לנהל הוצאות", "ניהול הוצאות")) {
            return "דרך פשוטה לנהל תקציב:\n1. רשום את כל ההכנסות.\n2. חלק את ההוצאות לקטגוריות.\n3. רשום כל הוצאה בסמוך לביצועה.\n4. השווה פעם בשבוע בין התכנון לביצוע.\n5. קבע סכום חודשי לחיסכון ולהוצאות בלתי צפויות.\n\nהנתונים המדויקים שלך חשובים יותר מכל כלל אצבע.";
        }
        if (containsAny(n, "ללמוד למבחן", "לימוד למבחן", "להתכונן למבחן")) {
            return "תוכנית חזרה יעילה יכולה להיות:\n1. חלק את החומר לנושאים קטנים.\n2. התחל בזיהוי מה שאתה כבר יודע.\n3. למד נושא אחד בכל פעם.\n4. סגור את הספר ונסה להסביר מהזיכרון.\n5. חזור שוב על החלקים שבהם התקשית.\n\nעדיף תרגול פעיל קצר וחוזר על פני קריאה רצופה בלבד.";
        }
        if (containsAny(n, "אחוז", "אחוזים")) {
            return "אחוז הוא חלק מתוך מאה. לדוגמה, 10% הם עשירית מהמספר, ו־25% הם רבע ממנו. כדי לחשב אחוז: מכפילים את המספר באחוז ומחלקים ב־100. אפשר גם לכתוב לי תרגיל ואחשב אותו.";
        }
        if (containsAny(n, "להתרכז", "ריכוז", "להפסיק לדחות")) {
            return "כדי להתחיל משימה שקשה להתרכז בה:\n1. הגדר משימה אחת קטנה וברורה.\n2. הרחק הסחות דעת לכמה דקות.\n3. קבע זמן קצר להתחלה, למשל 15 דקות.\n4. בסיום בדוק מה הושלם ומה הצעד הבא.\n\nהמטרה הראשונה היא להתחיל, לא לסיים הכול בבת אחת.";
        }
        if (containsAny(n, "סדר פעולות", "סוגריים", "חשבון")) {
            return "בסדר פעולות החשבון פותרים קודם סוגריים, אחר כך כפל וחילוק, ולבסוף חיבור וחיסור. כשיש פעולות באותה דרגה, פותרים משמאל לימין. שלח תרגיל ואפתור אותו שלב אחר שלב.";
        }
        return null;
    }

    private String writingHelp(String raw) {
        String n = normalize(raw);
        String subject = extractTopic(raw);
        if (containsAny(n, "ברכה")) {
            String who = subject.length() > 0 ? subject : "לך";
            return "אפשר לנסח כך:\n\n"ל + who + ",\nמאחל לך הצלחה רבה, ברכה והצלחה בכל מעשה ידיך. שתזכה לראות פירות טובים בעמלך ולשמוח בכל הטוב.\n\nבברכה,\n[השם שלך]\n\nאפשר להתאים את הברכה לאירוע ולסגנון הרצוי.";
        }
        if (containsAny(n, "מכתב")) {
            return "הנה מבנה מסודר למכתב:\n\nלכבוד [שם הנמען],\n\nהנדון: [נושא הפנייה]\n\nשלום וברכה,\n\nאני פונה אליכם בנושא [תיאור קצר של העניין]. אבקש לבדוק את הדברים ולעדכן אותי כיצד ניתן להתקדם.\n\nתודה מראש על הטיפול וההתייחסות.\n\nבברכה,\n[שם]\n\nכתוב לי למי המכתב ומה מטרתו, ואנסח גרסה ממוקדת.";
        }
        return "בשמחה. הנה נוסח בסיסי שאפשר להתאים:\n\nשלום וברכה,\nרציתי לפנות אליך בעניין [נושא ההודעה]. אשמח אם נוכל לבדוק את הדברים ולראות כיצד אפשר להתקדם.\nתודה רבה על הזמן והעזרה.\n\nכדי לדייק את הנוסח, כתוב לי למי ההודעה מיועדת ומה תרצה להשיג בה.";
    }

    private String extractTopic(String raw) {
        String s = raw.trim();
        String[] starters = {"תסביר לי", "הסבר לי", "מה זה", "מה פירוש", "תכתוב לי", "כתוב לי", "נסח לי", "ברכה ל", "מכתב ל"};
        String lower = s.toLowerCase();
        for (String prefix : starters) {
            int i = lower.indexOf(prefix);
            if (i >= 0) {
                s = s.substring(i + prefix.length()).trim();
                break;
            }
        }
        return s.replaceAll("[?!.,:]+$", "").trim();
    }

    private String lastUserTextBefore(String current) {
        for (int i = messages.size() - 2; i >= 0; i--) {
            ChatMessage m = messages.get(i);
            if (m.user && !m.text.equals(current)) return m.text;
        }
        return "";
    }

    private String summarizeText(String value) {
        String cleaned = value.trim();
        String[] sentences = cleaned.split("(?<=[.!?])\\s+|\\n+");
        StringBuilder result = new StringBuilder("עיקרי הדברים:\n");
        int limit = detailed ? 4 : 2;
        int count = 0;
        for (String sentence : sentences) {
            String s = sentence.trim();
            if (s.length() < 3) continue;
            result.append("• ").append(s);
            if (s.length() > 180) result.setLength(result.length() - s.length());
            result.append("\n");
            count++;
            if (count >= limit) break;
        }
        if (count == 0) return "לא מצאתי בטקסט משפטים שאפשר לסכם. נסה לשלוח טקסט מלא יותר.";
        result.append("\nזהו סיכום תמציתי המבוסס על הטקסט ששלחת בלבד.");
        return result.toString();
    }

    private String calculate(String raw, String normalized) {
        if (containsAny(normalized, " אחוז מ ", " אחוזים מ ")) {
            Matcher m = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*אחוז(?:ים)?\\s*מ\\s*(\\d+(?:[.,]\\d+)?)").matcher(normalized);
            if (m.find()) {
                double percent = Double.parseDouble(m.group(1).replace(",", "."));
                double total = Double.parseDouble(m.group(2).replace(",", "."));
                return number.format(total * percent / 100.0) + " הם " + number.format(percent) + "% מתוך " + number.format(total) + ".";
            }
        }

        String s = normalized.replace("כפול", "*").replace("פעמים", "*")
                .replace("מכפלת", "*").replace("לחלק ל", "/").replace("חלקי", "/")
                .replace("מחולק ב", "/").replace("פלוס", "+").replace("ועוד", "+")
                .replace("מינוס", "-").replace("פחות", "-")
                .replace("×", "*").replace("÷", "/");
        boolean mathCue = containsAny(normalized, "כמה זה", "חשב", "תחשב", "מה יוצא", "פלוס", "ועוד", "כפול", "חלקי", "פחות", "מינוס");
        if (!mathCue && !s.matches(".*\\d\\s*[+*/-]\\s*\\d.*")) return null;

        Matcher first = Pattern.compile("\\d").matcher(s);
        if (!first.find()) return null;
        s = s.substring(first.start());
        StringBuilder expr = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '0' && c <= '9') || c == '.' || c == ',' ||
                    c == '+' || c == '-' || c == '*' || c == '/' || c == '(' || c == ')') {
                expr.append(c == ',' ? '.' : c);
            } else if (Character.isWhitespace(c)) {
                expr.append(' ');
            }
        }
        String expression = expr.toString().trim();
        if (!expression.matches(".*\\d.*[+*/-].*\\d.*") && !expression.matches(".*\\d.*[+*/-].*\\d.*")) return null;
        try {
            ExpressionParser parser = new ExpressionParser(expression);
            double answer = parser.parse();
            return "התוצאה היא: " + number.format(answer) +
                    (detailed ? "\n\nחישבתי לפי סדר הפעולות הרגיל: סוגריים, כפל וחילוק, ואז חיבור וחיסור." : "");
        } catch (ArithmeticException e) {
            return "אי אפשר לחלק באפס.";
        } catch (Exception e) {
            return "זיהיתי ניסיון לחשב, אבל לא הצלחתי לקרוא את התרגיל. כתוב אותו כך: 25 * 4 + 3.";
        }
    }

    private static class ExpressionParser {
        private final String s;
        private int pos = 0;
        ExpressionParser(String value) { s = value; }

        double parse() {
            double value = expression();
            spaces();
            if (pos != s.length()) throw new IllegalArgumentException("extra input");
            return value;
        }

        private double expression() {
            double value = term();
            while (true) {
                spaces();
                if (take('+')) value += term();
                else if (take('-')) value -= term();
                else return value;
            }
        }

        private double term() {
            double value = factor();
            while (true) {
                spaces();
                if (take('*')) value *= factor();
                else if (take('/')) {
                    double divisor = factor();
                    if (divisor == 0) throw new ArithmeticException();
                    value /= divisor;
                } else return value;
            }
        }

        private double factor() {
            spaces();
            if (take('+')) return factor();
            if (take('-')) return -factor();
            if (take('(')) {
                double value = expression();
                spaces();
                if (!take(')')) throw new IllegalArgumentException("missing )");
                return value;
            }
            int start = pos;
            while (pos < s.length() && ((s.charAt(pos) >= '0' && s.charAt(pos) <= '9') || s.charAt(pos) == '.')) pos++;
            if (start == pos) throw new IllegalArgumentException("number expected");
            return Double.parseDouble(s.substring(start, pos));
        }

        private boolean take(char c) {
            if (pos < s.length() && s.charAt(pos) == c) { pos++; return true; }
            return false;
        }
        private void spaces() { while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++; }
    }

    private String normalize(String value) {
        String s = value.toLowerCase(Locale.US);
        s = s.replaceAll("[\\u0591-\\u05C7]", "");
        s = s.replace('״', '"').replace('׳', '\'');
        s = s.replaceAll("[^א-תa-z0-9%+*/().,\\-\\s]", " ");
        s = s.replaceAll("\\s+", " ").trim();
        return s;
    }

    private boolean containsAny(String text, String... terms) {
        for (String term : terms) if (text.contains(term)) return true;
        return false;
    }

    private String choose(String[] options) {
        int index = (int)(Math.random() * options.length);
        return options[index];
    }
}