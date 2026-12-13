package com.app.dormitory.feature.residence.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive vector campus map of KTX Khu B drawn sharply on Canvas.
 * Supports highlighting the selected building (default D02) and tap-to-select.
 */
public class DormMapView extends View {

    public interface OnBuildingSelectedListener {
        void onBuildingSelected(String buildingCode);
    }

    private static class BuildingShape {
        final String code;
        final float left, top, right, bottom; // normalized [0..1]
        final boolean isHexagon;
        final boolean isVerticalLabel;
        final float rotationDeg;
        final RectF screenBounds = new RectF();

        BuildingShape(String code, float left, float top, float right, float bottom) {
            this(code, left, top, right, bottom, false, false, 0f);
        }

        BuildingShape(String code, float left, float top, float right, float bottom,
                      boolean isHexagon, boolean isVerticalLabel, float rotationDeg) {
            this.code = code;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.isHexagon = isHexagon;
            this.isVerticalLabel = isVerticalLabel;
            this.rotationDeg = rotationDeg;
        }
    }

    private final List<BuildingShape> buildings = new ArrayList<>();
    private String selectedBuilding = "D02";
    private OnBuildingSelectedListener listener;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint greenPatchPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint roadBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint roadFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buildingBluePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buildingSelectedFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buildingSelectedStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buildingWhiteStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelLightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mapBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path clipPath = new Path();
    private final Path hexPath = new Path();
    private final RectF viewRect = new RectF();

    public DormMapView(Context context) {
        super(context);
        init();
    }

    public DormMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DormMapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        bgPaint.setColor(Color.parseColor("#F5F3EC"));
        bgPaint.setStyle(Paint.Style.FILL);

        greenPatchPaint.setColor(Color.parseColor("#E9EFE7"));
        greenPatchPaint.setStyle(Paint.Style.FILL);

        roadBorderPaint.setColor(Color.parseColor("#BFC9D6"));
        roadBorderPaint.setStyle(Paint.Style.STROKE);
        roadBorderPaint.setStrokeCap(Paint.Cap.ROUND);
        roadBorderPaint.setStrokeJoin(Paint.Join.ROUND);

        roadFillPaint.setColor(Color.parseColor("#DCE3EC"));
        roadFillPaint.setStyle(Paint.Style.STROKE);
        roadFillPaint.setStrokeCap(Paint.Cap.ROUND);
        roadFillPaint.setStrokeJoin(Paint.Join.ROUND);

        buildingBluePaint.setColor(Color.parseColor("#2563EB"));
        buildingBluePaint.setStyle(Paint.Style.FILL);

        buildingWhiteStrokePaint.setColor(Color.parseColor("#1D4ED8"));
        buildingWhiteStrokePaint.setStyle(Paint.Style.STROKE);
        buildingWhiteStrokePaint.setStrokeWidth(dp(0.8f));

        buildingSelectedFillPaint.setColor(Color.parseColor("#FFB340"));
        buildingSelectedFillPaint.setStyle(Paint.Style.FILL);

        buildingSelectedStrokePaint.setColor(Color.parseColor("#C2670A"));
        buildingSelectedStrokePaint.setStyle(Paint.Style.STROKE);
        buildingSelectedStrokePaint.setStrokeWidth(dp(1.8f));

        labelLightPaint.setColor(Color.WHITE);
        labelLightPaint.setTextAlign(Paint.Align.CENTER);
        labelLightPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        labelDarkPaint.setColor(Color.parseColor("#23272E"));
        labelDarkPaint.setTextAlign(Paint.Align.CENTER);
        labelDarkPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        mapBorderPaint.setColor(Color.parseColor("#E5E7EB"));
        mapBorderPaint.setStyle(Paint.Style.STROKE);
        mapBorderPaint.setStrokeWidth(dp(1f));

        // Populate exact Khu B Dormitory layout matching Figma design
        // D Cluster (top-left-center)
        buildings.add(new BuildingShape("D06", 0.320f, 0.055f, 0.408f, 0.125f));
        buildings.add(new BuildingShape("D05", 0.428f, 0.055f, 0.516f, 0.125f));
        buildings.add(new BuildingShape("D04", 0.300f, 0.258f, 0.358f, 0.312f));
        buildings.add(new BuildingShape("D03", 0.372f, 0.268f, 0.430f, 0.322f));
        buildings.add(new BuildingShape("D02", 0.443f, 0.222f, 0.518f, 0.302f));

        // B Cluster (top-right)
        buildings.add(new BuildingShape("B05", 0.668f, 0.042f, 0.782f, 0.102f));
        buildings.add(new BuildingShape("B04", 0.902f, 0.068f, 0.948f, 0.184f, false, true, 0f));
        buildings.add(new BuildingShape("B03", 0.672f, 0.250f, 0.782f, 0.308f));
        buildings.add(new BuildingShape("B02", 0.810f, 0.258f, 0.866f, 0.312f));
        buildings.add(new BuildingShape("B01", 0.890f, 0.264f, 0.944f, 0.316f));

