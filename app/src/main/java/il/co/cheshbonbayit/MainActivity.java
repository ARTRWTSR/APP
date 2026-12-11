package il.co.cheshbonbayit;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.TimeZone;

public class MainActivity extends Activity {
    private static final String PREFS = "home_budget_v2";
    private static final int RESTORE_REQUEST = 501;

    private final ArrayList<Entry> entries = new ArrayList<Entry>();
    private final ArrayList<String> accounts = new ArrayList<String>();
    private final ArrayList<NamedAmount> funds = new ArrayList<NamedAmount>();
    private final ArrayList<Debt> debts = new ArrayList<Debt>();
    private final ArrayList<ShoppingItem> shopping = new ArrayList<ShoppingItem>();
    private final HashMap<String, Double> openingBalances = new HashMap<String, Double>();
    private final HashMap<String, Double> titheExtraByMonth = new HashMap<String, Double>();

    private Calendar monthStart;
    private Calendar selectedDate;
    private String page = "calendar";
    private String listFilter = "all";
    private LinearLayout root;
    private TextView pageTitle;
    private TextView monthTitle;
    private TextView selectedSummary;
    private TableLayout calendarTable;
    private LinearLayout content;
    private boolean dailyMode = false;
    private double legacyExtraTithe = 0;

    private final int bg = Color.rgb(239, 244, 241);
    private final int ink = Color.rgb(31, 54, 46);
    private final int dark = Color.rgb(24, 66, 54);
    private final int green = Color.rgb(31, 132, 91);
    private final int softGreen = Color.rgb(224, 241, 232);
    private final int muted = Color.rgb(111, 132, 122);
    private final int border = Color.rgb(222, 232, 226);
    private final int red = Color.rgb(190, 72, 69);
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
        renderPage();
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private Button button(String value, int background, int foreground) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextSize(11);
        b.setTextColor(foreground);
        b.setAllCaps(false);
        b.setPadding(dp(3), 0, dp(3), 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setBackgroundDrawable(shape(background, 9, 0));
        return b;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams weighted(int height) {
        return new LinearLayout.LayoutParams(0, height, 1);
    }

    private void renderPage() {
        root = column();
        root.setPadding(dp(7), dp(5), dp(7), dp(5));
        root.setBackgroundColor(bg);
        setContentView(root);

        buildHeader();

        content = column();
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, 0, 1);
        cp.topMargin = dp(4);
        cp.bottomMargin = dp(4);
        root.addView(content, cp);

        if ("calendar".equals(page)) renderCalendarPage();
        else if ("transactions".equals(page)) renderTransactionsPage();
        else if ("tithe".equals(page)) renderTithePage();
        else renderManagementPage();

        buildBottomNavigation();
    }

