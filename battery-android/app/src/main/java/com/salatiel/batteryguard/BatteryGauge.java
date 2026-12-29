package com.salatiel.batteryguard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.SweepGradient;
import android.graphics.drawable.PictureDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.graphics.Typeface;
import com.caverock.androidsvg.SVG;

/** Live gauge. The base ring is the original Figma SVG; the arc reflects the device value. */
final class BatteryGauge extends FrameLayout {
    private final Arc arc;
    private final TextView value;
    BatteryGauge(Context context) {
        super(context);
        int px = Math.round(142 * getResources().getDisplayMetrics().density);
        try {
            SVG svg = SVG.getFromAsset(context.getAssets(), "figma/imgAnelBase.svg");
            ImageView base = new ImageView(context);
            base.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            base.setImageDrawable(new PictureDrawable(svg.renderToPicture()));
            base.setScaleType(ImageView.ScaleType.FIT_CENTER);
            addView(base, new LayoutParams(px, px, Gravity.CENTER));
        } catch (Exception ignored) { /* An unavailable decorative asset must not hide data. */ }
        arc = new Arc(context); addView(arc, new LayoutParams(px, px, Gravity.CENTER));
        value = new TextView(context); value.setText("—%"); value.setTextColor(0xfff5faff);
        value.setTextSize(30); value.setTypeface(null, Typeface.BOLD); value.setGravity(Gravity.CENTER);
        addView(value, new LayoutParams(px, px, Gravity.CENTER));
        setContentDescription("Nível da bateria indisponível");
    }
    TextView valueView() { return value; }
    void setLevel(int level) {
        arc.level = Math.max(-1, Math.min(100, level)); arc.invalidate();
        value.setText(level < 0 ? "—%" : level + "%");
        setContentDescription(level < 0 ? "Nível da bateria indisponível" : "Bateria " + level + " por cento");
    }
    private static final class Arc extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int level = -1;
        Arc(Context c) { super(c); setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c); if (level < 0) return;
            float width = getWidth(), h = getHeight(), stroke = width * .06f, inset = stroke / 2f;
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(stroke); paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setShader(new SweepGradient(width/2, h/2, new int[]{0xff80e9ef,0xff50bcff,0xff8af2d8,0xff80e9ef}, null));
            c.save(); c.rotate(-90, width/2, h/2); c.drawArc(inset,inset,width-inset,h-inset,0,level*3.6f,false,paint); c.restore(); paint.setShader(null);
        }
    }
}
