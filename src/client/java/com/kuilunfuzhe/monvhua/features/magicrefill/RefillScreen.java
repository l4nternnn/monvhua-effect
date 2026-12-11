package com.kuilunfuzhe.monvhua.features.magicrefill;

import com.kuilunfuzhe.monvhua.features.magicrefill.RefillPackets.Action;
import com.kuilunfuzhe.monvhua.features.magicrefill.RefillPackets.Result;
import com.kuilunfuzhe.monvhua.features.magicrefill.RefillPackets.Row;
import icyllis.modernui.R;
import icyllis.modernui.animation.TimeInterpolator;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.ColorDrawable;
import icyllis.modernui.graphics.drawable.ShapeDrawable;
import icyllis.modernui.graphics.drawable.StateListDrawable;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.InputFilter;
import icyllis.modernui.text.TextUtils;
import icyllis.modernui.util.ColorStateList;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewConfiguration;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.view.ViewTreeObserver;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.OverScroller;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

public final class RefillScreen extends Fragment {
    private static final AtomicInteger REQUESTS = new AtomicInteger();
    private static final int TEXT = 0xFFF0F3EF;
    private static final int MUTED = 0xFFB5C0BA;
    private static final int ERROR = 0xFFFFC09C;
    private static final int TITLE_SP = 24;
    private static final int SECTION_SP = 20;
    private static final int ROW_TITLE_SP = 16;
    private static final int ROW_ID_SP = 14;
    private static final int LABEL_SP = 16;
    private static final int INPUT_SP = 15;
    private static final int BUTTON_SP = 16;
    private static final int STATUS_SP = 14;
    private static final ColorStateList CONTROL_TEXT = new ColorStateList(
            new int[][]{{-R.attr.state_enabled}, {}}, new int[]{0xFF9AA59F, TEXT});
    private static RefillScreen active;

    final ClientPacketListener connection;
    private final List<Runnable> scaleBindings = new ArrayList<>();
    private UiScale scale;
    private FrameLayout root, listPane;
    private LinearLayout panel, columns, ruleList;
    private RuleScrollView ruleScroll;
    private ScrollView editorPane;
    private TextView empty, status, editorTitle;
    private EditText tagField, itemField;
    private Button add, refresh, save, delete, reset;
    private List<Row> rows = List.of();
    private int selected = -1;
    private int pendingId;
    private long revision;
    private boolean adding, confirming, ready, editable, stale, pending, connected = true;

    public RefillScreen() {
        this.connection = RefillClient.currentConnection();
    }

    private record UiScale(float density, float scaledDensity) {
        static UiScale read(View view) {
            var metrics = view.getContext().getResources().getDisplayMetrics();
            return new UiScale(metrics.density, metrics.scaledDensity);
        }

        int dp(int value) {
            return Math.round(value * density);
        }

        void textSize(TextView view, int sp) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp * scaledDensity);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        active = this;
        root = new FrameLayout(getContext()) {
            private final ViewTreeObserver.OnPreDrawListener scaleListener = RefillScreen.this::syncScale;

            @Override protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                getViewTreeObserver().addOnPreDrawListener(scaleListener);
            }

            @Override protected void onDetachedFromWindow() {
                getViewTreeObserver().removeOnPreDrawListener(scaleListener);
                super.onDetachedFromWindow();
            }

