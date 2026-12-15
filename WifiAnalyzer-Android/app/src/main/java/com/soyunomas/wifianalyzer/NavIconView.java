package com.soyunomas.wifianalyzer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Original outline icons for the existing five navigation destinations. */
final class NavIconView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int kind;
    NavIconView(Context context,int kind,int color){
        super(context);this.kind=kind;
        paint.setColor(color);paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.7f);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float size=Math.min(getWidth(),getHeight());
        c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/24f,size/24f);
        Path path=new Path();
        switch(kind){
            case 0:
                c.drawArc(2,5,22,22,225,90,false,paint);
                c.drawArc(6,9,18,21,225,90,false,paint);
                c.drawArc(10,13,14,17,210,120,false,paint);
                c.drawCircle(12,18,0.8f,paint);break;
            case 1:
                c.drawLine(3,20,21,20,paint);
                c.drawLine(6,17,6,11,paint);c.drawLine(12,17,12,4,paint);
                c.drawLine(18,17,18,8,paint);break;
            case 2:
                path.moveTo(2,13);path.lineTo(7,13);path.lineTo(10,5);
                path.lineTo(14,19);path.lineTo(17,11);path.lineTo(22,11);
                c.drawPath(path,paint);break;
            case 3:
                path.moveTo(12,3);path.lineTo(20,6);path.lineTo(20,12);
                path.quadTo(20,17,12,21);path.quadTo(4,17,4,12);
                path.lineTo(4,6);path.close();c.drawPath(path,paint);
                path.reset();path.moveTo(8,12);path.lineTo(11,15);path.lineTo(16,9);
                c.drawPath(path,paint);break;
            default:
                c.drawCircle(12,12,9,paint);c.drawLine(12,11,12,17,paint);
                c.drawCircle(12,7,0.7f,paint);break;
        }
        c.restore();
    }
}
