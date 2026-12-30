package com.k5web.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** 底部标签栏与返回键的小图标，纯 Canvas 画，不依赖 drawable 资源。 */
public class IconView extends View {
    public static final int HOME = 0, LIST = 1, GEAR = 2, GRID = 3, MORE = 4, BACK = 5, DOT = 6;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int kind;

    public IconView(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Theme.dp(c, 1.8f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(Theme.SUB);
    }

    public IconView kind(int k) {
        this.kind = k;
        return this;
    }

    public void tint(int color) {
        p.setColor(color);
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        super.onMeasure(w, h);
        int size = Theme.dp(getContext(), 22);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h);
        float cx = w / 2f, cy = h / 2f;
        float r = s * 0.34f;
        switch (kind) {
            case HOME: {
                Path path = new Path();
                path.moveTo(cx - r, cy - r * 0.15f);
                path.lineTo(cx, cy - r * 0.95f);
                path.lineTo(cx + r, cy - r * 0.15f);
                path.lineTo(cx + r, cy + r * 0.9f);
                path.lineTo(cx - r, cy + r * 0.9f);
                path.close();
                cv.drawPath(path, p);
                break;
            }
            case LIST: {
                float left = cx - r, right = cx + r * 0.9f;
                for (int i = -1; i <= 1; i++) {
                    float y = cy + i * r * 0.72f;
                    cv.drawCircle(left + s * 0.02f, y, s * 0.035f, p);
                    cv.drawLine(left + s * 0.12f, y, right, y, p);
                }
                break;
            }
            case GEAR: {
                cv.drawCircle(cx, cy, r * 0.55f, p);
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI / 3 * i;
                    float x1 = (float) (cx + Math.cos(a) * r * 0.62f);
                    float y1 = (float) (cy + Math.sin(a) * r * 0.62f);
                    float x2 = (float) (cx + Math.cos(a) * r * 0.95f);
                    float y2 = (float) (cy + Math.sin(a) * r * 0.95f);
                    cv.drawLine(x1, y1, x2, y2, p);
                }
                break;
            }
            case GRID: {
                float g = r * 0.32f;
                RectF a = new RectF(cx - g - r * 0.55f, cy - g - r * 0.55f, cx - g, cy - g);
                RectF b = new RectF(cx + g, cy - g - r * 0.55f, cx + g + r * 0.55f, cy - g);
                RectF c2 = new RectF(cx - g - r * 0.55f, cy + g, cx - g, cy + g + r * 0.55f);
                RectF d = new RectF(cx + g, cy + g, cx + g + r * 0.55f, cy + g + r * 0.55f);
                cv.drawRoundRect(a, 3, 3, p);
                cv.drawRoundRect(b, 3, 3, p);
                cv.drawRoundRect(c2, 3, 3, p);
                cv.drawRoundRect(d, 3, 3, p);
                break;
            }
            case MORE: {
                for (int i = -1; i <= 1; i++) {
                    cv.drawCircle(cx + i * r * 0.66f, cy, s * 0.055f, p);
                }
                break;
            }
            case BACK: {
                Path path = new Path();
                path.moveTo(cx + r * 0.35f, cy - r * 0.75f);
                path.lineTo(cx - r * 0.45f, cy);
                path.lineTo(cx + r * 0.35f, cy + r * 0.75f);
                cv.drawPath(path, p);
                break;
            }
            default: {
                cv.drawCircle(cx, cy, r * 0.3f, p);
                break;
            }
        }
    }
}
