package com.cravan.adventures;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.widget.Button;

/** Generated paper artwork with sharp, resolution-independent control symbols. */
final class PaperButton extends Button {
    private final String symbol;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);

    PaperButton(Context context, String symbol) {
        super(context);
        this.symbol = symbol;
        float density = getResources().getDisplayMetrics().density;
        Drawable paper = getResources().getDrawable(R.drawable.paper_button, null).mutate();
        if ("OK".equals(symbol)) paper.setColorFilter(new PorterDuffColorFilter(0xFFFFB541, PorterDuff.Mode.MULTIPLY));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(12 * density);
        setBackground(new RippleDrawable(ColorStateList.valueOf(0x402C4C28), paper, mask));
        setMinWidth(Math.round(48 * density));
        setMinimumWidth(Math.round(48 * density));
        setMinHeight(Math.round(48 * density));
        setMinimumHeight(Math.round(48 * density));
        setPadding(0, 0, 0, 0);
        setFocusable(false);
        setAllCaps(false);
        setText("OK".equals(symbol) ? "OK" : "");
        setTextColor(0xFF28451E);
        setTextSize(17);
        setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        setElevation(0);
        setStateListAnimator(null);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if ("OK".equals(symbol)) return;
        canvas.save();
        float size = Math.min(getWidth(), getHeight()) * .55f;
        canvas.translate((getWidth() - size) / 2, (getHeight() - size) / 2);
        canvas.scale(size / 32, size / 32);
        ink.setColor(0xFF28451E);
        ink.setStrokeWidth(2.3f);
        ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setStrokeCap(Paint.Cap.ROUND);
        Path path = new Path();
        if ("Map".equals(symbol)) {
            ink.setStyle(Paint.Style.STROKE);
            path.moveTo(3, 7); path.lineTo(11, 3); path.lineTo(21, 7); path.lineTo(29, 3);
            path.lineTo(29, 25); path.lineTo(21, 29); path.lineTo(11, 25); path.lineTo(3, 29); path.close();
            path.moveTo(11, 3); path.lineTo(11, 25); path.moveTo(21, 7); path.lineTo(21, 29);
            canvas.drawPath(path, ink);
            ink.setColor(0xFFB56B15);
            canvas.drawLine(6, 20, 15, 11, ink); canvas.drawLine(15, 11, 25, 15, ink);
        } else if ("Exit".equals(symbol)) {
            ink.setStyle(Paint.Style.STROKE);
            path.moveTo(17, 4); path.lineTo(27, 4); path.lineTo(27, 28); path.lineTo(17, 28);
            canvas.drawPath(path, ink);
            canvas.drawLine(20, 16, 4, 16, ink);
            canvas.drawLine(4, 16, 10, 10, ink); canvas.drawLine(4, 16, 10, 22, ink);
        } else {
            ink.setStyle(Paint.Style.FILL);
            float angle = "→".equals(symbol) ? 90 : "↓".equals(symbol) ? 180 : "←".equals(symbol) ? 270 : 0;
            canvas.rotate(angle, 16, 16);
            path.moveTo(16, 2); path.lineTo(2, 16); path.lineTo(10, 16); path.lineTo(10, 30);
            path.lineTo(22, 30); path.lineTo(22, 16); path.lineTo(30, 16); path.close();
            canvas.drawPath(path, ink);
        }
        canvas.restore();
    }
}
