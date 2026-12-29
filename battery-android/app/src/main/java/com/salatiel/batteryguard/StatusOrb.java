package com.salatiel.batteryguard;

import android.content.Context;
import android.graphics.*;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Random;

/** Decorative sphere; the text always reflects measured progress or a real value. */
final class StatusOrb extends FrameLayout {
    final TextView value, caption;
    private final int tint;
    private final float[] angle=new float[680], radius=new float[680], brightness=new float[680], pointSize=new float[680];
    private float phase;
    void setPhase(float phase){this.phase=phase;invalidate();}
    StatusOrb(Context context,int tint,String initial,String description){super(context);this.tint=tint;setWillNotDraw(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        Random random=new Random(327);for(int i=0;i<angle.length;i++){angle[i]=random.nextFloat()*360f;radius[i]=.91f+random.nextFloat()*.27f;brightness[i]=random.nextFloat();pointSize[i]=.004f+random.nextFloat()*.010f;}
        LinearLayout center=new LinearLayout(context);center.setOrientation(LinearLayout.VERTICAL);center.setGravity(Gravity.CENTER);value=new TextView(context);value.setText(initial);value.setTextSize(50);value.setTextColor(Color.WHITE);value.setGravity(Gravity.CENTER);center.addView(value);caption=new TextView(context);caption.setText(description);caption.setTextSize(12);caption.setTextColor(0xffb3b5bb);caption.setGravity(Gravity.CENTER);caption.setPadding(10,2,10,0);center.addView(caption);addView(center,new LayoutParams(-1,-2,Gravity.CENTER));
    }
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(getWidth(),getHeight())*.38f;Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);boolean green=tint==0xff27d45b, red=tint==0xffe15142;
        if(green||red){int glow=green?0xff007a32:0xff8b2729;int clear=green?0x00007a32:0x008b2729;p.setShader(new RadialGradient(cx,cy,r*1.33f,new int[]{clear,clear,glow,clear},new float[]{0f,.70f,.86f,1f},Shader.TileMode.CLAMP));p.setAlpha(85);canvas.drawCircle(cx,cy,r*1.33f,p);p.setShader(null);p.setAlpha(255);}
        int light=green?0xff123b26:red?0xff342124:0xff303236;int mid=green?0xff031b0c:red?0xff1b1114:0xff17181a;int dark=green?0xff010a04:0xff070809;
        p.setShader(new RadialGradient(cx-r*.33f,cy-r*.42f,r*1.9f,new int[]{light,mid,dark},new float[]{0f,.52f,1f},Shader.TileMode.CLAMP));canvas.drawCircle(cx,cy,r,p);p.setShader(null);
        if(green||red){for(int i=0;i<angle.length;i++){double a=Math.toRadians(angle[i]+phase*.33);float x=cx+(float)Math.cos(a)*radius[i]*r,y=cy+(float)Math.sin(a)*radius[i]*r;float bottom=(float)(.5+.5*Math.sin(a));p.setColor(tint);p.setAlpha((int)((green?60:45)*brightness[i]*(.3+.7*bottom)));p.setStyle(Paint.Style.FILL);canvas.drawCircle(x,y,Math.max(.4f,pointSize[i]*r),p);}p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,getResources().getDisplayMetrics().density));p.setColor(tint);p.setAlpha(green?38:85);canvas.drawCircle(cx,cy,r+2,p);}
        else if(tint==0xff696969){p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(getResources().getDisplayMetrics().density*5);p.setColor(0xffe4503c);p.setAlpha(210);canvas.drawArc(cx-r,cy-r,cx+r,cy+r,292+phase,25,false,p);p.setColor(0xff3ebcff);p.setAlpha(170);canvas.drawArc(cx-r-2,cy-r-2,cx+r+2,cy+r+2,120+phase,32,false,p);}
    }
}