        // C Cluster (bottom-left-center)
        buildings.add(new BuildingShape("C04", 0.306f, 0.616f, 0.358f, 0.672f));
        buildings.add(new BuildingShape("C03", 0.372f, 0.616f, 0.425f, 0.672f));
        buildings.add(new BuildingShape("C02", 0.466f, 0.634f, 0.520f, 0.688f));
        buildings.add(new BuildingShape("C01", 0.544f, 0.638f, 0.598f, 0.692f));
        buildings.add(new BuildingShape("C05", 0.320f, 0.792f, 0.388f, 0.854f));
        buildings.add(new BuildingShape("C06", 0.424f, 0.792f, 0.494f, 0.854f));

        // BA Cluster (bottom-right)
        buildings.add(new BuildingShape("BA3", 0.666f, 0.654f, 0.774f, 0.714f));
        buildings.add(new BuildingShape("BA2", 0.820f, 0.628f, 0.874f, 0.682f));
        buildings.add(new BuildingShape("BA1", 0.888f, 0.628f, 0.942f, 0.682f));
        buildings.add(new BuildingShape("BA5", 0.666f, 0.764f, 0.774f, 0.826f));
        buildings.add(new BuildingShape("BA4", 0.836f, 0.770f, 0.946f, 0.830f));

        // E Cluster (far left angled hexagons)
        buildings.add(new BuildingShape("E04", 0.155f, 0.185f, 0.235f, 0.285f, true, false, -26f));
        buildings.add(new BuildingShape("E03", 0.022f, 0.358f, 0.104f, 0.456f, true, false, 0f));
        buildings.add(new BuildingShape("E02", 0.022f, 0.452f, 0.104f, 0.550f, true, false, 0f));
        buildings.add(new BuildingShape("E01", 0.155f, 0.645f, 0.235f, 0.745f, true, false, 26f));
    }

    public void setOnBuildingSelectedListener(@Nullable OnBuildingSelectedListener listener) {
        this.listener = listener;
    }

    public void setSelectedBuilding(String code) {
        if (code != null && !code.equals(selectedBuilding)) {
            selectedBuilding = code;
            invalidate();
        }
    }

    public String getSelectedBuilding() {
        return selectedBuilding;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cornerRadius = dp(8f);
        viewRect.set(0, 0, w, h);
        clipPath.reset();
        clipPath.addRoundRect(viewRect, cornerRadius, cornerRadius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(clipPath);

        // Background parchment fill
        canvas.drawRect(0, 0, w, h, bgPaint);

        // Subtle landscaped courtyard patches
        canvas.drawRoundRect(new RectF(w * 0.635f, h * 0.390f, w * 0.860f, h * 0.550f), dp(4), dp(4), greenPatchPaint);
        canvas.drawCircle(w * 0.440f, h * 0.468f, Math.min(w, h) * 0.042f, greenPatchPaint);

        // Draw campus road network
        drawRoads(canvas, w, h);

        // Draw buildings
        for (BuildingShape b : buildings) {
            drawBuilding(canvas, b, w, h);
        }

        canvas.restore();

        // Subtle outer border
        canvas.drawRoundRect(new RectF(dp(0.5f), dp(0.5f), w - dp(0.5f), h - dp(0.5f)),
                cornerRadius, cornerRadius, mapBorderPaint);
    }

    private void drawRoads(Canvas canvas, float w, float h) {
        // Draw wider outline pass first, then lighter inner fill pass
        float mainRoadW = dp(6.5f);
        float subRoadW = dp(4.2f);

        drawRoadNetworkPass(canvas, w, h, roadBorderPaint, mainRoadW + dp(1.4f), subRoadW + dp(1.2f));
        drawRoadNetworkPass(canvas, w, h, roadFillPaint, mainRoadW, subRoadW);
    }

    private void drawRoadNetworkPass(Canvas canvas, float w, float h, Paint p, float mainW, float subW) {
        // Primary avenues
        p.setStrokeWidth(mainW);
        // Horizontal main avenues
        canvas.drawLine(w * 0.22f, h * 0.365f, w * 0.96f, h * 0.365f, p);
        canvas.drawLine(w * 0.22f, h * 0.570f, w * 0.96f, h * 0.570f, p);
        // Vertical main spines
        canvas.drawLine(w * 0.280f, h * 0.02f, w * 0.280f, h * 0.96f, p);
        canvas.drawLine(w * 0.620f, h * 0.02f, w * 0.620f, h * 0.87f, p);
        canvas.drawLine(w * 0.975f, h * 0.02f, w * 0.975f, h * 0.96f, p);

        // Bottom curved boulevard
        Path bottomCurve = new Path();
        bottomCurve.moveTo(w * 0.02f, h * 0.975f);
        bottomCurve.quadTo(w * 0.50f, h * 0.905f, w * 0.98f, h * 0.975f);
        canvas.drawPath(bottomCurve, p);

        // Secondary grid paths
        p.setStrokeWidth(subW);
        canvas.drawLine(w * 0.28f, h * 0.160f, w * 0.97f, h * 0.160f, p);
        canvas.drawLine(w * 0.28f, h * 0.468f, w * 0.62f, h * 0.468f, p);
        canvas.drawLine(w * 0.28f, h * 0.725f, w * 0.62f, h * 0.725f, p);
        canvas.drawLine(w * 0.62f, h * 0.738f, w * 0.97f, h * 0.738f, p);
        canvas.drawLine(w * 0.28f, h * 0.880f, w * 0.97f, h * 0.880f, p);

        // Internal verticals
        canvas.drawLine(w * 0.360f, h * 0.365f, w * 0.360f, h * 0.570f, p);
        canvas.drawLine(w * 0.440f, h * 0.160f, w * 0.440f, h * 0.880f, p);
        canvas.drawLine(w * 0.530f, h * 0.160f, w * 0.530f, h * 0.880f, p);
        canvas.drawLine(w * 0.800f, h * 0.160f, w * 0.800f, h * 0.365f, p);
        canvas.drawLine(w * 0.800f, h * 0.570f, w * 0.800f, h * 0.880f, p);
        canvas.drawLine(w * 0.878f, h * 0.365f, w * 0.878f, h * 0.570f, p);

        // Central roundabout
        canvas.drawCircle(w * 0.440f, h * 0.468f, Math.min(w, h) * 0.050f, p);

        // Left semi-circular plaza & radial E-cluster paths
        RectF outerArc = new RectF(w * 0.135f, h * 0.340f, w * 0.320f, h * 0.595f);
        canvas.drawArc(outerArc, 90f, 180f, false, p);
        RectF innerArc = new RectF(w * 0.175f, h * 0.395f, w * 0.285f, h * 0.540f);
        canvas.drawArc(innerArc, 90f, 180f, false, p);

        // Left diagonal connectors
        canvas.drawLine(w * 0.02f, h * 0.28f, w * 0.16f, h * 0.10f, p);
        canvas.drawLine(w * 0.16f, h * 0.10f, w * 0.28f, h * 0.16f, p);
        canvas.drawLine(w * 0.02f, h * 0.65f, w * 0.15f, h * 0.86f, p);
        canvas.drawLine(w * 0.15f, h * 0.86f, w * 0.28f, h * 0.88f, p);
        canvas.drawLine(w * 0.08f, h * 0.26f, w * 0.18f, h * 0.38f, p);
        canvas.drawLine(w * 0.08f, h * 0.66f, w * 0.18f, h * 0.55f, p);
    }

    private void drawBuilding(Canvas canvas, BuildingShape b, float w, float h) {
        float l = b.left * w;
        float t = b.top * h;
        float r = b.right * w;
        float bt = b.bottom * h;
        b.screenBounds.set(l, t, r, bt);

        boolean isSelected = b.code.equals(selectedBuilding);
        Paint fillPaint = isSelected ? buildingSelectedFillPaint : buildingBluePaint;
        Paint strokePaint = isSelected ? buildingSelectedStrokePaint : buildingWhiteStrokePaint;
        Paint textPaint = isSelected ? labelDarkPaint : labelLightPaint;

        float cx = (l + r) * 0.5f;
        float cy = (t + bt) * 0.5f;

        canvas.save();
        if (b.rotationDeg != 0f) {
            canvas.rotate(b.rotationDeg, cx, cy);
        }

        if (b.isHexagon) {
            float rx = (r - l) * 0.5f;
            float ry = (bt - t) * 0.5f;
            hexPath.reset();
            for (int i = 0; i < 6; i++) {
                double angle = Math.toRadians(60 * i);
                float px = cx + (float) (rx * Math.cos(angle));
                float py = cy + (float) (ry * Math.sin(angle));
                if (i == 0) hexPath.moveTo(px, py);
                else hexPath.lineTo(px, py);
            }
            hexPath.close();
            canvas.drawPath(hexPath, fillPaint);
            canvas.drawPath(hexPath, strokePaint);
        } else {
            float radius = dp(isSelected ? 3.5f : 2.5f);
            canvas.drawRoundRect(b.screenBounds, radius, radius, fillPaint);
            canvas.drawRoundRect(b.screenBounds, radius, radius, strokePaint);
        }

        // Draw crisp centered building code
        float boxHeight = bt - t;
        float boxWidth = r - l;
        float textSize = Math.min(boxHeight * 0.46f, boxWidth * 0.34f);
        if (b.isVerticalLabel) {
            textSize = Math.min(boxWidth * 0.55f, dp(8.5f));
        } else if (isSelected) {
            textSize = Math.max(textSize, dp(9.5f));
        }
        textSize = Math.max(dp(6.8f), Math.min(textSize, dp(10.5f)));
        textPaint.setTextSize(textSize);

        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baselineY = cy - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(b.code, cx, baselineY, textPaint);

        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = event.getX();
            float y = event.getY();
            float hitPad = dp(4f);
            for (BuildingShape b : buildings) {
                if (x >= b.screenBounds.left - hitPad && x <= b.screenBounds.right + hitPad
                        && y >= b.screenBounds.top - hitPad && y <= b.screenBounds.bottom + hitPad) {
                    selectedBuilding = b.code;
                    invalidate();
                    if (listener != null) {
                        listener.onBuildingSelected(b.code);
                    }
                    performClick();
                    return true;
                }
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
