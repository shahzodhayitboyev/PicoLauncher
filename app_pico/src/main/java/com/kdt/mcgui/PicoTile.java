package com.kdt.mcgui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatButton;
import androidx.core.graphics.drawable.DrawableCompat;

import git.artdeell.mojo.R;

/** Main menu tile: an icon of fixed size above a short label. */
public class PicoTile extends AppCompatButton {
    public PicoTile(Context context, AttributeSet attrs) {
        super(context, attrs);
        Drawable icon = getCompoundDrawables()[1];
        if(icon == null) return;
        icon = DrawableCompat.wrap(icon.mutate());
        DrawableCompat.setTint(icon, getCurrentTextColor());
        int size = getResources().getDimensionPixelSize(R.dimen._20sdp);
        icon.setBounds(0, 0, size, size);
        setCompoundDrawables(null, icon, null, null);
        setCompoundDrawablePadding(getResources().getDimensionPixelSize(R.dimen._3sdp));
    }

    /** Keeps the icon and label together in the middle of the tile. */
    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        post(this::centerContent);
    }

    private void centerContent() {
        Drawable icon = getCompoundDrawables()[1];
        if(icon == null || getLayout() == null) return;
        int lines = Math.min(getLineCount(), 2);
        int content = icon.getBounds().height() + getCompoundDrawablePadding() + lines * getLineHeight();
        int pad = Math.max(0, (getHeight() - content) / 2);
        setPadding(getPaddingLeft(), pad, getPaddingRight(), pad);
    }
}
