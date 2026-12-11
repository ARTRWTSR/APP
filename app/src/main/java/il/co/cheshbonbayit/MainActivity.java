package il.co.cheshbonbayit;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private static final String PREFS = "home_budget_v2";
    private static final int RESTORE_REQUEST = 501;
    private final ArrayList<Entry> entries = new ArrayList<Entry>();
    private final ArrayList<String> accounts = new ArrayList<String>();
    private final ArrayList<NamedAmount> funds = new ArrayList<NamedAmount>();
    private final ArrayList<Debt> debts = new ArrayList<Debt>();
    private final java.util.HashMap<String, Double> openingBalances = new java.util.HashMap<String, Double>();
    private double extraTithe = 0;
    private Calendar monthStart;
    private Calendar selectedDate;
    private LinearLayout root;
    private TextView titleText;
    private TextView summaryText;
    private TextView selectedText;
    private TableLayout calendarTable;
    private final int bg = Color.rgb(22, 34, 30);
    private final int card = Color.rgb(35, 52, 46);
    private final int text = Color.rgb(244, 248, 245);
    private final int muted = Color.rgb(165, 184, 174);
    private final int green = Color.rgb(90, 205, 145);
    private final int red = Color.rgb(245, 125, 120);
    private final DecimalFormat fmt = new DecimalFormat("#,##0.##");

    private int dp(float n) {
        return (int)(n * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        loadData();
        if (accounts.size() == 0) {
            accounts.add("חשבון בנק");
            accounts.add("מזומן");
            accounts.add("אשראי");
        }
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 12);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        selectedDate = (Calendar)today.clone();
        monthStart = firstDayOfHebrewMonth(today);
        buildScreen();
        render();
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setIncludeFontPadding(false);
        return v;
    }

    private GradientDrawable rounded(int color, int radius, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }

    private Button button(String value, int color) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextSize(11);
        b.setTextColor(text);
        b.setAllCaps(false);
        b.setPadding(dp(3), 0, dp(3), 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setBackgroundDrawable(rounded(color, 8, 0));
        return b;
    }

    private void buildScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(4), dp(3), dp(4), dp(3));
        root.setBackgroundColor(bg);
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = label("₪  חשבון הבית", 15, text, true);
        brand.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(23), 1));
        Button more = button("⋮", card);
        header.addView(more, new LinearLayout.LayoutParams(dp(34), dp(23)));
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMore(); }
        });
        root.addView(header);

        LinearLayout monthRow = new LinearLayout(this);
        monthRow.setGravity(Gravity.CENTER_VERTICAL);
        Button prev = button("‹", card);
        Button next = button("›", card);
        monthRow.addView(prev, new LinearLayout.LayoutParams(dp(35), dp(21)));
        titleText = label("", 13, green, true);
        monthRow.addView(titleText, new LinearLayout.LayoutParams(0, dp(21), 1));
        monthRow.addView(next, new LinearLayout.LayoutParams(dp(35), dp(21)));
        root.addView(monthRow);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveMonth(-1); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveMonth(1); }
        });

        summaryText = label("", 10, text, true);
        summaryText.setBackgroundDrawable(rounded(card, 7, 0));
        LinearLayout.LayoutParams sumParams = new LinearLayout.LayoutParams(-1, dp(21));
        sumParams.topMargin = dp(2);
        sumParams.bottomMargin = dp(2);
        root.addView(summaryText, sumParams);

        calendarTable = new TableLayout(this);
        calendarTable.setStretchAllColumns(true);
        root.addView(calendarTable, new LinearLayout.LayoutParams(-1, 0, 1));

        selectedText = label("", 10, muted, true);
        selectedText.setGravity(Gravity.CENTER);
        root.addView(selectedText, new LinearLayout.LayoutParams(-1, dp(19)));

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER);
        Button add = button("+ תנועה", Color.rgb(26, 112, 78));
        Button list = button("תנועות היום", card);
        Button tools = button("חשבונות ועוד", card);
        footer.addView(add, new LinearLayout.LayoutParams(0, dp(27), 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(27), 1);
        p.leftMargin = dp(3);
        footer.addView(list, p);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(27), 1);
        p2.leftMargin = dp(3);
        footer.addView(tools, p2);
        root.addView(footer);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addEntry(); }
        });
        list.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSelectedEntries(); }
        });
        tools.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMore(); }
        });
    }

    private void moveMonth(int delta) {
        Calendar target;
        if (delta > 0) {
            target = (Calendar)monthStart.clone();
            target.add(Calendar.DAY_OF_MONTH, hebrewMonthLength(monthStart) + 1);
        } else {
            target = (Calendar)monthStart.clone();
            target.add(Calendar.DAY_OF_MONTH, -1);
        }
        monthStart = firstDayOfHebrewMonth(target);
        selectedDate = (Calendar)monthStart.clone();
        render();
    }

    private void render() {
        materializeFixedEntries();
        HebrewDate hd = hebrewDate(monthStart);
        titleText.setText(hd.month + " " + hd.year);
        ArrayList<Entry> month = monthEntries(monthStart);
        double income = 0, expense = 0;
        for (Entry e : month) {
            if ("income".equals(e.type)) income += e.amount;
            else expense += e.amount;
        }
        summaryText.setText("הכנסות  " + money(income) + "     הוצאות  " + money(expense) + "     יתרה  " + money(income - expense));
        renderCalendar();
        HebrewDate selected = hebrewDate(selectedDate);
        selectedText.setText("נבחר: " + selected.day + " " + selected.month + "  ·  " + dayEntries(selectedDate).size() + " תנועות");
    }

    private void renderCalendar() {
        calendarTable.removeAllViews();
        String[] days = new String[] {"א", "ב", "ג", "ד", "ה", "ו", "ש"};
        TableRow week = new TableRow(this);
        for (int i = 0; i < 7; i++) {
            TextView v = label(days[i], 9, muted, true);
            week.addView(v, new TableRow.LayoutParams(0, dp(15), 1));
        }
        calendarTable.addView(week, new TableLayout.LayoutParams(-1, dp(15)));

        int length = hebrewMonthLength(monthStart);
        int offset = monthStart.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        int cell = 0;
        for (int row = 0; row < 6; row++) {
            TableRow tr = new TableRow(this);
            for (int col = 0; col < 7; col++) {
                final int dayIndex = cell - offset + 1;
                TextView v;
                if (dayIndex < 1 || dayIndex > length) {
                    v = label("", 8, muted, false);
                    v.setBackgroundDrawable(rounded(bg, 4, 0));
                } else {
                    final Calendar day = (Calendar)monthStart.clone();
                    day.add(Calendar.DAY_OF_MONTH, dayIndex - 1);
                    HebrewDate info = hebrewDate(day);
                    ArrayList<Entry> dayMoves = dayEntries(day);
                    String mark = dayMoves.size() == 0 ? "" : "•";
                    v = label(String.valueOf(info.day) + (mark.length() == 0 ? "" : "\n" + mark), 9, dayColor(dayMoves), true);
                    boolean selected = sameDay(day, selectedDate);
                    v.setBackgroundDrawable(rounded(selected ? Color.rgb(42, 111, 82) : card, 4, selected ? green : 0));
                    v.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View view) {
                            selectedDate = (Calendar)day.clone();
                            render();
                        }
                    });
                }
                tr.addView(v, new TableRow.LayoutParams(0, dp(18), 1));
                cell++;
            }
            calendarTable.addView(tr, new TableLayout.LayoutParams(-1, dp(18)));
        }
    }

    private int dayColor(ArrayList<Entry> list) {
        boolean in = false, out = false;
        for (Entry e : list) {
            if ("income".equals(e.type)) in = true; else out = true;
        }
        if (in && out) return Color.rgb(245, 204, 112);
        if (in) return green;
        if (out) return red;
        return text;
    }

    private ArrayList<Entry> monthEntries(Calendar reference) {
        HebrewDate wanted = hebrewDate(reference);
        ArrayList<Entry> result = new ArrayList<Entry>();
        for (Entry e : entries) {
            HebrewDate h = hebrewDate(parseDate(e.date));
            if (h.year == wanted.year && h.month.equals(wanted.month)) result.add(e);
        }
        Collections.sort(result, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) { return a.date.compareTo(b.date); }
        });
        return result;
    }

    private ArrayList<Entry> dayEntries(Calendar date) {
        ArrayList<Entry> result = new ArrayList<Entry>();
        String key = isoDate(date);
        for (Entry e : entries) if (key.equals(e.date)) result.add(e);
        Collections.sort(result, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) { return a.date.compareTo(b.date); }
        });
        return result;
    }

    private void addEntry() {
        final EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("שם ההכנסה או ההוצאה");
        final EditText amount = new EditText(this);
        amount.setSingleLine(true);
        amount.setHint("סכום בש״ח");
        amount.setInputType(8194);
        final Spinner type = new Spinner(this);
        type.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, new String[] {"הוצאה", "הכנסה"}));
        final Spinner account = new Spinner(this);
        account.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, accounts));
        final CheckBox tithe = new CheckBox(this);
        tithe.setText("הופרשו מעשרות מההכנסה");
        tithe.setTextColor(text);
        final CheckBox fixed = new CheckBox(this);
        fixed.setText("תנועה קבועה בכל חודש");
        fixed.setTextColor(text);
        LinearLayout form = formLayout();
        addField(form, "סוג תנועה", type);
        addField(form, "תיאור", name);
        addField(form, "סכום", amount);
        addField(form, "חשבון", account);
        form.addView(tithe);
        form.addView(fixed);
        new AlertDialog.Builder(this).setTitle("הוספת תנועה")
            .setView(form)
            .setPositiveButton("שמירה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    String n = name.getText().toString().trim();
                    double value = parseAmount(amount.getText().toString());
                    if (n.length() == 0 || value <= 0) {
                        toast("יש למלא תיאור וסכום תקין");
                        return;
                    }
                    Entry e = new Entry();
                    e.id = String.valueOf(System.currentTimeMillis());
                    e.type = type.getSelectedItemPosition() == 1 ? "income" : "expense";
                    e.name = n;
                    e.amount = value;
                    e.date = isoDate(selectedDate);
                    e.account = String.valueOf(account.getSelectedItem());
                    e.tithed = "income".equals(e.type) && tithe.isChecked();
                    e.fixed = fixed.isChecked();
                    entries.add(e);
                    saveData();
                    render();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private LinearLayout formLayout() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(3), dp(8), dp(3));
        box.setBackgroundColor(card);
        return box;
    }

    private void addField(LinearLayout box, String caption, View field) {
        TextView l = label(caption, 11, muted, true);
        l.setGravity(Gravity.RIGHT);
        box.addView(l, new LinearLayout.LayoutParams(-1, dp(19)));
        box.addView(field, new LinearLayout.LayoutParams(-1, dp(38)));
    }

    private void showSelectedEntries() {
        final ArrayList<Entry> list = dayEntries(selectedDate);
        if (list.size() == 0) {
            toast("אין תנועות ביום הזה");
            return;
        }
        String[] labels = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            labels[i] = e.name + "  ·  " + money(e.amount) + ("income".equals(e.type) ? " +" : " −");
        }
        new AlertDialog.Builder(this).setTitle("תנועות ביום הנבחר")
            .setItems(labels, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, final int which) {
                    final Entry e = list.get(which);
                    new AlertDialog.Builder(MainActivity.this).setTitle(e.name)
                        .setMessage(money(e.amount) + "\n" + ("income".equals(e.type) ? "הכנסה" : "הוצאה") + "\n" + e.date + "\n" + e.account)
                        .setPositiveButton("סגור", null)
                        .setNeutralButton("מחיקה", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface dialog, int w) {
                                entries.remove(e);
                                saveData();
                                render();
                            }
                        }).show();
                }
            }).setNegativeButton("סגירה", null).show();
    }

    private void showMore() {
        final String[] actions = new String[] {"חשבונות ויתרות", "קופות וחסכונות", "חובות", "מעשרות", "דוח כללי", "גיבוי לקובץ", "שחזור מגיבוי"};
        new AlertDialog.Builder(this).setTitle("ניהול חשבון הבית")
            .setItems(actions, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    if (which == 0) showAccounts();
                    else if (which == 1) showFunds();
                    else if (which == 2) showDebts();
                    else if (which == 3) showTithe();
                    else if (which == 4) showReport();
                    else if (which == 5) backup();
                    else restore();
                }
            }).show();
    }

    private void showAccounts() {
        StringBuilder b = new StringBuilder();
        for (String a : accounts) {
            double balance = openingBalances.containsKey(a) ? openingBalances.get(a) : 0;
            for (Entry e : entries) if (a.equals(e.account)) balance += ("income".equals(e.type) ? e.amount : -e.amount);
            b.append(a).append(": ").append(money(balance)).append("\n");
        }
        new AlertDialog.Builder(this).setTitle("חשבונות ויתרות").setMessage(b.toString())
            .setPositiveButton("סגור", null)
            .setNeutralButton("הוספת חשבון", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { addAccount(); }
            }).show();
    }

    private void addAccount() {
        final EditText name = new EditText(this);
        name.setHint("שם החשבון");
        final EditText balance = new EditText(this);
        balance.setHint("יתרת פתיחה");
        balance.setInputType(8194);
        LinearLayout form = formLayout();
        addField(form, "שם", name);
        addField(form, "יתרת פתיחה בש״ח", balance);
        new AlertDialog.Builder(this).setTitle("חשבון חדש").setView(form)
            .setPositiveButton("שמירה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) return;
                    if (!accounts.contains(n)) accounts.add(n);
                    openingBalances.put(n, parseAmount(balance.getText().toString()));
                    saveData();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void showFunds() {
        StringBuilder b = new StringBuilder();
        for (NamedAmount f : funds) b.append(f.name).append(": ").append(money(f.amount)).append("\n");
        new AlertDialog.Builder(this).setTitle("קופות וחסכונות").setMessage(b.length() == 0 ? "עדיין לא הוגדרו קופות." : b.toString())
            .setPositiveButton("סגור", null)
            .setNeutralButton("קופה חדשה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { addNamedAmount(false); }
            }).show();
    }

    private void showDebts() {
        StringBuilder b = new StringBuilder();
        for (Debt debt : debts) b.append(debt.done ? "✓ " : "• ").append(debt.name).append(": ").append(money(debt.amount)).append("\n");
        new AlertDialog.Builder(this).setTitle("מעקב חובות").setMessage(b.length() == 0 ? "אין חובות רשומים." : b.toString())
            .setPositiveButton("סגור", null)
            .setNeutralButton("הוספת חוב", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { addDebt(); }
            }).show();
    }

    private void addNamedAmount(final boolean debt) {
        final EditText name = new EditText(this);
        name.setHint(debt ? "שם החוב" : "שם הקופה");
        final EditText amount = new EditText(this);
        amount.setHint("סכום");
        amount.setInputType(8194);
        LinearLayout form = formLayout();
        addField(form, "שם", name);
        addField(form, "סכום", amount);
        new AlertDialog.Builder(this).setTitle(debt ? "הוספת חוב" : "קופה חדשה").setView(form)
            .setPositiveButton("שמירה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) return;
                    if (debt) {
                        Debt x = new Debt();
                        x.name = n;
                        x.amount = parseAmount(amount.getText().toString());
                        debts.add(x);
                    } else {
                        NamedAmount x = new NamedAmount();
                        x.name = n;
                        x.amount = parseAmount(amount.getText().toString());
                        funds.add(x);
                    }
                    saveData();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void addDebt() { addNamedAmount(true); }

    private void showTithe() {
        ArrayList<Entry> list = monthEntries(monthStart);
        double due = 0, paid = extraTithe;
        for (Entry e : list) {
            if ("income".equals(e.type)) {
                due += e.amount * 0.10;
                if (e.tithed) paid += e.amount * 0.10;
            }
        }
        final double required = Math.max(0, due - paid);
        new AlertDialog.Builder(this).setTitle("מעשרות · 10% מההכנסות")
            .setMessage("יעד החודש: " + money(due) + "\nכבר הופרש: " + money(paid) + "\nנותר להפרשה: " + money(required))
            .setPositiveButton("סגור", null)
            .setNeutralButton("סימון הפרשה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { addExtraTithe(); }
            }).show();
    }

    private void addExtraTithe() {
        final EditText amount = new EditText(this);
        amount.setHint("סכום שהופרש");
        amount.setInputType(8194);
        new AlertDialog.Builder(this).setTitle("עדכון הפרשה").setView(amount)
            .setPositiveButton("שמירה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    extraTithe += parseAmount(amount.getText().toString());
                    saveData();
                    showTithe();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void showReport() {
        double income = 0, expense = 0;
        for (Entry e : entries) {
            if ("income".equals(e.type)) income += e.amount; else expense += e.amount;
        }
        new AlertDialog.Builder(this).setTitle("דוח כללי")
            .setMessage("כלל הכנסות: " + money(income) + "\nכלל הוצאות: " + money(expense) + "\nיתרה: " + money(income - expense) + "\nמספר תנועות: " + entries.size())
            .setPositiveButton("סגור", null).show();
    }

    private void backup() {
        try {
            File dir = new File(Environment.getExternalStorageDirectory(), "CheshbonBayit");
            if (!dir.exists() && !dir.mkdirs()) throw new Exception("לא ניתן ליצור תיקיית גיבוי");
            File file = new File(dir, "backup.json");
            FileOutputStream out = new FileOutputStream(file);
            out.write(exportJson().toString(2).getBytes("UTF-8"));
            out.close();
            toast("הגיבוי נשמר: " + file.getAbsolutePath());
        } catch (Exception e) {
            toast("שגיאה בשמירת הגיבוי: " + e.getMessage());
        }
    }

    private void restore() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("application/json");
            startActivityForResult(Intent.createChooser(intent, "בחירת קובץ גיבוי"), RESTORE_REQUEST);
        } catch (Exception e) {
            toast("לא ניתן לפתוח בורר קבצים");
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != RESTORE_REQUEST || resultCode != RESULT_OK || data == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(data.getData());
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder b = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) b.append(line);
            reader.close();
            importJson(new JSONObject(b.toString()));
            saveData();
            render();
            toast("הגיבוי שוחזר");
        } catch (Exception e) {
            toast("קובץ הגיבוי אינו תקין");
        }
    }

    private JSONObject exportJson() throws JSONException {
        JSONObject root = new JSONObject();
        JSONArray a = new JSONArray();
        for (Entry e : entries) {
            JSONObject x = new JSONObject();
            x.put("id", e.id); x.put("type", e.type); x.put("name", e.name); x.put("amount", e.amount);
            x.put("date", e.date); x.put("account", e.account); x.put("tithed", e.tithed); x.put("fixed", e.fixed);
            x.put("source", e.sourceId);
            a.put(x);
        }
        root.put("entries", a);
        JSONArray ac = new JSONArray();
        for (String n : accounts) {
            JSONObject x = new JSONObject();
            x.put("name", n);
            x.put("balance", openingBalances.containsKey(n) ? openingBalances.get(n) : 0);
            ac.put(x);
        }
        root.put("accounts", ac);
        JSONArray fa = new JSONArray();
        for (NamedAmount f : funds) {
            JSONObject x = new JSONObject(); x.put("name", f.name); x.put("amount", f.amount); fa.put(x);
        }
        root.put("funds", fa);
        JSONArray da = new JSONArray();
        for (Debt d : debts) {
            JSONObject x = new JSONObject(); x.put("name", d.name); x.put("amount", d.amount); x.put("done", d.done); da.put(x);
        }
        root.put("debts", da);
        root.put("extraTithe", extraTithe);
        return root;
    }

    private void importJson(JSONObject root) throws JSONException {
        entries.clear(); accounts.clear(); funds.clear(); debts.clear(); openingBalances.clear();
        JSONArray a = root.optJSONArray("entries");
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            Entry e = new Entry();
            e.id = x.optString("id", String.valueOf(System.currentTimeMillis() + i));
            e.type = x.optString("type", "expense");
            e.name = x.optString("name", "");
            e.amount = x.optDouble("amount", 0);
            e.date = x.optString("date", isoDate(Calendar.getInstance()));
            e.account = x.optString("account", "מזומן");
            e.tithed = x.optBoolean("tithed", false);
            e.fixed = x.optBoolean("fixed", false);
            e.sourceId = x.optString("source", "");
            entries.add(e);
        }
        JSONArray ac = root.optJSONArray("accounts");
        if (ac != null) for (int i = 0; i < ac.length(); i++) {
            JSONObject x = ac.getJSONObject(i);
            String n = x.optString("name", "");
            if (n.length() > 0) { accounts.add(n); openingBalances.put(n, x.optDouble("balance", 0)); }
        }
        JSONArray fa = root.optJSONArray("funds");
        if (fa != null) for (int i = 0; i < fa.length(); i++) {
            JSONObject x = fa.getJSONObject(i);
            NamedAmount f = new NamedAmount(); f.name = x.optString("name", ""); f.amount = x.optDouble("amount", 0); funds.add(f);
        }
        JSONArray da = root.optJSONArray("debts");
        if (da != null) for (int i = 0; i < da.length(); i++) {
            JSONObject x = da.getJSONObject(i);
            Debt d = new Debt(); d.name = x.optString("name", ""); d.amount = x.optDouble("amount", 0); d.done = x.optBoolean("done", false); debts.add(d);
        }
        extraTithe = root.optDouble("extraTithe", 0);
    }

    private void loadData() {
        try {
            String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString("data", "");
            if (raw.length() > 0) importJson(new JSONObject(raw));
        } catch (Exception ignored) { }
    }

    private void saveData() {
        try {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("data", exportJson().toString()).commit();
        } catch (Exception e) {
            toast("שגיאה בשמירת הנתונים");
        }
    }

    private void materializeFixedEntries() {
        HebrewDate current = hebrewDate(monthStart);
        ArrayList<Entry> templates = new ArrayList<Entry>();
        for (Entry e : entries) if (e.fixed) templates.add(e);
        boolean changed = false;
        for (Entry template : templates) {
            HebrewDate sourceDate = hebrewDate(parseDate(template.date));
            if (sourceDate.year == current.year && sourceDate.month.equals(current.month)) continue;
            boolean exists = false;
            for (Entry e : entries) {
                if (template.id.equals(e.sourceId)) {
                    HebrewDate dest = hebrewDate(parseDate(e.date));
                    if (dest.year == current.year && dest.month.equals(current.month)) { exists = true; break; }
                }
            }
            if (!exists) {
                Calendar date = (Calendar)monthStart.clone();
                int last = hebrewMonthLength(monthStart);
                date.add(Calendar.DAY_OF_MONTH, Math.min(sourceDate.day, last) - 1);
                Entry copy = new Entry();
                copy.id = template.id + "-" + current.year + "-" + current.month;
                copy.sourceId = template.id;
                copy.type = template.type; copy.name = template.name; copy.amount = template.amount;
                copy.date = isoDate(date); copy.account = template.account; copy.tithed = template.tithed;
                entries.add(copy);
                changed = true;
            }
        }
        if (changed) saveData();
    }

    private static class Entry {
        String id = "";
        String type = "expense";
        String name = "";
        String date = "";
        String account = "מזומן";
        String sourceId = "";
        double amount = 0;
        boolean tithed = false;
        boolean fixed = false;
    }
    private static class NamedAmount { String name = ""; double amount = 0; }
    private static class Debt { String name = ""; double amount = 0; boolean done = false; }
    private static class HebrewDate { int day; int year; String month; }

    private boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
               a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private String money(double value) {
        return "₪" + fmt.format(value);
    }

    private double parseAmount(String value) {
        try { return Double.parseDouble(value.replace(",", "").trim()); }
        catch (Exception e) { return 0; }
    }

    private void toast(String value) {
        Toast.makeText(this, value, Toast.LENGTH_LONG).show();
    }

    private String isoDate(Calendar c) {
        return c.get(Calendar.YEAR) + "-" + pad(c.get(Calendar.MONTH) + 1) + "-" + pad(c.get(Calendar.DAY_OF_MONTH));
    }

    private String pad(int n) { return n < 10 ? "0" + n : String.valueOf(n); }

    private Calendar parseDate(String value) {
        Calendar c = Calendar.getInstance();
        try {
            String[] p = value.split("-");
            c.set(Calendar.YEAR, Integer.parseInt(p[0]));
            c.set(Calendar.MONTH, Integer.parseInt(p[1]) - 1);
            c.set(Calendar.DAY_OF_MONTH, Integer.parseInt(p[2]));
        } catch (Exception ignored) { }
        c.set(Calendar.HOUR_OF_DAY, 12); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    private Calendar firstDayOfHebrewMonth(Calendar date) {
        HebrewDate h = hebrewDate(date);
        Calendar start = (Calendar)date.clone();
        start.add(Calendar.DAY_OF_MONTH, 1 - h.day);
        start.set(Calendar.HOUR_OF_DAY, 12);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        return start;
    }

    private int hebrewMonthLength(Calendar start) {
        HebrewDate initial = hebrewDate(start);
        Calendar c = (Calendar)start.clone();
        int count = 0;
        do {
            count++;
            c.add(Calendar.DAY_OF_MONTH, 1);
            HebrewDate next = hebrewDate(c);
            if (next.year != initial.year || !next.month.equals(initial.month)) break;
        } while (count < 30);
        return count;
    }

    private boolean hebrewLeap(int year) {
        return ((7 * year + 1) % 19) < 7;
    }

    private long hebrewElapsed(int year) {
        long months = (235L * year - 234) / 19;
        long parts = 204 + 793 * (months % 1080);
        long hours = 5 + 12 * months + 793 * (months / 1080) + parts / 1080;
        long day = 1 + 29 * months + hours / 24;
        long remaining = 1080 * (hours % 24) + (parts % 1080);
        if (remaining >= 19440 ||
            (day % 7 == 2 && remaining >= 9924 && !hebrewLeap(year)) ||
            (day % 7 == 1 && remaining >= 16789 && hebrewLeap(year - 1))) day++;
        if (day % 7 == 0 || day % 7 == 3 || day % 7 == 5) day++;
        return day;
    }

    private HebrewDate hebrewDate(Calendar c) {
        long local = c.getTimeInMillis() + c.getTimeZone().getOffset(c.getTimeInMillis());
        long fixed = (long)Math.floor(local / 86400000.0) + 719163;
        int year = (int)Math.floor((fixed + 1373428) / 365.2468) + 1;
        while (fixed < hebrewElapsed(year) - 1373428) year--;
        while (fixed >= hebrewElapsed(year + 1) - 1373428) year++;
        int dayOfYear = (int)(fixed - (hebrewElapsed(year) - 1373428));
        int yearLength = (int)(hebrewElapsed(year + 1) - hebrewElapsed(year));
        boolean leap = hebrewLeap(year);
        ArrayList<String> names = new ArrayList<String>();
        ArrayList<Integer> lengths = new ArrayList<Integer>();
        names.add("תשרי"); lengths.add(30);
        names.add("חשוון"); lengths.add(yearLength % 10 == 5 ? 30 : 29);
        names.add("כסלו"); lengths.add(yearLength % 10 == 3 ? 29 : 30);
        names.add("טבת"); lengths.add(29);
        names.add("שבט"); lengths.add(30);
        if (leap) { names.add("אדר א׳"); lengths.add(30); names.add("אדר ב׳"); lengths.add(29); }
        else { names.add("אדר"); lengths.add(29); }
        names.add("ניסן"); lengths.add(30);
        names.add("אייר"); lengths.add(29);
        names.add("סיוון"); lengths.add(30);
        names.add("תמוז"); lengths.add(29);
        names.add("אב"); lengths.add(30);
        names.add("אלול"); lengths.add(29);
        int index = 0;
        while (index < lengths.size() - 1 && dayOfYear >= lengths.get(index)) {
            dayOfYear -= lengths.get(index);
            index++;
        }
        HebrewDate h = new HebrewDate();
        h.day = dayOfYear + 1;
        h.year = year;
        h.month = names.get(index);
        return h;
    }
}