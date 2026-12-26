package com.gathin.tvhome;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.RotateDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Turns a settings screen around for a right-to-left language. The launcher does not declare supportsRtl, so Android moves
 * only the text: captions would end up against their buttons, and arrows on the wrong side.
 */
final class RtlRows {
    private RtlRows() {}

    /** Once per screen, before anything has the focus. Picture strips keep their order. */
    static void mirror(View view) {
        if (view instanceof HorizontalScrollView) return;
        view.setPadding(view.getPaddingRight(), view.getPaddingTop(), view.getPaddingLeft(), view.getPaddingBottom());
        if (view instanceof TextView) arrow((TextView) view);
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) mirror(group.getChildAt(i));
        if (!(group instanceof LinearLayout) || ((LinearLayout) group).getOrientation() != LinearLayout.HORIZONTAL) return;
        View[] children = new View[group.getChildCount()];
        for (int i = 0; i < children.length; i++) children[i] = group.getChildAt(i);
        group.removeAllViews();
        for (int i = children.length - 1; i >= 0; i--) {
            ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) children[i].getLayoutParams();
            // Not resolved yet, so a margin from the layout may still be only the start's or the end's.
            int left = Math.max(margins.leftMargin, margins.getMarginStart());
            int right = Math.max(margins.rightMargin, margins.getMarginEnd());
            margins.setMarginStart(0);
            margins.setMarginEnd(0);
            margins.setMargins(right, margins.topMargin, left, margins.bottomMargin);
            group.addView(children[i], margins);
        }
    }

    /** A row's arrow or switch goes to its left end, pointing the other way. */
    private static void arrow(TextView row) {
        Drawable end = row.getCompoundDrawablesRelative()[2];
        if (end == null) end = row.getCompoundDrawables()[2];
        if (end == null) return;
        RotateDrawable turned = new RotateDrawable();
        turned.setDrawable(end);
        turned.setFromDegrees(180f);
        turned.setToDegrees(180f);
        turned.setLevel(1);   // it turns only when its level changes
        row.setCompoundDrawablesRelative(null, null, null, null);
        row.setCompoundDrawablesWithIntrinsicBounds(turned, null, null, null);
    }
}
