package dev.nithish.wren;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import static dev.nithish.wren.Ui.*;

/** What the user just taught (Teach.result): they check, trim and name it here, and only then is it a routine. */
public class TeachActivity extends Screen {
    private LinearLayout list;
    private EditText name;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Teach.result == null) { // (saved or thrown away; or Wren restarted, and it was only in memory)
            finish();
            return;
        }
        LinearLayout root = column(this);
        root.setBackgroundColor(BG);
        LinearLayout top = row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPaddingRelative(dp(this, 4), dp(this, 4), dp(this, 16), dp(this, 4));
        ImageButton back = iconButton(this, R.drawable.ms_arrow_back, getString(R.string.perms_back));
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(this, 44), dp(this, 44)));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView t = title(this, getString(R.string.teach_check), 18);
        t.setPaddingRelative(dp(this, 6), 0, 0, 0);
        top.addView(t, weight1());
        root.addView(top, full());
        ScrollView sv = new ScrollView(this);
        LinearLayout body = column(this);
        body.setPaddingRelative(dp(this, 20), dp(this, 4), dp(this, 20), dp(this, 32));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        body.addView(text(this, getString(R.string.teach_check_info), 13, MUTED), full());
        String left = left(this, Teach.result.optJSONArray("left"));
        if (left != null) body.addView(text(this, left, 13, ERR), gap(this, 8));
        name = field(R.string.teach_name);
        name.setId(android.R.id.edit); // (keeps what is typed when the phone turns)
        body.addView(name, gap(this, 14));
        list = column(this);
        body.addView(list, gap(this, 6));
        Button drop = dangerButton(this, getString(R.string.teach_discard)), save = button(this, getString(R.string.teach_save), true);
        drop.setOnClickListener(v -> confirmSheet(this, getString(R.string.teach_discard_title), getString(R.string.teach_discard_text),
                getString(R.string.teach_discard), true, true, () -> {
                    Teach.result = null;
                    finish();
                }));
        save.setOnClickListener(v -> save(false));
        body.addView(sheetButtons(this, drop, save), gap(this, 16));
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(BG);
        frame.setFitsSystemWindows(true);
        frame.addView(root);
        setContentView(protect(frame)); // (only the user saves what they taught)
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        render();
    }

    private static JSONArray steps() {
        return Teach.result.optJSONArray("steps");
    }

    /** What wasn't noted, or null. */
    private static String left(Context c, JSONArray left) {
        List<String> apps = new ArrayList<>();
        boolean secret = false;
        for (int i = 0; left != null && i < left.length(); i++) {
            if (TeachSteps.SECRET.equals(left.optString(i))) secret = true;
            else apps.add(left.optString(i));
        }
        String s = secret ? c.getString(R.string.teach_left_secret) : "";
        if (!apps.isEmpty()) s += (s.isEmpty() ? "" : " ") + c.getString(R.string.teach_left_apps, android.text.TextUtils.join(", ", apps));
        return s.isEmpty() ? null : s;
    }

    private void render() {
        list.removeAllViews();
        for (int i = 0; i < steps().length(); i++) {
            final int at = i;
            JSONObject st = steps().optJSONObject(i);
            TextView row = text(this, (i + 1) + ". " + RoutinesActivity.describe(this, st, false), 15, TEXT);
            row.setBackground(outlined(this, CARD, 14, OUTLINE, 1));
            row.setPaddingRelative(dp(this, 14), dp(this, 13), dp(this, 14), dp(this, 13));
            if (i > 0) row.setOnClickListener(v -> step(at)); // (the first says where the routine starts)
            list.addView(row, gap(this, 8));
        }
    }

    /** One step: take it out, or have its text asked for at each run. */
    private void step(int i) {
        JSONObject st = steps().optJSONObject(i);
        if (st == null) return;
        String action = st.optString("action"), blank = Routines.blankOf(st);
        boolean canAsk = blank != null || !st.optString("text").isEmpty() && ("tap".equals(action) || "long_press".equals(action));
        LinearLayout c = column(this);
        c.addView(title(this, RoutinesActivity.describe(this, st, false), 18));
        Dialog[] d = new Dialog[1];
        Button del = dangerButton(this, getString(R.string.teach_remove));
        del.setOnClickListener(v -> change(d[0], () -> TeachSteps.remove(steps(), i)));
        if (!canAsk) d[0] = footerSheet(this, c, sheetButtons(this, del), true);
        else {
            c.addView(text(this, getString(R.string.teach_ask_info), 13, MUTED), gap(this, 6));
            EditText et = field(R.string.teach_ask_hint);
            if (blank != null) et.setText(blank);
            c.addView(et, gap(this, 12));
            Button ask = button(this, getString(blank != null ? R.string.teach_rename : R.string.teach_ask), true);
            ask.setOnClickListener(v -> {
                String n = et.getText().toString().trim();
                if (Routines.blank("{" + n + "}") == null) Toast.makeText(this, R.string.teach_ask_wrong, Toast.LENGTH_LONG).show();
                else change(d[0], () -> TeachSteps.ask(steps(), i, n));
            });
            d[0] = footerSheet(this, c, sheetButtons(this, del, ask), true);
        }
        d[0].show();
    }

    private interface Change {
        void run() throws JSONException;
    }

    private void change(Dialog d, Change c) {
        d.dismiss();
        try {
            c.run();
        } catch (JSONException impossible) { // (the step is there: the page has just drawn it)
            return;
        }
        render();
    }

    private void save(boolean replace) {
        String n = name.getText().toString().trim();
        if (n.isEmpty()) {
            Toast.makeText(this, R.string.teach_name_first, Toast.LENGTH_SHORT).show();
            name.requestFocus();
            return;
        }
        if (!replace && Routines.find(this, n) != null) {
            confirmSheet(this, getString(R.string.teach_replace_title, n), getString(R.string.teach_replace_text),
                    getString(R.string.teach_replace), true, true, () -> save(true));
            return;
        }
        String wrong;
        try {
            wrong = Routines.save(this, n, "", steps(), replace);
        } catch (JSONException e) {
            wrong = e.getMessage();
        }
        if (wrong != null) {
            Toast.makeText(this, wrong, Toast.LENGTH_LONG).show();
            return;
        }
        Teach.result = null;
        Toast.makeText(this, getString(R.string.teach_saved, n), Toast.LENGTH_LONG).show();
        startActivity(new Intent(this, RoutinesActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }

    private EditText field(int hint) {
        EditText et = new EditText(this);
        caret(et);
        et.setHint(hint);
        et.setHintTextColor(MUTED);
        et.setTextColor(TEXT);
        et.setTextSize(15);
        et.setSingleLine(true);
        et.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        et.setPaddingRelative(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));
        et.setBackground(outlined(this, CARD, 12, OUTLINE, 1));
        return et;
    }

    private static LinearLayout.LayoutParams gap(Context c, int top) {
        LinearLayout.LayoutParams p = full();
        p.topMargin = dp(c, top);
        return p;
    }
}
