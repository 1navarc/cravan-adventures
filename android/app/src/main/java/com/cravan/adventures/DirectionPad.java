package com.cravan.adventures;

import android.content.Context;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.List;

/** Compact thumb controls: press immediately, hold to repeat, slide to change direction. */
final class DirectionPad extends FrameLayout {
    private final List<Button> keys = new ArrayList<>();
    private Button active;
    private int pointer = -1;
    private final Runnable repeat = new Runnable() {
        @Override public void run() {
            if (active == null || !Boolean.TRUE.equals(active.getTag())) return;
            active.performClick();
            if (active != null) postDelayed(this, 110);
        }
    };

    DirectionPad(Context context) {
        super(context);
        setMotionEventSplittingEnabled(false);
    }

    void addKey(Button button, int column, int row, boolean repeats) {
        float density = getResources().getDisplayMetrics().density;
        LayoutParams layout = new LayoutParams(Math.round(48 * density), Math.round(48 * density));
        layout.leftMargin = Math.round(column * 52 * density);
        layout.topMargin = Math.round(row * 52 * density);
        button.setTag(repeats);
        keys.add(button);
        addView(button, layout);
    }

    private Button keyAt(float x, float y) {
        for (Button key : keys) {
            if (x >= key.getLeft() && x < key.getRight() && y >= key.getTop() && y < key.getBottom()) return key;
        }
        return null;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        return event.getActionMasked() == MotionEvent.ACTION_DOWN && keyAt(event.getX(), event.getY()) != null;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pointer = event.getPointerId(0);
            select(keyAt(event.getX(), event.getY()), true);
            return true;
        }
        if (pointer < 0) return false;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                || (action == MotionEvent.ACTION_POINTER_UP && event.getPointerId(event.getActionIndex()) == pointer)) {
            stop();
        } else if (action == MotionEvent.ACTION_MOVE) {
            int index = event.findPointerIndex(pointer);
            if (index < 0) stop();
            else select(keyAt(event.getX(index), event.getY(index)), false);
        }
        return true;
    }

    private void select(Button next, boolean firstPress) {
        // Sliding through the centre changes direction without accidentally selecting OK.
        if (next != null && !Boolean.TRUE.equals(next.getTag()) && !firstPress) next = null;
        if (active == next) return;
        removeCallbacks(repeat);
        if (active != null) active.setPressed(false);
        active = next;
        if (active == null) return;
        active.setPressed(true);
        active.performClick();
        if (active != null && Boolean.TRUE.equals(active.getTag())) postDelayed(repeat, 220);
    }

    void stop() {
        removeCallbacks(repeat);
        if (active != null) active.setPressed(false);
        active = null;
        pointer = -1;
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}