            @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
                super.onSizeChanged(w, h, oldw, oldh);
                post(() -> {
                    if (active == RefillScreen.this && root == this) fit(getWidth(), getHeight());
                });
            }
        };
        scale = UiScale.read(root);
        scaleBindings.clear();
        root.setBackground(new ColorDrawable(0xB0101211));
        panel = layout(LinearLayout.VERTICAL);
        panel.setBackground(new ColorDrawable(0xFF212724));
        bindScale(() -> panel.setPadding(dp(16), dp(12), dp(16), dp(12)));
        root.addView(panel, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        label(panel, "title", TITLE_SP, TEXT);
        var toolbar = layout(LinearLayout.HORIZONTAL);
        bindScale(() -> toolbar.setPadding(0, dp(8), 0, dp(10)));
        panel.addView(toolbar, block(-2));
        add = button(toolbar, "add", true, () -> {
            select(-1, true);
            tagField.requestFocus();
        });
        refresh = button(toolbar, "refresh", false, () -> send(Action.READ));
        button(toolbar, "close", false, () -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null)));

        columns = layout(LinearLayout.HORIZONTAL);
        panel.addView(columns, new LinearLayout.LayoutParams(-1, 0, 1));

        listPane = new FrameLayout(getContext());
        listPane.setBackground(new ColorDrawable(0xFF191E1B));
        ruleScroll = new RuleScrollView(getContext());
        ruleList = layout(LinearLayout.VERTICAL);
        ruleScroll.addView(ruleList, new FrameLayout.LayoutParams(-1, -2));
        rebuildRuleList();
        listPane.addView(ruleScroll, new FrameLayout.LayoutParams(-1, -1));
        empty = new TextView(getContext());
        empty.setTextColor(MUTED);
        empty.setGravity(Gravity.CENTER);
        bindScale(() -> {
            scale.textSize(empty, STATUS_SP);
            empty.setPadding(dp(8), dp(8), dp(8), dp(8));
        });
        listPane.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        columns.addView(listPane, new LinearLayout.LayoutParams(0, -1, 1));

        editorPane = new ScrollView(getContext());
        var editor = layout(LinearLayout.VERTICAL);
        bindScale(() -> editor.setPadding(dp(12), dp(4), dp(4), dp(4)));
        editorPane.addView(editor, new ViewGroup.LayoutParams(-1, -2));
        columns.addView(editorPane, new LinearLayout.LayoutParams(0, -1, 1));
        editorTitle = label(editor, "select", SECTION_SP, TEXT);
        tagField = field(editor, "tag", RefillPackets.MAX_TAG);
        itemField = field(editor, "item_id", RefillPackets.MAX_ITEM_ID);
        itemField.setHint("namespace:item");
        var actions = layout(LinearLayout.HORIZONTAL);
        bindScale(() -> actions.setPadding(0, dp(12), 0, 0));
        editor.addView(actions, block(-2));
        save = button(actions, "save", true, () -> send(Action.SAVE));
        delete = button(actions, "delete", false, () -> {
            if (confirming) {
                send(Action.DELETE);
            } else {
                confirming = true;
                show("confirm_delete", true);
                updateControls();
            }
        });
        reset = button(actions, "cancel", false, () -> {
            select(selected, false);
            normalStatus();
        });

        status = label(panel, "status.waiting", STATUS_SP, MUTED);
        bindScale(() -> status.setPadding(0, dp(8), 0, 0));
        updateControls();
        send(Action.READ);
        return root;
    }

    private boolean syncScale() {
        var current = UiScale.read(root);
        if (current.equals(scale)) return true;

        // ModernUI can update the metrics after the first rows have already been measured.
        scale = current;
        ruleScroll.stopMomentum();
        scaleBindings.forEach(Runnable::run);
        for (int i = 0; i < ruleList.getChildCount(); i++) {
            ((RuleView) ruleList.getChildAt(i)).applyScale();
        }
        fit(root.getWidth(), root.getHeight());
        root.requestLayout();
        return false;
    }

    private void bindScale(Runnable binding) {
        scaleBindings.add(binding);
        binding.run();
    }

    private void fit(int width, int height) {
        if (width <= 0 || height <= 0) return;
        int w = Math.max(1, Math.min(width - dp(16), dp(750)));
        int h = Math.max(1, Math.min(height - dp(16), dp(500)));
        panel.setLayoutParams(new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
        boolean narrow = w < dp(620);
        columns.setOrientation(narrow ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        listPane.setLayoutParams(narrow ? new LinearLayout.LayoutParams(-1, 0, 1)
                : new LinearLayout.LayoutParams(0, -1, 1));
        editorPane.setLayoutParams(narrow ? new LinearLayout.LayoutParams(-1, Math.min(dp(230), h / 2))
                : new LinearLayout.LayoutParams(0, -1, 1));
    }

    private void select(int index, boolean create) {
        int previous = selected;
        selected = index;
        adding = create;
        confirming = false;
        var row = selected < 0 ? null : rows.get(selected);
        tagField.setText(row == null ? "" : row.tag());
        itemField.setText(row == null ? "" : row.itemId());
        editorTitle.setText(text(adding ? "add" : row == null ? "select" : "edit"));
        if (previous >= 0 && previous < ruleList.getChildCount()) {
            ruleList.getChildAt(previous).setSelected(false);
        }
        if (selected >= 0) ruleList.getChildAt(selected).setSelected(true);
        updateControls();
    }

    private void send(Action action) {
        if (pending || !connected) return;
        boolean saving = action == Action.SAVE;
        String tag = saving ? tagField.getText().toString().strip() : "";
        String itemId = saving ? itemField.getText().toString().strip() : "";
        if (saving && tag.isEmpty()) {
            show("status.invalid_tag", true);
            tagField.requestFocus();
            return;
        }
        if (saving && itemId.isEmpty()) {
            show("status.invalid_item", true);
            itemField.requestFocus();
            return;
        }
        pending = true;
        int id = pendingId = REQUESTS.incrementAndGet();
        show(action == Action.READ ? "status.waiting" : "status.saving", false);
        updateControls();
        RefillClient.send(this, new RefillPackets.Request(id, revision, action, selected, tag, itemId));
        root.postDelayed(() -> {
            if (active == this && pending && pendingId == id) {
                pending = false;
                if (action != Action.READ) stale = true;
                show(action == Action.READ ? "status.timeout" : "status.save_timeout", true);
                updateControls();
            }
        }, 8000);
    }

    static void receive(ClientPacketListener connection, RefillPackets.State state) {
        var screen = active;
        if (screen == null || screen.connection != connection || !screen.pending || screen.pendingId != state.id()) return;
        screen.accept(state);
    }

    private void accept(RefillPackets.State state) {
        pending = false;
        editable = state.editable();
        Result result = state.result();
        switch (result) {
            case LOADED, SAVED, DELETED, READ_FAILED -> {
                int next = adding && result == Result.SAVED ? state.rows().size() - 1 : Math.max(0, selected);
                if (!rows.equals(state.rows())) {
                    rows = state.rows();
                    rebuildRuleList();
                }
                revision = state.revision();
                ready = result != Result.READ_FAILED;
                stale = false;
                select(Math.min(next, rows.size() - 1), false);
            }
            case LOADING -> root.postDelayed(() -> {
                if (active == this && pendingId == state.id() && !pending) send(Action.READ);
            }, 500);
            case STALE -> stale = true;
            default -> {}
        }
        confirming = false;
        if (result == Result.LOADED) normalStatus();
        else show("status." + result.name().toLowerCase(Locale.ROOT),
                result != Result.SAVED && result != Result.DELETED && result != Result.LOADING);
        updateControls();
    }

    static void disconnected(ClientPacketListener connection) {
        if (active != null && active.connection == connection) {
            active.connected = false;
            active.unavailable(active.pendingId);
        }
    }

    void unavailable(int requestId) {
        if (active != this || requestId != pendingId) return;
        pending = false;
        ready = false;
        editable = false;
        show("status.unavailable", true);
        updateControls();
    }

    private void updateControls() {
        boolean edit = connected && ready && editable && !pending && !stale;
        boolean hasForm = selected >= 0 || adding;
        add.setEnabled(edit);
        refresh.setEnabled(connected && !pending);
        tagField.setEnabled(edit && hasForm);
        itemField.setEnabled(edit && hasForm);
        save.setEnabled(edit && hasForm);
        delete.setEnabled(edit && selected >= 0);
        delete.setText(text(confirming ? "confirm" : "delete"));
        reset.setEnabled(edit && hasForm);
        empty.setText(text(ready ? "empty" : "no_list"));
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void normalStatus() {
        show(editable ? "status.ready" : "status.read_only", false);
    }

    private void show(String message, boolean error) {
        status.setText(text(message));
        status.setTextColor(error ? ERROR : MUTED);
    }

    @Override
    public void onDestroyView() {
        if (active == this) active = null;
        scaleBindings.clear();
        super.onDestroyView();
    }

    private static String text(String key) {
        return Component.translatable(RefillPackets.TEXT + key).getString();
    }

    private int dp(int n) { return scale.dp(n); }

    private LinearLayout layout(int orientation) {
        var layout = new LinearLayout(getContext());
        layout.setOrientation(orientation);
        return layout;
    }

    private LinearLayout.LayoutParams block(int height) {
        return new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height));
    }

    private TextView label(LinearLayout parent, String key, int size, int color) {
        var view = new TextView(getContext());
        view.setText(text(key));
        view.setTextColor(color);
        bindScale(() -> scale.textSize(view, size));
        parent.addView(view, block(-2));
        return view;
    }

    private Button button(LinearLayout parent, String key, boolean primary, Runnable action) {
        var button = new Button(getContext());
        button.setText(text(key));
        button.setTextColor(CONTROL_TEXT);
        button.setGravity(Gravity.CENTER);
        var params = new LinearLayout.LayoutParams(0, -2, 1);
        bindScale(() -> {
            scale.textSize(button, BUTTON_SP);
            button.setMinHeight(dp(40));
            button.setBackground(buttonBackground(primary));
            button.setPadding(dp(8), dp(6), dp(8), dp(6));
            params.setMargins(dp(3), 0, dp(3), 0);
        });
        button.setOnClickListener(view -> action.run());
        parent.addView(button, params);
        return button;
    }

    private EditText field(LinearLayout parent, String caption, int maxLength) {
        var label = label(parent, caption, LABEL_SP, TEXT);
        bindScale(() -> label.setPadding(0, dp(10), 0, dp(4)));
        var field = new EditText(getContext());
        field.setSingleLine(true);
        field.setTextColor(CONTROL_TEXT);
        bindScale(() -> {
            scale.textSize(field, INPUT_SP);
            field.setMinHeight(dp(40));
            var background = new StateListDrawable();
            background.addState(new int[]{R.attr.state_focused}, shape(0xFF19211E, 0xFF8FBBA5));
            background.addState(new int[0], shape(0xFF19211E, 0xFF52635A));
            field.setBackground(background);
            field.setPadding(dp(10), dp(6), dp(10), dp(6));
        });
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        parent.addView(field, block(-2));
        return field;
    }

    private StateListDrawable buttonBackground(boolean primary) {
        var background = new StateListDrawable();
        background.addState(new int[]{-R.attr.state_enabled}, shape(0xFF272F2B, 0xFF3F4D46));
        background.addState(new int[]{R.attr.state_pressed}, shape(0xFF3C554B, 0xFF9CC7B2));
        background.addState(new int[]{R.attr.state_hovered}, shape(0xFF425D51, 0xFF9CC7B2));
        background.addState(new int[]{R.attr.state_focused}, shape(0xFF354A40, 0xFF9CC7B2));
        background.addState(new int[0], primary ? shape(0xFF365549, 0xFF789D8A) : shape(0xFF2C3832, 0xFF52635A));
        return background;
    }

    private ShapeDrawable shape(int fill, int border) {
        var background = new ShapeDrawable();
        background.setColor(fill);
        background.setStroke(Math.max(1, dp(1)), border);
        background.setCornerRadius(dp(5));
        return background;
    }

    private void rebuildRuleList() {
        ruleScroll.stopMomentum();
        ruleList.removeAllViews();
        for (int i = 0; i < rows.size(); i++) {
            final int index = i;
            var view = new RuleView(rows.get(i));
            view.setOnClickListener(clicked -> {
                if (!pending && clicked.getParent() == ruleList) select(index, false);
            });
            ruleList.addView(view, block(-2));
        }
    }

    private final class RuleScrollView extends ScrollView {
        private static final int WHEEL_STEP_DP = 72;
        private static final int WHEEL_DURATION_MS = 200;

        private final OverScroller momentum;
        private final Runnable scrollFrame = this::advanceMomentum;
        private boolean wheelScrolling;

        RuleScrollView(Context context) {
            super(context);
            momentum = new OverScroller(context, TimeInterpolator.DECELERATE, false);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setSmoothScrollingEnabled(false);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                stopMomentum();
            }
            return super.dispatchTouchEvent(event);
        }

        @Override
        public boolean onGenericMotionEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
                float wheel = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
                scrollWithWheel(Math.round(-wheel * RefillScreen.this.dp(WHEEL_STEP_DP)));
                return true;
            }
            return super.onGenericMotionEvent(event);
        }

        private void scrollWithWheel(int delta) {
            if (delta == 0) return;
            int y = getScrollY();
            int remaining = wheelScrolling && !momentum.isFinished() ? momentum.getFinalY() - y : 0;
            // Merge same-direction notches; a reversal starts at the visible offset.
            int base = Integer.signum(remaining) == Integer.signum(delta) ? momentum.getFinalY() : y;
            int target = Math.clamp((long) base + delta, 0, maxScrollY());
            if (target == y) {
                stopMomentum();
                return;
            }
            wheelScrolling = true;
            momentum.startScroll(0, y, 0, target - y, WHEEL_DURATION_MS);
            scheduleMomentum();
        }

        @Override
        public void fling(int velocityY) {
            int maxY = maxScrollY();
            int y = getScrollY();
            if (velocityY == 0 || (velocityY < 0 ? y <= 0 : y >= maxY)) {
                stopMomentum();
                return;
            }
            int limit = ViewConfiguration.get(getContext()).getScaledMaximumFlingVelocity();
            int velocity = Math.clamp(velocityY, -limit, limit);
            // Keep momentum separate from ScrollView's scroller so it won't intercept a row's press.
            wheelScrolling = false;
            momentum.fling(0, y, 0, velocity, 0, 0, 0, maxY);
            scheduleMomentum();
        }

        private int maxScrollY() {
            return getChildCount() == 0 ? 0 : Math.max(0,
                    getChildAt(0).getHeight() - (getHeight() - getPaddingTop() - getPaddingBottom()));
        }

        private void scheduleMomentum() {
            removeCallbacks(scrollFrame);
            postOnAnimation(scrollFrame);
        }

        private void advanceMomentum() {
            if (momentum.computeScrollOffset()) {
                scrollTo(0, momentum.getCurrY());
                if (!momentum.isFinished()) postOnAnimation(scrollFrame);
            }
        }

        private void stopMomentum() {
            wheelScrolling = false;
            momentum.forceFinished(true);
            removeCallbacks(scrollFrame);
        }

        @Override
        protected void onDetachedFromWindow() {
            stopMomentum();
            super.onDetachedFromWindow();
        }
    }

    private final class RuleView extends LinearLayout {
        final TextView title, subtitle;

        RuleView(Row row) {
            super(RefillScreen.this.getContext());
            setOrientation(VERTICAL);
            setFocusable(true);
            title = new TextView(getContext());
            subtitle = new TextView(getContext());
            title.setText(row.available() ? row.tag() : text("unavailable_item") + "  " + row.tag());
            subtitle.setText(row.itemId());
            title.setTextColor(TEXT);
            subtitle.setTextColor(row.available() ? MUTED : ERROR);
            title.setSingleLine(true);
            subtitle.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            addView(title, block(-2));
            addView(subtitle, block(-2));
            var background = new StateListDrawable();
            background.addState(new int[]{R.attr.state_pressed}, new ColorDrawable(0xFF426354));
            background.addState(new int[]{R.attr.state_selected}, new ColorDrawable(0xFF344E43));
            background.addState(new int[]{R.attr.state_focused}, new ColorDrawable(0xFF2F3E36));
            background.addState(new int[]{R.attr.state_hovered}, new ColorDrawable(0xFF252F29));
            background.addState(new int[0], new ColorDrawable(0x00000000));
            setBackground(background);
            applyScale();
        }

        void applyScale() {
            setPadding(RefillScreen.this.dp(10), RefillScreen.this.dp(5),
                    RefillScreen.this.dp(10), RefillScreen.this.dp(5));
            setMinimumHeight(RefillScreen.this.dp(48));
            scale.textSize(title, ROW_TITLE_SP);
            scale.textSize(subtitle, ROW_ID_SP);
        }
    }
}
