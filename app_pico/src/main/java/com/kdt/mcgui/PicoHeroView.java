package com.kdt.mcgui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.Arrays;

import git.artdeell.mojo.R;

/** Blocky 3D hero built from a 64x64 skin; drag to rotate. */
public class PicoHeroView extends View {
    private Bitmap mSkin, mWings;
    private final Bitmap mDefaultSkin;
    private final Paint mPaint = new Paint();
    private final Matrix mMatrix = new Matrix();
    private final Rect mSrc = new Rect();
    private final RectF mDst = new RectF();
    private float mYaw = -0.5f, mPitch = -0.17f, mLastX, mLastY;

    public PicoHeroView(Context context, AttributeSet attrs) {
        super(context, attrs);
        // Android 10+ da Paint standart holatda silliqlaydi va piksellar xiralashadi
        mPaint.setFilterBitmap(false);
        mPaint.setAntiAlias(false);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        mSkin = mDefaultSkin = BitmapFactory.decodeResource(getResources(), R.drawable.pico_skin, options);
    }

    /** Loads the skin of the current account. */
    public void refreshSkin() {
        git.artdeell.mojo.PicoApplication.sExecutorService.execute(() -> {
            Bitmap skin = PicoSkin.load();
            Bitmap wings = PicoSkin.loadWings();
            post(() -> {
                mWings = wings;
                mSkin = skin != null ? skin : mDefaultSkin;
                invalidate();
            });
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refreshSkin();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // Whole boxes are drawn far to near; visible faces of one box never overlap
        int[][] boxes = {
                {-4, -16, -4, 8, 8, 8, 0, 0},
                {-4, -8, -2, 8, 12, 4, 16, 16},
                {-8, -8, -2, 4, 12, 4, 40, 16},
                {4, -8, -2, 4, 12, 4, 32, 48},
                {-4, 4, -2, 4, 12, 4, 0, 16},
                {0, 4, -2, 4, 12, 4, 16, 48}
        };
        Arrays.sort(boxes, (a, b) -> Float.compare(depth(a), depth(b)));
        // Outer skin layer (hat, jacket, sleeves, trousers): texture position for each base part
        // Wings sit on the back: behind the body when the hero faces us, in front otherwise
        boolean backVisible = rotate(0, 0, -1)[2] > 0;
        if (!backVisible) wings(canvas);
        for (int[] b : boxes) {
            mGrow = 1f;
            box(canvas, b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]);
            int u = 0, v = 0;
            if (b[6] == 0 && b[7] == 0) u = 32;                                  // hat
            else if (b[6] == 16 && b[7] == 16) { u = 16; v = 32; }               // jacket
            else if (b[6] == 40) { u = 40; v = 32; }                             // right sleeve
            else if (b[6] == 32) { u = 48; v = 48; }                             // left sleeve
            else if (b[6] == 0) v = 32;                                          // right leg
            else v = 48;                                                         // left leg
            mGrow = 1.1f;
            box(canvas, b[0], b[1], b[2], b[3], b[4], b[5], u, v);
        }
        if (backVisible) wings(canvas);
    }

    /** Two spread elytra wings, hinged at the shoulders. */
    private void wings(Canvas canvas) {
        if (mWings == null) return;
        float scale = Math.min(getWidth() / 20f, getHeight() / 36f);
        float cos = (float) Math.cos(0.3), sin = (float) Math.sin(0.3);
        mPaint.setColorFilter(null);
        int k = mWings.getWidth() / 64;
        mSrc.set(36 * k, 2 * k, 46 * k, 22 * k);
        mDst.set(0, 0, 10, 20);
        for (int side = -1; side <= 1; side += 2) {
            // Texture column 0 is the outer edge, row 0 the shoulder
            float[] o = rotate(side * 6.5f, -8, -2.6f);
            float[] a = rotate(-side * cos, sin, 0), b = rotate(side * sin, cos, -0.12f);
            mMatrix.setValues(new float[]{
                    a[0] * scale, b[0] * scale, getWidth() / 2f + o[0] * scale,
                    a[1] * scale, b[1] * scale, getHeight() / 2f + o[1] * scale,
                    0, 0, 1});
            canvas.save();
            canvas.concat(mMatrix);
            canvas.drawBitmap(mWings, mSrc, mDst, mPaint);
            canvas.restore();
        }
    }

    private float depth(int[] b) {
        return rotate(b[0] + b[3] / 2f, b[1] + b[4] / 2f, b[2] + b[5] / 2f)[2];
    }

    private float mGrow = 1f, mCenterX, mCenterY, mCenterZ;

    private void box(Canvas c, int x, int y, int z, int w, int h, int d, int u, int v) {
        mCenterX = x + w / 2f;
        mCenterY = y + h / 2f;
        mCenterZ = z + d / 2f;
        face(c, x, y, z + d, 1, 0, 0, 0, 1, 0, 0, 0, 1, u + d, v + d, w, h);
        face(c, x + w, y, z, -1, 0, 0, 0, 1, 0, 0, 0, -1, u + 2 * d + w, v + d, w, h);
        face(c, x, y, z, 0, 0, 1, 0, 1, 0, -1, 0, 0, u, v + d, d, h);
        face(c, x + w, y, z + d, 0, 0, -1, 0, 1, 0, 1, 0, 0, u + d + w, v + d, d, h);
        face(c, x, y, z, 1, 0, 0, 0, 0, 1, 0, -1, 0, u + d, v, w, d);
        face(c, x, y + h, z + d, 1, 0, 0, 0, 0, -1, 0, 1, 0, u + d + w, v, w, d);
    }

    /** Draws one face as a single textured piece, so there are no seams between pixels. */
    private void face(Canvas canvas, int ox, int oy, int oz, int ux, int uy, int uz, int vx, int vy, int vz,
                      int nx, int ny, int nz, int tu, int tv, int w, int h) {
        float light = rotate(nx, ny, nz)[2];
        if (light <= 0) return;
        int shade = (int) (255 * Math.min(1f, 0.6f + 0.4f * light));
        mPaint.setColorFilter(new LightingColorFilter(Color.rgb(shade, shade, shade), 0));
        float scale = Math.min(getWidth() / 20f, getHeight() / 36f);
        float[] o = rotate(mCenterX + (ox - mCenterX) * mGrow, mCenterY + (oy - mCenterY) * mGrow, mCenterZ + (oz - mCenterZ) * mGrow);
        float[] a = rotate(ux * mGrow, uy * mGrow, uz * mGrow), b = rotate(vx * mGrow, vy * mGrow, vz * mGrow);
        mMatrix.setValues(new float[]{
                a[0] * scale, b[0] * scale, getWidth() / 2f + o[0] * scale,
                a[1] * scale, b[1] * scale, getHeight() / 2f + o[1] * scale,
                0, 0, 1});
        int k = mSkin.getWidth() / 64;   // HD skins have more texture pixels per unit
        mSrc.set(tu * k, tv * k, (tu + w) * k, (tv + h) * k);
        mDst.set(0, 0, w, h);
        canvas.save();
        canvas.concat(mMatrix);
        canvas.drawBitmap(mSkin, mSrc, mDst, mPaint);
        canvas.restore();
    }

    private float[] rotate(float x, float y, float z) {
        float cy = (float) Math.cos(mYaw), sy = (float) Math.sin(mYaw);
        float cp = (float) Math.cos(mPitch), sp = (float) Math.sin(mPitch);
        float rx = x * cy + z * sy, rz = -x * sy + z * cy;
        return new float[]{rx, y * cp - rz * sp, y * sp + rz * cp};
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
            mYaw += (event.getX() - mLastX) * 0.015f;
            mPitch = Math.max(-0.7f, Math.min(0.7f, mPitch - (event.getY() - mLastY) * 0.008f));
            invalidate();
        }
        mLastX = event.getX();
        mLastY = event.getY();
        return true;
    }
}
