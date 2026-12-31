package il.shopsearch.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

/** Full-screen picture: pinch or double-tap to zoom, drag to move. */
final class ZoomView extends ImageView {
    private static final float MAX = 6f;
    private final Matrix m = new Matrix();
    private final ScaleGestureDetector pinch;
    private final GestureDetector tap;
    private float zoom = 1, x, y;

    ZoomView(Context c) {
        super(c);
        setScaleType(ScaleType.MATRIX);
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) { zoomTo(zoom * d.getScaleFactor(), d.getFocusX(), d.getFocusY()); return true; }
        });
        tap = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTap(MotionEvent e) { zoomTo(zoom > 1.1f ? 1 : 2.5f, e.getX(), e.getY()); return true; }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) { x -= dx; y -= dy; apply(); return true; }
        });
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        // While zoomed, a drag moves the picture; otherwise it turns to the next one.
        getParent().requestDisallowInterceptTouchEvent(zoom > 1.02f || e.getPointerCount() > 1);
        pinch.onTouchEvent(e);
        if (!pinch.isInProgress()) tap.onTouchEvent(e);
        return true;
    }

    void reset(Bitmap b) { zoom = 1; x = y = 0; show(b); }

    /** Keeps the current zoom, so a sharper picture can replace the preview while he is looking. */
    void show(Bitmap b) { setImageBitmap(b); apply(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); apply(); }

    private void zoomTo(float z, float fx, float fy) {
        z = Math.max(1, Math.min(MAX, z));
        float k = z / zoom, cx = getWidth() / 2f, cy = getHeight() / 2f;
        x = (fx - cx) - (fx - cx - x) * k;
        y = (fy - cy) - (fy - cy - y) * k;
        zoom = z;
        apply();
    }

    private void apply() {
        if (getDrawable() == null || getWidth() == 0) return;
        float w = getDrawable().getIntrinsicWidth(), h = getDrawable().getIntrinsicHeight();
        float s = Math.min(getWidth() / w, getHeight() / h) * zoom;
        float mx = Math.max(0, (w * s - getWidth()) / 2), my = Math.max(0, (h * s - getHeight()) / 2);
        x = Math.max(-mx, Math.min(mx, x)); y = Math.max(-my, Math.min(my, y));
        m.setScale(s, s);
        m.postTranslate((getWidth() - w * s) / 2 + x, (getHeight() - h * s) / 2 + y);
        setImageMatrix(m);
    }
}
