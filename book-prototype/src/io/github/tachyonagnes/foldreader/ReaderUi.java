// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

/** Shared native control styles. System CJK font fallback; all content text scales in sp. */
public final class ReaderUi {
    public final Context context;
    public final int ground, surface, tonal, ink, secondary, primary, onPrimary, outline, error;
    private final boolean compact;
    public ReaderUi(Context context) { this(context, false); }
    public ReaderUi(Context context, boolean compact) {
        this.context = context; this.compact = compact;
        boolean dark = (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ground = Color.parseColor(dark ? "#171D1A" : "#EAE7DF");
        surface = Color.parseColor(dark ? "#252D28" : "#FAF9F5");
        tonal = Color.parseColor(dark ? "#35443B" : "#E4EBE2");
        ink = Color.parseColor(dark ? "#E7EEE6" : "#202B25");
        secondary = Color.parseColor(dark ? "#BAC8BD" : "#58675D");
        primary = Color.parseColor(dark ? "#B2D4BD" : "#335E49");
        onPrimary = Color.parseColor(dark ? "#173826" : "#FFFFFF");
        outline = Color.parseColor(dark ? "#77877B" : "#78867A");
        error = Color.parseColor(dark ? "#FFB4AB" : "#A62D25");
    }
    public int dp(float value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }
    public GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable(); shape.setColor(color); shape.setCornerRadius(dp(radius)); return shape;
    }
    private Drawable interactive(int color, int radius) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {-android.R.attr.state_enabled}, shape(tonal, radius));
        GradientDrawable focused = shape(color, radius); focused.setStroke(dp(2), primary);
        states.addState(new int[] {android.R.attr.state_focused}, focused);
        states.addState(new int[] {}, shape(color, radius));
        return new RippleDrawable(ColorStateList.valueOf((primary & 0x00ffffff) | 0x26000000), states, shape(Color.WHITE, radius));
    }
    public TextView text(String text, int size, boolean heading) {
        TextView view = new TextView(context); view.setText(text); view.setTextSize(compact && size >= 13 ? size - 1 : size); view.setTextColor(heading ? ink : secondary);
        view.setTypeface(Typeface.create(heading ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        view.setLetterSpacing(0); view.setLineSpacing(dp(2), heading ? 1.12f : compact ? 1.3f : 1.4f); return view;
    }
    public Button button(String label, boolean filled) {
        Button view = new Button(context); view.setText(label); styleButton(view, filled); return view;
    }
    public void styleButton(Button view, boolean filled) {
        view.setTextSize(compact ? 13 : 14); view.setAllCaps(false); view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setMinHeight(dp(48)); view.setMinimumHeight(dp(48)); view.setMinWidth(0); view.setMinimumWidth(0);
        view.setPadding(dp(16), dp(10), dp(16), dp(10)); view.setGravity(Gravity.CENTER); view.setStateListAnimator(null);
        view.setTextColor(new ColorStateList(new int[][] {new int[] {-android.R.attr.state_enabled}, new int[] {}},
                new int[] {secondary, filled ? onPrimary : primary}));
        view.setBackgroundTintList(null); view.setBackground(interactive(filled ? primary : tonal, 12));
    }
    public ImageButton icon(String symbol, String description) {
        ImageButton view = new ImageButton(context); view.setImageDrawable(new LineIcon(symbol, primary));
        view.setImageTintList(new ColorStateList(new int[][] {new int[] {-android.R.attr.state_enabled}, new int[] {}}, new int[] {outline, primary}));
        int inset = dp(compact ? 14 : 12);
        view.setContentDescription(description); view.setTooltipText(description); view.setPadding(inset, inset, inset, inset);
        view.setBackgroundTintList(null); view.setBackground(interactive(Color.TRANSPARENT, 12)); view.setMinimumWidth(dp(48)); view.setMinimumHeight(dp(48));
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48))); return view;
    }
    ImageButton lensIcon(String symbol, String description, int surfaceDp, int glyphDp) {
        ImageButton button = icon(symbol, description);
        button.setBackground(new InsetDrawable(toggleBackground(true), dp((48 - surfaceDp) / 2f)));
        int pad = dp((48 - glyphDp) / 2f);
        button.setPadding(pad, pad, pad, pad); return button;
    }
    Button lensExcerpts(Runnable open) {
        Button button = button(Language.text("摘录"), false);
        int inset = dp((48 - MagnifierHandle.HEIGHT_DP) / 2f);
        button.setBackground(new InsetDrawable(toggleBackground(true), dp(6), inset, dp(6), inset));
        button.setTextSize(11); button.setIncludeFontPadding(false);
        button.setPadding(0, 0, 0, 0); button.setSingleLine(true);
        button.setContentDescription(Language.text("查看本书摘录")); button.setOnClickListener(v -> open.run());
        return button;
    }
    PopupMenu magnifierModes(View anchor, int current, java.util.function.IntConsumer choose) {
        PopupMenu popup = new PopupMenu(context, anchor, Gravity.CENTER_HORIZONTAL);
        String[] modes = {Language.text("悬浮"), Language.text("顶部固定"), Language.text("底部固定")};
        for (int i = 0; i < modes.length; i++) popup.getMenu().add(1, i + 1, i, modes[i]);
        popup.getMenu().setGroupCheckable(1, true, true);
        popup.getMenu().findItem(current + 1).setChecked(true);
        popup.setOnMenuItemClickListener(item -> { choose.accept(item.getItemId() - 1); return true; });
        return popup;
    }
    public void field(EditText view) {
        view.setTextSize(16); view.setTextColor(ink); view.setHintTextColor(secondary); view.setSingleLine(true);
        view.setMinHeight(dp(52)); view.setPadding(dp(12), dp(10), dp(12), dp(10));
        view.setBackgroundTintList(null); view.setBackground(interactive(tonal, 10)); view.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        view.setSelectAllOnFocus(true);
    }
    public Drawable toggleBackground(boolean selected) { return interactive(selected ? tonal : Color.TRANSPARENT, 12); }
    public void setButtonIcon(TextView button, String symbol) {
        Drawable icon = new LineIcon(symbol, primary); icon.setBounds(0, 0, dp(15), dp(15));
        button.setCompoundDrawablesRelative(icon, null, null, null); button.setCompoundDrawablePadding(dp(4));
        button.setCompoundDrawableTintList(new ColorStateList(new int[][] {new int[] {-android.R.attr.state_enabled}, new int[] {}}, new int[] {outline, primary}));
    }
    void setMenuIndicator(Button button) {
        Drawable arrow = new LineIcon("dropDown", primary);
        arrow.setBounds(0, 0, dp(13), dp(13));
        button.setCompoundDrawablesRelative(null, null, arrow, null);
        button.setCompoundDrawablePadding(dp(2));
    }
    void setInlineIcon(TextView button, String symbol, int sizeDp) {
        Drawable icon = new LineIcon(symbol, primary);
        icon.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        SpannableString label = new SpannableString("\ufffc\u2002" + button.getText());
        label.setSpan(new ImageSpan(icon, ImageSpan.ALIGN_BOTTOM), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        button.setText(label);
    }
    public void section(LinearLayout parent, String label) {
        TextView title = text(label, 14, true); title.setPadding(0, dp(compact ? 16 : 20), 0, dp(compact ? 6 : 8)); parent.addView(title);
    }
    LinearLayout settingsGroup(LinearLayout parent, String label) {
        section(parent, label);
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), dp(2), dp(4), dp(6));
        parent.addView(body);
        return body;
    }
    public static final class Choices extends RadioGroup {
        private int tabRowWidth, tabGap;
        public Choices(Context context) { super(context); }
        private void fitTabRow(int gap) {
            tabGap = gap;
            int widest = 0;
            for (int i = 0; i < getChildCount(); i++) {
                RadioButton tab = (RadioButton)getChildAt(i);
                int width = (int)Math.ceil(tab.getPaint().measureText(tab.getText().toString()));
                widest = Math.max(widest, width + tab.getPaddingLeft() + tab.getPaddingRight());
            }
            tabRowWidth = widest * getChildCount() + gap * (getChildCount() - 1)
                    + getPaddingLeft() + getPaddingRight();
        }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            if (tabRowWidth > 0 && MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED) {
                boolean vertical = MeasureSpec.getSize(widthSpec) < tabRowWidth;
                int orientation = vertical ? VERTICAL : HORIZONTAL;
                if (orientation != getOrientation()) {
                    setOrientation(orientation);
                    for (int i = 0; i < getChildCount(); i++) {
                        LinearLayout.LayoutParams cell = (LinearLayout.LayoutParams)getChildAt(i).getLayoutParams();
                        cell.width = vertical ? -1 : 0;
                        cell.weight = vertical ? 0 : 1;
                        cell.topMargin = vertical && i > 0 ? tabGap : 0;
                        cell.leftMargin = !vertical && i > 0 ? tabGap : 0;
                    }
                }
            }
            super.onMeasure(widthSpec, heightSpec);
        }
        public int selected() { for (int i = 0; i < getChildCount(); i++) if (((RadioButton) getChildAt(i)).isChecked()) return i; return 0; }
        public void select(int index) { check(getChildAt(index).getId()); }
    }
    public Choices choices(String[] labels, int selected) {
        Choices group = new Choices(context);
        // Large accessibility text uses a vertical group rather than crushing three Chinese labels.
        boolean vertical = context.getResources().getConfiguration().fontScale >= 1.3f;
        group.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            RadioButton option = new RadioButton(context); option.setId(View.generateViewId()); option.setButtonDrawable((Drawable) null);
            option.setText(labels[i]); option.setTextSize(compact ? 13 : 14); option.setGravity(Gravity.CENTER); option.setMinHeight(dp(48));
            option.setPadding(dp(4), dp(10), dp(4), dp(10)); option.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            StateListDrawable states = new StateListDrawable();
            GradientDrawable checked = shape(tonal, 10); checked.setStroke(dp(1.5f), primary);
            GradientDrawable focused = shape(tonal, 10); focused.setStroke(dp(3), primary);
            states.addState(new int[] {android.R.attr.state_checked, android.R.attr.state_focused}, focused);
            states.addState(new int[] {android.R.attr.state_checked}, checked); states.addState(new int[] {}, interactive(surface, 10));
            option.setBackground(states); option.setTextColor(primary);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(vertical ? -1 : 0, -2, vertical ? 0 : 1);
            if (i > 0) { if (vertical) params.topMargin = dp(compact ? 6 : 8); else params.leftMargin = dp(compact ? 4 : 8); }
            group.addView(option, params);
        }
        group.fitTabRow(dp(compact ? 4 : 8));
        group.select(selected); return group;
    }
    /** Tab-like category navigation, visually distinct from options inside a category. */
    public Choices categoryChoices(String[] labels, int selected) {
        Choices group = choices(labels, selected);
        group.setPadding(dp(4), dp(4), dp(4), dp(4)); group.setBackground(shape(ground, 12));
        for (int i = 0; i < group.getChildCount(); i++) {
            RadioButton option = (RadioButton)group.getChildAt(i);
            StateListDrawable states = new StateListDrawable();
            GradientDrawable focused = shape(surface, 8); focused.setStroke(dp(2), primary);
            states.addState(new int[] {android.R.attr.state_checked, android.R.attr.state_focused}, focused);
            states.addState(new int[] {android.R.attr.state_checked}, shape(surface, 8));
            states.addState(new int[] {android.R.attr.state_focused}, focused);
            states.addState(new int[] {}, interactive(Color.TRANSPARENT, 8));
            option.setBackground(states);
        }
        group.fitTabRow(dp(compact ? 4 : 8));
        return group;
    }
    /** A distinct, labeled switch for the scope controlling the settings below it. */
    public Choices scopeChoices(int selected) {
        String[] labels = {Language.text("全局设置"), Language.text("本书设置")};
        String[] symbols = {"global", "book"};
        Choices group = choices(labels, selected);
        group.setPadding(dp(4), dp(4), dp(4), dp(4));
        group.setBackground(shape(ground, 14));
        for (int i = 0; i < labels.length; i++) {
            RadioButton option = (RadioButton) group.getChildAt(i);
            setInlineIcon(option, symbols[i], compact ? 16 : 18); option.setContentDescription(labels[i]);
            StateListDrawable states = new StateListDrawable();
            GradientDrawable focused = shape(tonal, 10); focused.setStroke(dp(2), primary);
            states.addState(new int[] {android.R.attr.state_checked, android.R.attr.state_focused}, focused);
            states.addState(new int[] {android.R.attr.state_checked}, shape(tonal, 10));
            states.addState(new int[] {}, interactive(Color.TRANSPARENT, 10));
            option.setBackground(states);
        }
        return group;
    }
    /** Compact labeled icons for mutually exclusive, immediately available reader modes. */
    public Choices iconChoices(String[] labels, String[] symbols, int selected) {
        Choices group = choices(labels, selected);
        for (int i = 0; i < labels.length; i++) {
            RadioButton option = (RadioButton) group.getChildAt(i);
            setInlineIcon(option, symbols[i], 17);
        }
        return group;
    }
    public void styleDialog(AlertDialog dialog, int maxWidthDp) {
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(shape(surface, 20));
            int width = context.getResources().getDisplayMetrics().widthPixels;
            dialog.getWindow().setLayout(Math.min(dp(maxWidthDp), width - dp(32)), -2);
        }
        for (int which : new int[] {AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL, AlertDialog.BUTTON_POSITIVE}) {
            Button button = dialog.getButton(which); if (button != null) {
                styleButton(button, which == AlertDialog.BUTTON_POSITIVE);
                if (which != AlertDialog.BUTTON_POSITIVE) button.setBackground(interactive(Color.TRANSPARENT, 12));
            }
        }
    }
    /** Original consistent 24dp, 1.8dp line icons, no third-party assets. */
    private static final class LineIcon extends Drawable {
        final String symbol; final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        LineIcon(String symbol, int color) { this.symbol = symbol; paint.setColor(color); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.8f); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); }
        @Override public void draw(Canvas canvas) {
            canvas.save(); canvas.translate(getBounds().left, getBounds().top); canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            Path path = new Path();
            if (symbol.equals("previous") || symbol.equals("next")) {
                float x = symbol.equals("previous") ? 14 : 10, mid = symbol.equals("previous") ? 9 : 15;
                path.moveTo(x, 6); path.lineTo(mid, 12); path.lineTo(x, 18);
            } else if (symbol.equals("minus") || symbol.equals("plus")) {
                path.moveTo(5, 12); path.lineTo(19, 12);
                if (symbol.equals("plus")) { path.moveTo(12, 5); path.lineTo(12, 19); }
            } else if (symbol.equals("close")) {
                path.moveTo(6, 6); path.lineTo(18, 18); path.moveTo(18, 6); path.lineTo(6, 18);
            } else if (symbol.equals("dropDown")) {
                path.moveTo(6, 9); path.lineTo(12, 15); path.lineTo(18, 9);
            } else if (symbol.equals("more")) {
                paint.setStyle(Paint.Style.FILL); canvas.drawCircle(12, 5, 1.4f, paint); canvas.drawCircle(12, 12, 1.4f, paint); canvas.drawCircle(12, 19, 1.4f, paint); paint.setStyle(Paint.Style.STROKE);
            } else if (symbol.equals("magnify")) {
                canvas.drawCircle(10.5f, 10.5f, 6.5f, paint); path.moveTo(15.5f, 15.5f); path.lineTo(21, 21);
            } else if (symbol.equals("mark")) {
                path.moveTo(4, 17); path.lineTo(15, 6); path.lineTo(19, 10); path.lineTo(8, 21); path.lineTo(4, 21); path.close();
                path.moveTo(13, 8); path.lineTo(17, 12); path.moveTo(3, 23); path.lineTo(21, 23);
            } else if (symbol.equals("bookmark")) {
                path.moveTo(6, 3.5f); path.lineTo(18, 3.5f); path.lineTo(18, 21);
                path.lineTo(12, 17); path.lineTo(6, 21); path.close();
            } else if (symbol.equals("notes")) {
                canvas.drawRoundRect(5, 3, 19, 21, 2, 2, paint);
                path.moveTo(8, 8); path.lineTo(16, 8); path.moveTo(8, 12); path.lineTo(16, 12); path.moveTo(8, 16); path.lineTo(14, 16);
            } else if (symbol.equals("singlePage")) {
                canvas.drawRoundRect(6, 3.5f, 18, 20.5f, 1.5f, 1.5f, paint);
                path.moveTo(9, 8); path.lineTo(15, 8); path.moveTo(9, 12); path.lineTo(15, 12);
            } else if (symbol.equals("spreadPages")) {
                canvas.drawRoundRect(2.5f, 4, 21.5f, 20, 1.5f, 1.5f, paint);
                path.moveTo(12, 4); path.lineTo(12, 20); path.moveTo(5, 9); path.lineTo(9.5f, 9); path.moveTo(14.5f, 9); path.lineTo(19, 9);
            } else if (symbol.equals("coverLeft") || symbol.equals("coverRight")) {
                canvas.drawRoundRect(2.5f, 4, 21.5f, 20, 1.5f, 1.5f, paint);
                path.moveTo(12, 4); path.lineTo(12, 20);
                float start = symbol.equals("coverLeft") ? 5 : 14.5f;
                path.moveTo(start, 9); path.lineTo(start + 4.5f, 9); path.moveTo(start, 13); path.lineTo(start + 4.5f, 13);
            } else if (symbol.equals("pdf")) {
                path.moveTo(5, 3); path.lineTo(15, 3); path.lineTo(20, 8); path.lineTo(20, 21); path.lineTo(5, 21); path.close();
                path.moveTo(15, 3); path.lineTo(15, 8); path.lineTo(20, 8);
                path.moveTo(8, 12); path.lineTo(17, 12); path.moveTo(8, 16); path.lineTo(17, 16);
            } else if (symbol.equals("freeAim")) {
                canvas.drawCircle(12, 12, 3, paint);
                path.moveTo(12, 2); path.lineTo(12, 6); path.moveTo(12, 18); path.lineTo(12, 22);
                path.moveTo(2, 12); path.lineTo(6, 12); path.moveTo(18, 12); path.lineTo(22, 12);
            } else if (symbol.equals("spreadAim")) {
                canvas.drawRoundRect(3, 5, 21, 19, 1.5f, 1.5f, paint);
                path.moveTo(12, 5); path.lineTo(12, 19); path.moveTo(5.5f, 12); path.lineTo(9.5f, 12); path.moveTo(14.5f, 12); path.lineTo(18.5f, 12);
            } else if (symbol.equals("global")) {
                canvas.drawCircle(12, 12, 8.5f, paint);
                canvas.drawOval(8, 3.5f, 16, 20.5f, paint);
                path.moveTo(4, 9); path.lineTo(20, 9); path.moveTo(4, 15); path.lineTo(20, 15);
            } else if (symbol.equals("book")) {
                path.moveTo(12, 6); path.cubicTo(9, 4, 5, 4, 3.5f, 5.5f); path.lineTo(3.5f, 18);
                path.cubicTo(6, 16.5f, 9.5f, 17, 12, 19); path.cubicTo(14.5f, 17, 18, 16.5f, 20.5f, 18);
                path.lineTo(20.5f, 5.5f); path.cubicTo(19, 4, 15, 4, 12, 6); path.close();
                path.moveTo(12, 6); path.lineTo(12, 19);
            } else if (symbol.equals("rotate")) {
                canvas.drawRoundRect(7, 5, 17, 19, 2, 2, paint);
                path.moveTo(3, 10); path.cubicTo(3, 6, 5, 3, 9, 2); path.moveTo(6, 2); path.lineTo(9, 2); path.lineTo(9, 5);
                path.moveTo(21, 14); path.cubicTo(21, 18, 19, 21, 15, 22); path.moveTo(18, 22); path.lineTo(15, 22); path.lineTo(15, 19);
            } else if (symbol.equals("height")) {
                path.moveTo(12, 3); path.lineTo(12, 21); path.moveTo(8, 7); path.lineTo(12, 3); path.lineTo(16, 7);
                path.moveTo(8, 17); path.lineTo(12, 21); path.lineTo(16, 17);
            } else if (symbol.equals("open")) {
                path.moveTo(3, 18); path.lineTo(3, 6); path.lineTo(9, 6); path.lineTo(11, 8); path.lineTo(20, 8); path.lineTo(20, 11);
                path.moveTo(3, 18); path.lineTo(6, 11); path.lineTo(22, 11); path.lineTo(19, 18); path.close();
            } else {
                for (int i = 0; i < 3; i++) {
                    float y = 6 + i * 6, x = i == 1 ? 15 : 9;
                    path.moveTo(4, y); path.lineTo(x - 2, y); path.moveTo(x + 2, y); path.lineTo(20, y);
                    canvas.drawCircle(x, y, 2, paint);
                }
            }
            canvas.drawPath(path, paint); canvas.restore();
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