    private void buildHeader() {
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("₪  חשבון הבית", 15, Color.WHITE, true);
        brand.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(30), 1));
        Button quickAdd = button("+ תנועה", green, Color.WHITE);
        header.addView(quickAdd, new LinearLayout.LayoutParams(dp(76), dp(28)));
        quickAdd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addEntry(); }
        });
        header.setPadding(dp(8), dp(3), dp(8), dp(3));
        header.setBackgroundDrawable(shape(dark, 11, 0));
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(36)));

        LinearLayout titleRow = row();
        pageTitle = text(pageName(), 14, dark, true);
        pageTitle.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        titleRow.addView(pageTitle, new LinearLayout.LayoutParams(0, dp(27), 1));
        Button menu = button("⋮", softGreen, dark);
        titleRow.addView(menu, new LinearLayout.LayoutParams(dp(30), dp(25)));
        menu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMore(); }
        });
        root.addView(titleRow, new LinearLayout.LayoutParams(-1, dp(29)));
    }

    private String pageName() {
        if ("transactions".equals(page)) return "תנועות והיסטוריה";
        if ("tithe".equals(page)) return "מעשרות";
        if ("management".equals(page)) return "חשבונות, קופות וקניות";
        return "לוח השנה";
    }

    private void buildBottomNavigation() {
        LinearLayout nav = row();
        nav.setPadding(dp(2), dp(2), dp(2), dp(2));
        nav.setBackgroundDrawable(shape(Color.WHITE, 10, border));
        addNav(nav, "▦\nלוח", "calendar");
        addNav(nav, "₪\nתנועות", "transactions");
        addNav(nav, "10%\nמעשרות", "tithe");
        addNav(nav, "☷\nניהול", "management");
        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(42)));
    }

    private void addNav(LinearLayout nav, String label, final String target) {
        int color = page.equals(target) ? green : muted;
        Button b = button(label, page.equals(target) ? softGreen : Color.WHITE, color);
        b.setTextSize(10);
        nav.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                page = target;
                renderPage();
            }
        });
    }

    private void renderCalendarPage() {
        materializeFixedEntries();

        LinearLayout monthRow = row();
        Button previous = button("‹", softGreen, dark);
        Button next = button("›", softGreen, dark);
        monthRow.addView(previous, new LinearLayout.LayoutParams(dp(38), dp(27)));
        monthTitle = text("", 15, dark, true);
        monthRow.addView(monthTitle, new LinearLayout.LayoutParams(0, dp(27), 1));
        monthRow.addView(next, new LinearLayout.LayoutParams(dp(38), dp(27)));
        content.addView(monthRow);
        previous.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveMonth(-1); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveMonth(1); }
        });

        LinearLayout stats = row();
        stats.addView(statCard("הכנסות", monthIncome(), green), weighted(dp(38)));
        LinearLayout.LayoutParams statP = weighted(dp(38));
        statP.leftMargin = dp(2);
        stats.addView(statCard("הוצאות", monthExpense(), red), statP);
        LinearLayout.LayoutParams statP2 = weighted(dp(38));
        statP2.leftMargin = dp(2);
        stats.addView(statCard("יתרה", monthIncome() - monthExpense(), ink), statP2);
        LinearLayout.LayoutParams statP3 = weighted(dp(38));
        statP3.leftMargin = dp(2);
        stats.addView(statCard("מעשרות נותר", monthTitheRemaining(), monthTitheRemaining() > 0 ? red : green), statP3);
        LinearLayout.LayoutParams statsP = new LinearLayout.LayoutParams(-1, dp(38));
        statsP.topMargin = dp(3);
        content.addView(stats, statsP);

        LinearLayout modeRow = row();
        Button monthMode = button("חודשי", !dailyMode ? dark : Color.WHITE, !dailyMode ? Color.WHITE : muted);
        Button dayMode = button("יומי", dailyMode ? dark : Color.WHITE, dailyMode ? Color.WHITE : muted);
        modeRow.addView(monthMode, new LinearLayout.LayoutParams(0, dp(24), 1));
        LinearLayout.LayoutParams modeP = new LinearLayout.LayoutParams(0, dp(24), 1);
        modeP.leftMargin = dp(3);
        modeRow.addView(dayMode, modeP);
        LinearLayout.LayoutParams modeOuter = new LinearLayout.LayoutParams(-1, dp(24));
        modeOuter.topMargin = dp(3);
        content.addView(modeRow, modeOuter);
        monthMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dailyMode = false; renderPage(); }
        });
        dayMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dailyMode = true; renderPage(); }
        });

        if (!dailyMode) {
            renderHebrewCalendar();
            selectedSummary = text("", 10, ink, true);
            selectedSummary.setBackgroundDrawable(shape(Color.WHITE, 8, border));
            LinearLayout.LayoutParams selectedP = new LinearLayout.LayoutParams(-1, dp(31));
            selectedP.topMargin = dp(4);
            content.addView(selectedSummary, selectedP);
            renderSelectedSummary();
            Button showDay = button("פתח תנועות היום שנבחר", softGreen, dark);
            LinearLayout.LayoutParams showP = new LinearLayout.LayoutParams(-1, dp(26));
            showP.topMargin = dp(3);
            content.addView(showDay, showP);
            showDay.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    dailyMode = true;
                    renderPage();
                }
            });
        } else {
            renderDayPanel();
        }
        setMonthTitle();
    }

    private LinearLayout statCard(String name, double value, int valueColor) {
        LinearLayout card = column();
        card.setGravity(Gravity.CENTER);
        card.setBackgroundDrawable(shape(Color.WHITE, 8, border));
        TextView label = text(name, 9, muted, false);
        TextView amount = text(money(value), 12, valueColor, true);
        card.addView(label);
        card.addView(amount);
        return card;
    }

    private void setMonthTitle() {
        HebrewDate h = hebrewDate(monthStart);
        monthTitle.setText(h.month + "  " + hebrewYearText(h.year));
    }

    private void renderHebrewCalendar() {
        calendarTable = new TableLayout(this);
        calendarTable.setStretchAllColumns(true);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, 0, 1);
        cp.topMargin = dp(3);
        content.addView(calendarTable, cp);

        TableRow headings = new TableRow(this);
        String[] week = {"א׳", "ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "ש׳"};
        for (int i = 0; i < 7; i++) {
            TextView h = text(week[i], 10, muted, true);
            headings.addView(h, new TableRow.LayoutParams(0, dp(19), 1));
        }
        calendarTable.addView(headings, new TableLayout.LayoutParams(-1, dp(19)));

        int length = hebrewMonthLength(monthStart);
        int offset = monthStart.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        int rows = (offset + length + 6) / 7;
        int cell = 0;
        for (int r = 0; r < rows; r++) {
            TableRow tr = new TableRow(this);
            for (int c = 0; c < 7; c++) {
                final int dayIndex = cell - offset + 1;
                TextView day;
                if (dayIndex < 1 || dayIndex > length) {
                    day = text("", 9, muted, false);
                    day.setBackgroundDrawable(shape(bg, 5, 0));
                } else {
                    final Calendar selected = (Calendar)monthStart.clone();
                    selected.add(Calendar.DAY_OF_MONTH, dayIndex - 1);
                    final HebrewDate h = hebrewDate(selected);
                    final boolean isSelected = sameDay(selected, selectedDate);
                    ArrayList<Entry> moves = dayEntries(selected);
                    String suffix = moves.size() > 0 ? "\n•" : "";
                    String caption = gematria(h.day) + "\n" + selected.get(Calendar.DAY_OF_MONTH) + suffix;
                    day = text(caption, 11, isSelected ? Color.WHITE : dayColor(moves), true);
                    day.setLineSpacing(dp(1), 1.0f);
                    day.setBackgroundDrawable(shape(isSelected ? green : Color.WHITE, 6, isSelected ? green : border));
                    day.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            selectedDate = (Calendar)selected.clone();
                            renderPage();
                        }
                    });
                }
                day.setPadding(0, dp(2), 0, dp(2));
                tr.addView(day, new TableRow.LayoutParams(0, -1, 1));
                cell++;
            }
            calendarTable.addView(tr, new TableLayout.LayoutParams(-1, 0, 1));
        }
    }

    private void renderSelectedSummary() {
        HebrewDate h = hebrewDate(selectedDate);
        ArrayList<Entry> list = dayEntries(selectedDate);
        double income = 0, expense = 0;
        for (Entry e : list) {
            if ("income".equals(e.type)) income += e.amount; else expense += e.amount;
        }
        selectedSummary.setText(gematria(h.day) + " " + h.month + "  ·  +" + money(income) + "  /  −" + money(expense));
    }

    private void renderDayPanel() {
        HebrewDate h = hebrewDate(selectedDate);
        LinearLayout selector = row();
        Button prev = button("‹", softGreen, dark);
        Button next = button("›", softGreen, dark);
        Button pick = button("בחירת תאריך", Color.WHITE, dark);
        selector.addView(prev, new LinearLayout.LayoutParams(dp(35), dp(29)));
        selector.addView(pick, new LinearLayout.LayoutParams(0, dp(29), 1));
        selector.addView(next, new LinearLayout.LayoutParams(dp(35), dp(29)));
        content.addView(selector);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectedDate.add(Calendar.DAY_OF_MONTH, -1); renderPage(); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectedDate.add(Calendar.DAY_OF_MONTH, 1); renderPage(); }
        });
        pick.setText(h.day + " " + h.month + " " + hebrewYearText(h.year));
        pick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickDate(); }
        });
        TextView summary = text(daySummary(selectedDate), 11, ink, true);
        summary.setBackgroundDrawable(shape(Color.WHITE, 8, border));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(37));
        sp.topMargin = dp(4);
        content.addView(summary, sp);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        list.setPadding(dp(2), dp(3), dp(2), dp(3));
        ArrayList<Entry> entriesForDay = dayEntries(selectedDate);
        if (entriesForDay.size() == 0) list.addView(empty("אין תנועות בתאריך זה"));
        for (final Entry e : entriesForDay) list.addView(entryRow(e, true));
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void pickDate() {
        DatePickerDialog dialog = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(android.widget.DatePicker view, int year, int month, int day) {
                selectedDate.set(year, month, day, 12, 0, 0);
                monthStart = firstDayOfHebrewMonth(selectedDate);
                renderPage();
            }
        }, selectedDate.get(Calendar.YEAR), selectedDate.get(Calendar.MONTH), selectedDate.get(Calendar.DAY_OF_MONTH));
        dialog.show();
    }

    private String daySummary(Calendar day) {
        ArrayList<Entry> list = dayEntries(day);
        double inc = 0, exp = 0;
        for (Entry e : list) {
            if ("income".equals(e.type)) inc += e.amount; else exp += e.amount;
        }
        HebrewDate h = hebrewDate(day);
        return h.day + " " + h.month + " " + hebrewYearText(h.year) + "   ·   " + money(inc) + " / " + money(exp);
    }

    private void renderTransactionsPage() {
        materializeFixedEntries();
        LinearLayout stats = row();
        stats.addView(statCard("כל ההכנסות", totalIncome(), green), weighted(dp(38)));
        LinearLayout.LayoutParams p = weighted(dp(38)); p.leftMargin = dp(3);
        stats.addView(statCard("כל ההוצאות", totalExpense(), red), p);
        LinearLayout.LayoutParams p2 = weighted(dp(38)); p2.leftMargin = dp(3);
        stats.addView(statCard("תנועות", entries.size(), ink), p2);
        content.addView(stats, new LinearLayout.LayoutParams(-1, dp(38)));

        LinearLayout filters = row();
        addFilter(filters, "הכול", "all");
        addFilter(filters, "הכנסות", "income");
        addFilter(filters, "הוצאות", "expense");
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, dp(26));
        fp.topMargin = dp(4);
        content.addView(filters, fp);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        list.setPadding(dp(2), dp(3), dp(2), dp(3));
        ArrayList<Entry> ordered = new ArrayList<Entry>(entries);
        Collections.sort(ordered, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) { return b.date.compareTo(a.date); }
        });
        int visible = 0;
        for (Entry e : ordered) {
            if (!"all".equals(listFilter) && !listFilter.equals(e.type)) continue;
            list.addView(entryRow(e, false));
            visible++;
        }
        if (visible == 0) list.addView(empty("אין תנועות להצגה. לחץ על + תנועה להוספה."));
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void addFilter(LinearLayout row, String label, final String filter) {
        Button b = button(label, listFilter.equals(filter) ? dark : Color.WHITE,
                listFilter.equals(filter) ? Color.WHITE : muted);
        row.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { listFilter = filter; renderPage(); }
        });
    }

    private View entryRow(final Entry e, boolean compact) {
        LinearLayout item = row();
        item.setPadding(dp(7), dp(compact ? 3 : 5), dp(7), dp(compact ? 3 : 5));
        item.setBackgroundDrawable(shape(Color.WHITE, 8, border));
        TextView name = text(e.name + "\n" + e.date + " · " + e.account + " · " + e.method, compact ? 10 : 11, ink, true);
        name.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        item.addView(name, new LinearLayout.LayoutParams(0, dp(compact ? 38 : 43), 1));
        TextView amount = text(("income".equals(e.type) ? "+" : "−") + money(e.amount),
                compact ? 11 : 12, "income".equals(e.type) ? green : red, true);
        item.addView(amount, new LinearLayout.LayoutParams(dp(74), dp(compact ? 38 : 43)));
        item.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showEntryActions(e); }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(3);
        item.setLayoutParams(p);
        return item;
    }

    private TextView empty(String value) {
        TextView v = text(value, 12, muted, false);
        v.setBackgroundDrawable(shape(Color.WHITE, 8, border));
        v.setPadding(dp(8), dp(12), dp(8), dp(12));
        return v;
    }

    private void showEntryActions(final Entry e) {
        final String[] opts = {"פרטי התנועה", "מחיקת התנועה"};
        new AlertDialog.Builder(this).setTitle(e.name).setItems(opts, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface dialog, int which) {
                if (which == 0) {
                    new AlertDialog.Builder(MainActivity.this)
                        .setTitle(e.name)
                        .setMessage((e.type.equals("income") ? "הכנסה" : "הוצאה") + "\nסכום: " + money(e.amount) +
                                "\nתאריך: " + e.date + "\nחשבון: " + e.account + "\nאמצעי: " + e.method +
                                "\nמעושר: " + (e.tithed ? "כן" : "לא") + "\nקבוע: " + (e.fixed ? "כן" : "לא") +
                                "\nהערות: " + e.note)
                        .setPositiveButton("סגירה", null).show();
                } else {
                    new AlertDialog.Builder(MainActivity.this).setMessage("למחוק את התנועה?")
                        .setPositiveButton("מחיקה", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                entries.remove(e); saveData(); renderPage();
                            }
                        }).setNegativeButton("ביטול", null).show();
                }
            }
        }).show();
    }

    private void renderTithePage() {
        materializeFixedEntries();
        double due = 0, paid = 0;
        ArrayList<Entry> month = monthEntries(monthStart);
        for (Entry e : month) {
            if ("income".equals(e.type)) {
                due += e.amount * 0.10;
                if (e.tithed) paid += e.amount * 0.10;
            }
        }
        String key = monthKey(monthStart);
        paid += titheExtraByMonth.containsKey(key) ? titheExtraByMonth.get(key) : 0;
        if (legacyExtraTithe > 0) paid += legacyExtraTithe;
        final double remaining = Math.max(0, due - paid);

        LinearLayout monthRow = row();
        Button prev = button("‹", softGreen, dark);
        Button next = button("›", softGreen, dark);
        TextView title = text(hebrewDate(monthStart).month + " " + hebrewYearText(hebrewDate(monthStart).year), 14, dark, true);
        monthRow.addView(prev, new LinearLayout.LayoutParams(dp(38), dp(27)));
        monthRow.addView(title, new LinearLayout.LayoutParams(0, dp(27), 1));
        monthRow.addView(next, new LinearLayout.LayoutParams(dp(38), dp(27)));
        content.addView(monthRow);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveMonth(-1); page = "tithe"; renderPage(); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveMonth(1); page = "tithe"; renderPage(); }
        });

        LinearLayout info = column();
        info.setPadding(dp(10), dp(10), dp(10), dp(10));
        info.setBackgroundDrawable(shape(Color.WHITE, 12, border));
        TextView headline = text("מעשרות – 10% מההכנסות", 15, dark, true);
        info.addView(headline);
        info.addView(text("יעד מעשרות לחודש", 10, muted, false));
        info.addView(text(money(due), 24, green, true));
        LinearLayout amounts = row();
        amounts.addView(statCard("כבר הופרש", paid, green), weighted(dp(48)));
        LinearLayout.LayoutParams rp = weighted(dp(48)); rp.leftMargin = dp(4);
        amounts.addView(statCard("נותר להפרשה", remaining, remaining > 0 ? red : green), rp);
        info.addView(amounts);
        TextView note = text("סימון הכנסה כמעושרת מחשב אוטומטית 10% ממנה. אפשר להוסיף גם הפרשה נפרדת.", 10, muted, false);
        note.setPadding(dp(2), dp(6), dp(2), dp(4));
        info.addView(note);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = dp(5);
        content.addView(info, ip);

        Button addPayment = button("＋ רישום הפרשה נוספת", dark, Color.WHITE);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(34));
        bp.topMargin = dp(6);
        content.addView(addPayment, bp);
        addPayment.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addExtraTithe(); }
        });

        TextView incomes = text("הכנסות החודש ומצב המעשרות", 12, dark, true);
        incomes.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, dp(26));
        tp.topMargin = dp(5);
        content.addView(incomes, tp);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        for (Entry e : month) {
            if ("income".equals(e.type)) {
                String value = e.name + " · " + money(e.amount) + "\nמעשרות: " + (e.tithed ? "סומן כהופרש" : "טרם סומן");
                TextView v = text(value, 10, e.tithed ? green : ink, true);
                v.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                v.setPadding(dp(7), dp(5), dp(7), dp(5));
                v.setBackgroundDrawable(shape(Color.WHITE, 8, border));
                LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, dp(38));
                vp.bottomMargin = dp(3);
                list.addView(v, vp);
            }
        }
        if (list.getChildCount() == 0) list.addView(empty("אין הכנסות רשומות בחודש זה."));
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void renderManagementPage() {
        TextView intro = text("כל כלי הניהול במקום אחד", 12, muted, true);
        intro.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        content.addView(intro, new LinearLayout.LayoutParams(-1, dp(25)));

        addManagementRow("חשבונות בנק ומזומן", "קופות וחסכונות", new Runnable() {
            @Override public void run() { showAccounts(); }
        }, new Runnable() {
            @Override public void run() { showFunds(); }
        });
        addManagementRow("חובות וזכויות", "רשימת קניות מרוכזת", new Runnable() {
            @Override public void run() { showDebts(); }
        }, new Runnable() {
            @Override public void run() { showShopping(); }
        });
        addManagementRow("גיבוי ושחזור", "ייצוא תנועות CSV", new Runnable() {
            @Override public void run() { backup(); }
        }, new Runnable() {
            @Override public void run() { exportCsv(); }
        });
        addManagementRow("תנועות קבועות", "דוח כללי", new Runnable() {
            @Override public void run() { showRecurring(); }
        }, new Runnable() {
            @Override public void run() { showReport(); }
        });
        TextView info = text("הנתונים נשמרים במכשיר. מומלץ לבצע גיבוי קבוע לקובץ.", 10, muted, false);
        info.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams infop = new LinearLayout.LayoutParams(-1, dp(29));
        infop.topMargin = dp(5);
        content.addView(info, infop);
    }

    private void addManagementRow(String left, String right, final Runnable leftAction, final Runnable rightAction) {
        LinearLayout r = row();
        Button a = button(left, Color.WHITE, dark);
        Button b = button(right, Color.WHITE, dark);
        r.addView(a, new LinearLayout.LayoutParams(0, dp(47), 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(47), 1);
        p.leftMargin = dp(4);
        r.addView(b, p);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(47));
        rp.bottomMargin = dp(5);
        content.addView(r, rp);
        a.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { leftAction.run(); }
        });
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { rightAction.run(); }
        });
    }

    private void addEntry() {
        final EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("שם ההכנסה / ההוצאה");
        final EditText amount = new EditText(this);
        amount.setSingleLine(true);
        amount.setHint("סכום בש״ח");
        amount.setInputType(8194);
        final Spinner type = new Spinner(this);
        type.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[] {"הוצאה", "הכנסה"}));
        final Spinner account = new Spinner(this);
        account.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, accounts));
        final Spinner method = new Spinner(this);
        method.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[] {"מזומן", "אשראי", "העברה בנקאית", "צ׳ק", "הוראת קבע", "אחר"}));
        final CheckBox tithe = new CheckBox(this);
        tithe.setText("סומן כמעושר (בהכנסה)");
        final CheckBox fixed = new CheckBox(this);
        fixed.setText("תנועה קבועה – בכל חודש");
        final EditText note = new EditText(this);
        note.setSingleLine(true);
        note.setHint("הערות (לא חובה)");
        final Button dateButton = button("", softGreen, dark);
        final Calendar entryDate = (Calendar)selectedDate.clone();
        dateButton.setText("תאריך: " + isoDate(entryDate) + "  ✎");
        dateButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                DatePickerDialog picker = new DatePickerDialog(MainActivity.this,
                    new DatePickerDialog.OnDateSetListener() {
                        @Override public void onDateSet(android.widget.DatePicker view, int y, int m, int d) {
                            entryDate.set(y, m, d, 12, 0, 0);
                            dateButton.setText("תאריך: " + isoDate(entryDate) + "  ✎");
                        }
                    }, entryDate.get(Calendar.YEAR), entryDate.get(Calendar.MONTH), entryDate.get(Calendar.DAY_OF_MONTH));
                picker.show();
            }
        });

        LinearLayout form = column();
        form.setPadding(dp(5), dp(2), dp(5), dp(2));
        addField(form, "סוג", type);
        addField(form, "תיאור", name);
        addField(form, "סכום", amount);
        addField(form, "תאריך", dateButton);
        addField(form, "חשבון", account);
        addField(form, "אמצעי תשלום", method);
        form.addView(tithe);
        form.addView(fixed);
        addField(form, "הערות", note);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        new AlertDialog.Builder(this).setTitle("הוספת תנועה").setView(scroll)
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
                    e.date = isoDate(entryDate);
                    e.account = String.valueOf(account.getSelectedItem());
                    e.method = String.valueOf(method.getSelectedItem());
                    e.tithed = "income".equals(e.type) && tithe.isChecked();
                    e.fixed = fixed.isChecked();
                    e.note = note.getText().toString();
                    entries.add(e);
                    selectedDate = (Calendar)entryDate.clone();
                    monthStart = firstDayOfHebrewMonth(entryDate);
                    saveData();
                    renderPage();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void addField(LinearLayout form, String caption, View field) {
        TextView l = text(caption, 11, muted, true);
        l.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        form.addView(l, new LinearLayout.LayoutParams(-1, dp(19)));
        form.addView(field, new LinearLayout.LayoutParams(-1, dp(38)));
    }

    private void addExtraTithe() {
        final EditText amount = new EditText(this);
        amount.setSingleLine(true);
        amount.setHint("סכום שהופרש בש״ח");
        amount.setInputType(8194);
        new AlertDialog.Builder(this).setTitle("רישום הפרשה נוספת").setView(amount)
            .setPositiveButton("שמירה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    double value = parseAmount(amount.getText().toString());
                    if (value <= 0) { toast("נא להזין סכום תקין"); return; }
                    String key = monthKey(monthStart);
                    double old = titheExtraByMonth.containsKey(key) ? titheExtraByMonth.get(key) : 0;
                    titheExtraByMonth.put(key, old + value);
                    saveData();
                    renderPage();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void showAccounts() {
        StringBuilder summary = new StringBuilder();
        for (String a : accounts) {
            double balance = openingBalances.containsKey(a) ? openingBalances.get(a) : 0;
            for (Entry e : entries) if (a.equals(e.account)) balance += "income".equals(e.type) ? e.amount : -e.amount;
            summary.append(a).append(": ").append(money(balance)).append("\n");
        }
        final String[] actions = {"הוספת חשבון", "עדכון יתרת פתיחה"};
        new AlertDialog.Builder(this).setTitle("חשבונות בנק, מזומן ואשראי")
            .setMessage(summary.toString())
            .setPositiveButton("סגירה", null)
            .setNeutralButton("הוספה / עדכון", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { showAccountEditor(); }
            }).show();
    }

    private void showAccountEditor() {
        final EditText name = new EditText(this);
        name.setHint("שם החשבון");
        final EditText balance = new EditText(this);
        balance.setHint("יתרת פתיחה בש״ח");
        balance.setInputType(8194);
        LinearLayout form = column();
        addField(form, "שם חשבון", name);
        addField(form, "יתרת פתיחה", balance);
        new AlertDialog.Builder(this).setTitle("הוספה או עדכון חשבון").setView(form)
            .setPositiveButton("שמירה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) { toast("נא להזין שם חשבון"); return; }
                    if (!accounts.contains(n)) accounts.add(n);
                    openingBalances.put(n, parseAmount(balance.getText().toString()));
                    saveData();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void showFunds() {
        StringBuilder b = new StringBuilder();
        for (NamedAmount f : funds) b.append(f.name).append("  ").append(money(f.amount)).append("\n");
        new AlertDialog.Builder(this).setTitle("קופות וחסכונות")
            .setMessage(b.length() == 0 ? "אין קופות שמורות עדיין." : b.toString())
            .setPositiveButton("סגירה", null)
            .setNeutralButton("קופה חדשה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { addNamedAmount(false); }
            }).show();
    }

    private void showDebts() {
        StringBuilder b = new StringBuilder();
        for (Debt d : debts) b.append(d.done ? "✓ " : "• ").append(d.name).append("  ").append(money(d.amount)).append("\n");
        new AlertDialog.Builder(this).setTitle("חובות וזכויות")
            .setMessage(b.length() == 0 ? "אין חובות רשומים." : b.toString())
            .setPositiveButton("סגירה", null)
            .setNeutralButton("הוספת חוב", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { addDebt(); }
            }).show();
    }

    private void addNamedAmount(final boolean isDebt) {
        final EditText name = new EditText(this);
        name.setHint(isDebt ? "שם החוב / למי" : "שם הקופה");
        final EditText amount = new EditText(this);
        amount.setHint("סכום בש״ח");
        amount.setInputType(8194);
        final EditText note = new EditText(this);
        note.setHint("הערות");
        LinearLayout form = column();
        addField(form, "תיאור", name);
        addField(form, "סכום", amount);
        addField(form, "הערות", note);
        new AlertDialog.Builder(this).setTitle(isDebt ? "הוספת חוב" : "קופה חדשה").setView(form)
            .setPositiveButton("שמירה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) { toast("נא להזין תיאור"); return; }
                    if (isDebt) {
                        Debt debt = new Debt();
                        debt.name = n; debt.amount = parseAmount(amount.getText().toString());
                        debt.note = note.getText().toString(); debts.add(debt);
                    } else {
                        NamedAmount f = new NamedAmount();
                        f.name = n; f.amount = parseAmount(amount.getText().toString());
                        funds.add(f);
                    }
                    saveData();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void addDebt() { addNamedAmount(true); }

    private void showShopping() {
        StringBuilder b = new StringBuilder();
        double total = 0;
        for (ShoppingItem x : shopping) {
            b.append(x.done ? "✓ " : "□ ").append(x.name);
            if (x.quantity.length() > 0) b.append(" · ").append(x.quantity);
            if (x.price > 0) { b.append(" · ").append(money(x.price)); if (!x.done) total += x.price; }
            b.append("\n");
        }
        b.append("\nסכום משוער לפריטים שטרם סומנו: ").append(money(total));
        final String[] actions = {"הוספת פריט", "סימון / ביטול סימון פריט", "מחיקת כל הקניות"};
        new AlertDialog.Builder(this).setTitle("קניות מרוכזות").setMessage(b.toString())
            .setPositiveButton("סגירה", null)
            .setNeutralButton("הוספת פריט", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { addShoppingItem(); }
            })
            .setNegativeButton("סימון פריט", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { toggleShoppingItem(); }
            }).show();
    }

    private void addShoppingItem() {
        final EditText name = new EditText(this); name.setHint("שם הפריט");
        final EditText qty = new EditText(this); qty.setHint("כמות / משקל");
        final EditText price = new EditText(this); price.setHint("מחיר משוער"); price.setInputType(8194);
        LinearLayout form = column();
        addField(form, "פריט", name);
        addField(form, "כמות", qty);
        addField(form, "מחיר משוער", price);
        new AlertDialog.Builder(this).setTitle("הוספת פריט לקניות").setView(form)
            .setPositiveButton("שמירה", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) { toast("נא להזין שם פריט"); return; }
                    ShoppingItem x = new ShoppingItem();
                    x.name = n; x.quantity = qty.getText().toString();
                    x.price = parseAmount(price.getText().toString());
                    shopping.add(x); saveData();
                }
            }).setNegativeButton("ביטול", null).show();
    }

    private void toggleShoppingItem() {
        if (shopping.size() == 0) { toast("הרשימה ריקה"); return; }
        String[] labels = new String[shopping.size()];
        for (int i = 0; i < shopping.size(); i++) labels[i] = (shopping.get(i).done ? "✓ " : "□ ") + shopping.get(i).name;
        new AlertDialog.Builder(this).setTitle("בחר פריט לשינוי מצב").setItems(labels, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                shopping.get(which).done = !shopping.get(which).done;
                saveData(); showShopping();
            }
        }).show();
    }

    private void showRecurring() {
        StringBuilder b = new StringBuilder();
        for (Entry e : entries) if (e.fixed && (e.sourceId == null || e.sourceId.length() == 0))
            b.append(e.name).append(" · ").append(money(e.amount)).append(" · ").append(e.type.equals("income") ? "הכנסה" : "הוצאה").append("\n");
        new AlertDialog.Builder(this).setTitle("תנועות קבועות")
            .setMessage(b.length() == 0 ? "אין תנועות קבועות. בזמן הוספת תנועה אפשר לסמן 'תנועה קבועה'." : b.toString())
            .setPositiveButton("סגירה", null).show();
    }

    private void showReport() {
        double income = totalIncome(), expense = totalExpense();
        new AlertDialog.Builder(this).setTitle("דוח כללי")
            .setMessage("כלל הכנסות: " + money(income) + "\nכלל הוצאות: " + money(expense) +
                    "\nיתרה כוללת: " + money(income - expense) + "\nמספר תנועות: " + entries.size() +
                    "\nמספר חשבונות: " + accounts.size() + "\nקופות: " + funds.size() + "\nחובות: " + debts.size())
            .setPositiveButton("סגירה", null).show();
    }

    private void backup() {
        try {
            File folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!folder.exists() && !folder.mkdirs()) throw new Exception("לא ניתן ליצור תיקיית הורדות");
            File file = new File(folder, "cheshbon-bayit-backup.json");
            FileOutputStream out = new FileOutputStream(file);
            out.write(exportJson().toString(2).getBytes("UTF-8"));
            out.close();
            toast("הגיבוי נשמר בתיקיית Downloads בשם cheshbon-bayit-backup.json");
        } catch (Exception e) {
            toast("שגיאה בשמירת הגיבוי: " + e.getMessage());
        }
    }

    private void restore() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
            startActivityForResult(Intent.createChooser(intent, "בחירת קובץ גיבוי JSON"), RESTORE_REQUEST);
        } catch (Exception e) { toast("לא ניתן לפתוח בורר קבצים"); }
    }

    private void exportCsv() {
        try {
            File folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!folder.exists() && !folder.mkdirs()) throw new Exception("לא ניתן ליצור תיקיית הורדות");
            File file = new File(folder, "cheshbon-bayit-transactions.csv");
            FileOutputStream out = new FileOutputStream(file);
            StringBuilder csv = new StringBuilder("\uFEFFתאריך,סוג,תיאור,סכום,חשבון,אמצעי תשלום,מעושר,קבוע,הערות\r\n");
            for (Entry e : entries) {
                csv.append(csvCell(e.date)).append(',')
                    .append(csvCell(e.type.equals("income") ? "הכנסה" : "הוצאה")).append(',')
                    .append(csvCell(e.name)).append(',')
                    .append(e.amount).append(',')
                    .append(csvCell(e.account)).append(',')
                    .append(csvCell(e.method)).append(',')
                    .append(csvCell(e.tithed ? "כן" : "לא")).append(',')
                    .append(csvCell(e.fixed ? "כן" : "לא")).append(',')
                    .append(csvCell(e.note)).append("\r\n");
            }
            out.write(csv.toString().getBytes("UTF-8"));
            out.close();
            toast("קובץ CSV נשמר בתיקיית Downloads");
        } catch (Exception e) { toast("שגיאה בייצוא CSV: " + e.getMessage()); }
    }

    private String csvCell(String value) {
        if (value == null) value = "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != RESTORE_REQUEST || resultCode != RESULT_OK || data == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(data.getData());
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder value = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) value.append(line);
            reader.close();
            JSONObject obj = new JSONObject(value.toString());
            importJson(obj);
            saveData();
            renderPage();
            toast("הגיבוי שוחזר בהצלחה");
        } catch (Exception e) { toast("קובץ הגיבוי אינו תקין"); }
    }

    private void showMore() {
        final String[] actions = {"הוספת תנועה", "חשבונות ויתרות", "קופות וחסכונות", "חובות", "קניות מרוכזות", "מעשרות", "גיבוי", "שחזור", "ייצוא CSV"};
        new AlertDialog.Builder(this).setTitle("קיצורי דרך").setItems(actions, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                if (which == 0) addEntry();
                else if (which == 1) showAccounts();
                else if (which == 2) showFunds();
                else if (which == 3) showDebts();
                else if (which == 4) showShopping();
                else if (which == 5) { page = "tithe"; renderPage(); }
                else if (which == 6) backup();
                else if (which == 7) restore();
                else exportCsv();
            }
        }).show();
    }

    private void moveMonth(int amount) {
        Calendar target = (Calendar)monthStart.clone();
        if (amount > 0) target.add(Calendar.DAY_OF_MONTH, hebrewMonthLength(monthStart) + 1);
        else target.add(Calendar.DAY_OF_MONTH, -1);
        monthStart = firstDayOfHebrewMonth(target);
        selectedDate = (Calendar)monthStart.clone();
        renderPage();
    }

    private double monthIncome() {
        double s = 0;
        for (Entry e : monthEntries(monthStart)) if ("income".equals(e.type)) s += e.amount;
        return s;
    }

    private double monthExpense() {
        double s = 0;
        for (Entry e : monthEntries(monthStart)) if ("expense".equals(e.type)) s += e.amount;
        return s;
    }

    private double monthTitheRemaining() {
        double due = 0;
        double paid = 0;
        for (Entry e : monthEntries(monthStart)) {
            if ("income".equals(e.type)) {
                due += e.amount * 0.10;
                if (e.tithed) paid += e.amount * 0.10;
            }
        }
        String key = monthKey(monthStart);
        if (titheExtraByMonth.containsKey(key)) paid += titheExtraByMonth.get(key);
        paid += legacyExtraTithe;
        return Math.max(0, due - paid);
    }

    private double totalIncome() {
        double s = 0;
        for (Entry e : entries) if ("income".equals(e.type)) s += e.amount;
        return s;
    }

    private double totalExpense() {
        double s = 0;
        for (Entry e : entries) if ("expense".equals(e.type)) s += e.amount;
        return s;
    }

    private ArrayList<Entry> monthEntries(Calendar reference) {
        HebrewDate target = hebrewDate(reference);
        ArrayList<Entry> result = new ArrayList<Entry>();
        for (Entry e : entries) {
            HebrewDate h = hebrewDate(parseDate(e.date));
            if (h.year == target.year && h.month.equals(target.month)) result.add(e);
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

    private int dayColor(ArrayList<Entry> list) {
        boolean income = false, expense = false;
        for (Entry e : list) {
            if ("income".equals(e.type)) income = true; else expense = true;
        }
        if (income && expense) return Color.rgb(177, 125, 30);
        if (income) return green;
        if (expense) return red;
        return ink;
    }

    private void materializeFixedEntries() {
        HebrewDate current = hebrewDate(monthStart);
        ArrayList<Entry> templates = new ArrayList<Entry>();
        for (Entry e : entries) if (e.fixed && (e.sourceId == null || e.sourceId.length() == 0)) templates.add(e);
        boolean changed = false;
        for (Entry template : templates) {
            HebrewDate source = hebrewDate(parseDate(template.date));
            if (source.year == current.year && source.month.equals(current.month)) continue;
            boolean exists = false;
            for (Entry e : entries) {
                if (template.id.equals(e.sourceId)) {
                    HebrewDate dest = hebrewDate(parseDate(e.date));
                    if (dest.year == current.year && dest.month.equals(current.month)) { exists = true; break; }
                }
            }
            if (!exists) {
                Calendar date = (Calendar)monthStart.clone();
                date.add(Calendar.DAY_OF_MONTH, Math.min(source.day, hebrewMonthLength(monthStart)) - 1);
                Entry copy = new Entry();
                copy.id = template.id + "-" + current.year + "-" + current.month;
                copy.sourceId = template.id;
                copy.type = template.type; copy.name = template.name; copy.amount = template.amount;
                copy.date = isoDate(date); copy.account = template.account; copy.method = template.method;
                copy.tithed = template.tithed; copy.note = template.note;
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
        String method = "מזומן";
        String note = "";
        String sourceId = "";
        double amount = 0;
        boolean tithed = false;
        boolean fixed = false;
    }
    private static class NamedAmount { String name = ""; double amount = 0; }
    private static class Debt { String name = ""; String note = ""; double amount = 0; boolean done = false; }
    private static class ShoppingItem { String name = ""; String quantity = ""; double price = 0; boolean done = false; }
    private static class HebrewDate { int day; int year; String month; }

    private JSONObject exportJson() throws Exception {
        JSONObject root = new JSONObject();
        JSONArray a = new JSONArray();
        for (Entry e : entries) {
            JSONObject x = new JSONObject();
            x.put("id", e.id); x.put("type", e.type); x.put("name", e.name); x.put("amount", e.amount);
            x.put("date", e.date); x.put("account", e.account); x.put("method", e.method);
            x.put("tithed", e.tithed); x.put("fixed", e.fixed); x.put("note", e.note); x.put("source", e.sourceId);
            a.put(x);
        }
        root.put("entries", a);
        JSONArray ac = new JSONArray();
        for (String n : accounts) {
            JSONObject x = new JSONObject();
            x.put("name", n); x.put("balance", openingBalances.containsKey(n) ? openingBalances.get(n) : 0);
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
            JSONObject x = new JSONObject(); x.put("name", d.name); x.put("amount", d.amount); x.put("note", d.note); x.put("done", d.done); da.put(x);
        }
        root.put("debts", da);
        JSONArray sa = new JSONArray();
        for (ShoppingItem s : shopping) {
            JSONObject x = new JSONObject(); x.put("name", s.name); x.put("quantity", s.quantity);
            x.put("price", s.price); x.put("done", s.done); sa.put(x);
        }
        root.put("shopping", sa);
        JSONObject tithe = new JSONObject();
        for (String key : titheExtraByMonth.keySet()) tithe.put(key, titheExtraByMonth.get(key));
        root.put("titheExtraByMonth", tithe);
        root.put("legacyExtraTithe", legacyExtraTithe);
        return root;
    }

    private void importJson(JSONObject root) throws Exception {
        entries.clear(); accounts.clear(); funds.clear(); debts.clear(); shopping.clear();
        openingBalances.clear(); titheExtraByMonth.clear();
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
            e.method = x.optString("method", "מזומן");
            e.tithed = x.optBoolean("tithed", false);
            e.fixed = x.optBoolean("fixed", false);
            e.note = x.optString("note", "");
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
            Debt d = new Debt(); d.name = x.optString("name", ""); d.amount = x.optDouble("amount", 0);
            d.note = x.optString("note", ""); d.done = x.optBoolean("done", false); debts.add(d);
        }
        JSONArray sa = root.optJSONArray("shopping");
        if (sa != null) for (int i = 0; i < sa.length(); i++) {
            JSONObject x = sa.getJSONObject(i);
            ShoppingItem s = new ShoppingItem(); s.name = x.optString("name", "");
            s.quantity = x.optString("quantity", ""); s.price = x.optDouble("price", 0);
            s.done = x.optBoolean("done", false); shopping.add(s);
        }
        JSONObject tithe = root.optJSONObject("titheExtraByMonth");
        if (tithe != null) {
            java.util.Iterator<String> it = tithe.keys();
            while (it.hasNext()) { String k = it.next(); titheExtraByMonth.put(k, tithe.optDouble(k, 0)); }
        }
        legacyExtraTithe = root.optDouble("legacyExtraTithe", root.optDouble("extraTithe", 0));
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
        } catch (Exception e) { toast("שגיאה בשמירת הנתונים"); }
    }

    private boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private String money(double n) { return "₪" + fmt.format(n); }
    private double parseAmount(String s) {
        try { return Double.parseDouble(s.replace(",", "").trim()); }
        catch (Exception e) { return 0; }
    }
    private void toast(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }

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
        start.set(Calendar.HOUR_OF_DAY, 12); start.set(Calendar.MINUTE, 0); start.set(Calendar.SECOND, 0); start.set(Calendar.MILLISECOND, 0);
        return start;
    }

    private int hebrewMonthLength(Calendar start) {
        HebrewDate first = hebrewDate(start);
        Calendar c = (Calendar)start.clone();
        int length = 0;
        do {
            length++;
            c.add(Calendar.DAY_OF_MONTH, 1);
            HebrewDate next = hebrewDate(c);
            if (next.year != first.year || !next.month.equals(first.month)) break;
        } while (length < 30);
        return length;
    }

    private boolean hebrewLeap(int year) { return ((7 * year + 1) % 19) < 7; }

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

    private HebrewDate hebrewDate(Calendar date) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        long fixed = (long)Math.floor(utc.getTimeInMillis() / 86400000.0) + 719163L;
        int year = (int)Math.floor((fixed + 1373428L) / 365.2468) + 1;
        while (fixed < hebrewElapsed(year) - 1373428L) year--;
        while (fixed >= hebrewElapsed(year + 1) - 1373428L) year++;
        int dayOfYear = (int)(fixed - (hebrewElapsed(year) - 1373428L));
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
        HebrewDate result = new HebrewDate();
        result.day = dayOfYear + 1;
        result.year = year;
        result.month = names.get(index);
        return result;
    }

    private String hebrewYearText(int year) {
        return gematria(year % 1000);
    }

    private String gematria(int number) {
        if (number <= 0) return "";
        String[] letters = {"ת","ש","ר","ק","צ","פ","ע","ס","נ","מ","ל","כ","י","ט","ח","ז","ו","ה","ד","ג","ב","א"};
        int[] values = {400,300,200,100,90,80,70,60,50,40,30,20,10,9,8,7,6,5,4,3,2,1};
        StringBuilder out = new StringBuilder();
        if (number == 15) return "ט״ו";
        if (number == 16) return "ט״ז";
        for (int i = 0; i < values.length; i++) {
            while (number >= values[i]) {
                out.append(letters[i]);
                number -= values[i];
            }
        }
        if (out.length() == 1) return out.toString() + "׳";
        if (out.length() > 1) out.insert(out.length() - 1, "״");
        return out.toString();
    }

    private String monthKey(Calendar date) {
        HebrewDate h = hebrewDate(date);
        return h.year + "-" + h.month;
    }
}