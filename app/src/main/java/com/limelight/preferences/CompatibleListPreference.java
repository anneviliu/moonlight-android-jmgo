package com.limelight.preferences;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.preference.ListPreference;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * A drop-in replacement for {@link android.preference.ListPreference} that shows
 * its choices as a list of plain, hand-built {@link TextView} rows inside a
 * {@link AlertDialog} instead of relying on the framework's {@code DialogPreference}
 * layout or the AlertDialog single-choice adapter.
 *
 * Some heavily-customized Android ROMs (e.g. JmGo / 坚果 projectors) fail to
 * render both the framework DialogPreference content view AND the AlertDialog
 * single-choice list (the dialog appears with a title and buttons but no usable
 * options). That made it impossible to pick a resolution/FPS on those devices.
 *
 * We therefore build every row ourselves and paint:
 *   - a high-contrast white card with dark text so options stay readable under
 *     whatever (often broken) theme the ROM applies to dialogs, and
 *   - an explicit focus/pressed highlight so D-pad/remote navigation is visible
 *     (these ROMs don't reliably draw the default selectableItemBackground).
 *
 * The currently-saved value is marked separately (a check mark + bold blue text)
 * so it stays distinguishable from whichever row the remote is focused on.
 */
public class CompatibleListPreference extends ListPreference {
    private static final int COLOR_CARD_BG = Color.WHITE;
    private static final int COLOR_TEXT = 0xFF1A1A1A;
    private static final int COLOR_TEXT_SELECTED = 0xFF0B57D0;
    private static final int COLOR_ROW_FOCUSED_BG = 0xFFD6E4FF;
    private static final int COLOR_DIVIDER = 0xFFE0E0E0;

    public CompatibleListPreference(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public CompatibleListPreference(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public CompatibleListPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public CompatibleListPreference(Context context) {
        super(context);
    }

    @Override
    protected void onClick() {
        final CharSequence[] entries = getEntries();
        final CharSequence[] entryValues = getEntryValues();

        if (entries == null || entryValues == null) {
            // Nothing to show - fall back to the default behavior.
            super.onClick();
            return;
        }

        final Context context = getContext();

        CharSequence dialogTitle = getDialogTitle();
        if (dialogTitle == null) {
            dialogTitle = getTitle();
        }

        final int selectedIndex = findIndexOfValue(getValue());
        final float density = context.getResources().getDisplayMetrics().density;
        final int padH = (int) (24 * density);
        final int padV = (int) (16 * density);

        final LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        // Opaque card so the rows never blend into a broken/odd dialog background.
        list.setBackgroundColor(COLOR_CARD_BG);

        final ScrollView scrollView = new ScrollView(context);
        scrollView.addView(list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(dialogTitle)
                .setView(scrollView)
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        TextView selectedRow = null;
        for (int i = 0; i < entries.length; i++) {
            if (i > 0) {
                list.addView(makeDivider(context));
            }

            final String value = i < entryValues.length ? entryValues[i].toString() : null;
            final boolean isSelected = (i == selectedIndex);

            TextView row = new TextView(context);
            // Mark the current selection so the user can see what's active.
            row.setText((isSelected ? "✓  " : "      ") + entries[i]);
            row.setTextColor(isSelected ? COLOR_TEXT_SELECTED : COLOR_TEXT);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            row.setPadding(padH, padV, padH, padV);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinHeight((int) (56 * density));
            if (isSelected) {
                row.setTypeface(row.getTypeface(), Typeface.BOLD);
            }
            // Explicit focus/pressed highlight that follows D-pad/remote navigation.
            row.setBackground(makeRowBackground());
            row.setClickable(true);
            row.setFocusable(true);
            row.setFocusableInTouchMode(false);

            if (isSelected) {
                selectedRow = row;
            }

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (value != null && callChangeListener(value)) {
                        setValue(value);
                    }
                    dialog.dismiss();
                }
            });

            list.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        dialog.show();

        // Start the remote's focus on the currently selected option so the user
        // immediately sees where the highlight is and can move from there.
        if (selectedRow != null) {
            final TextView rowToFocus = selectedRow;
            rowToFocus.post(new Runnable() {
                @Override
                public void run() {
                    rowToFocus.requestFocus();
                }
            });
        }
    }

    private static StateListDrawable makeRowBackground() {
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{ android.R.attr.state_pressed },
                new ColorDrawable(COLOR_ROW_FOCUSED_BG));
        bg.addState(new int[]{ android.R.attr.state_focused },
                new ColorDrawable(COLOR_ROW_FOCUSED_BG));
        bg.addState(new int[]{ android.R.attr.state_selected },
                new ColorDrawable(COLOR_ROW_FOCUSED_BG));
        bg.addState(new int[]{}, new ColorDrawable(COLOR_CARD_BG));
        return bg;
    }

    private static View makeDivider(Context context) {
        View divider = new View(context);
        divider.setBackgroundColor(COLOR_DIVIDER);
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return divider;
    }
}
