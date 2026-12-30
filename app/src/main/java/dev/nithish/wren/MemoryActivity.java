package dev.nithish.wren;

import android.app.Dialog;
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

import java.util.List;

import static dev.nithish.wren.Ui.*;

/** Settings → Memory: the notes every chat's agent gets (see Memory), to add, change, delete and switch off. */
public class MemoryActivity extends Screen {
    private LinearLayout body;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = column(this);
        root.setBackgroundColor(BG);
        LinearLayout top = row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPaddingRelative(dp(this, 4), dp(this, 4), dp(this, 16), dp(this, 4));
        ImageButton back = iconButton(this, R.drawable.ms_arrow_back, getString(R.string.perms_back));
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(this, 44), dp(this, 44)));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView t = title(this, getString(R.string.memory_title), 18);
        t.setPaddingRelative(dp(this, 6), 0, 0, 0);
        top.addView(t, weight1());
        root.addView(top, full());
        ScrollView sv = new ScrollView(this);
        body = column(this);
        body.setPaddingRelative(dp(this, 20), dp(this, 4), dp(this, 20), dp(this, 32));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(BG);
        frame.setFitsSystemWindows(true);
        frame.addView(root);
        setContentView(protect(frame)); // (no agent writes here: it has the card)
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        body.addView(text(this, getString(R.string.memory_intro), 13, MUTED), full());
        LinearLayout sw = switchRow(this, getString(R.string.memory_switch), getString(R.string.memory_switch_info),
                Memory.on(this), on -> Memory.setOn(this, on));
        sw.setBackground(outlined(this, CARD, 16, OUTLINE, 1));
        body.addView(sw, gap(14));
        List<MemoryRules.Note> notes = Memory.all(this);
        Button add = button(this, getString(R.string.memory_add), true);
        add.setOnClickListener(v -> edit(null));
        body.addView(add, gap(14));
        if (notes.isEmpty()) {
            body.addView(text(this, getString(R.string.memory_none), 15, TEXT), gap(18));
            return;
        }
        int used = 0;
        for (int i = notes.size() - 1; i >= 0; i--) { // the newest first
            MemoryRules.Note n = notes.get(i);
            used += n.text.length();
            LinearLayout card = column(this);
            card.setBackground(outlined(this, CARD, 16, OUTLINE, 1));
            card.setPaddingRelative(dp(this, 14), dp(this, 12), dp(this, 14), dp(this, 12));
            card.addView(text(this, n.text, 15, TEXT), full());
            card.setOnClickListener(v -> edit(n));
            body.addView(card, gap(i == notes.size() - 1 ? 14 : 8));
        }
        body.addView(text(this, getString(R.string.memory_used, used, MemoryRules.ALL), 13, MUTED), gap(14));
        Button clear = dangerButton(this, getString(R.string.memory_clear));
        clear.setOnClickListener(v -> confirmSheet(this, getString(R.string.memory_clear_title), getString(R.string.memory_clear_text),
                getString(R.string.memory_delete), true, true, () -> {
                    Memory.forgetAll(this);
                    render();
                }));
        body.addView(clear, gap(14));
    }

    /** The sheet to write a note, or to change or delete one. */
    private void edit(MemoryRules.Note old) {
        LinearLayout c = column(this);
        c.addView(title(this, getString(old == null ? R.string.memory_add : R.string.memory_edit), 18));
        EditText et = new EditText(this);
        caret(et);
        et.setHint(R.string.memory_hint);
        et.setHintTextColor(MUTED);
        et.setTextColor(TEXT);
        et.setTextSize(15);
        et.setPaddingRelative(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));
        et.setBackground(outlined(this, BG, 12, OUTLINE, 1));
        if (old != null) {
            et.setText(old.text);
            et.setSelection(old.text.length());
        }
        c.addView(et, gap(12));
        Dialog[] d = new Dialog[1];
        Button save = button(this, getString(R.string.memory_save), true);
        save.setOnClickListener(v -> {
            String said = said(Memory.put(this, et.getText().toString(), old == null ? 0 : old.id));
            if (said != null) {
                Toast.makeText(this, said, Toast.LENGTH_LONG).show();
                return;
            }
            d[0].dismiss();
            render();
        });
        if (old == null) d[0] = footerSheet(this, c, sheetButtons(this, save), true);
        else {
            Button del = dangerButton(this, getString(R.string.memory_delete));
            del.setOnClickListener(v -> {
                Memory.forget(this, old.id);
                d[0].dismiss();
                render();
            });
            d[0] = footerSheet(this, c, sheetButtons(this, del, save), true);
        }
        if (d[0].getWindow() != null) d[0].getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        et.requestFocus();
        d[0].show();
    }

    private String said(MemoryRules.Wrong w) {
        if (w == null) return null;
        switch (w) {
            case LONG: return getString(R.string.memory_wrong_long, MemoryRules.NOTE);
            case FULL: return getString(R.string.memory_wrong_full);
            case SECRET: return getString(R.string.memory_wrong_secret);
            case TWICE: return getString(R.string.memory_wrong_twice);
            default: return getString(R.string.memory_wrong_empty);
        }
    }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams p = full();
        p.topMargin = dp(this, top);
        return p;
    }
}
