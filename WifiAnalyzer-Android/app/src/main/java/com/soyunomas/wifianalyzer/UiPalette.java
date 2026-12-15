package com.soyunomas.wifianalyzer;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;

/** Shared dark interface tokens. Coverage colours remain measurement-specific. */
final class UiPalette {
    static final int BG=0xFF101215, SURFACE=0xFF181A1F, SELECTED=0xFF202C43;
    static final int TEXT=0xFFEDF0F4, MUTED=0xFFA0A7B2, BLUE=0xFF6195FF;
    static final int CYAN=0xFF39CFDF, GREEN=0xFF42D4A0, AMBER=0xFFFFC44D;
    static final int BORDER=0xFF30343B, GRID=0xFF2A2D34, TRACK=0xFF343842, ICON=0xFFAAB3C1;
    private UiPalette(){}
    static GradientDrawable card(Context context,int fill,int radius){
        float density=context.getResources().getDisplayMetrics().density;
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(fill);bg.setCornerRadius(radius*density);
        bg.setStroke(Math.max(1,Math.round(density)),BORDER);
        return bg;
    }
}
