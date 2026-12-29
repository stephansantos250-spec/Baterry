package com.salatiel.batteryguard;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.AbsListView;
import android.widget.ScrollView;

final class Appearance {
    private Appearance() {}
    static boolean isGlass(Context c) { return c.getSharedPreferences("appearance",0).getBoolean("glass",false); }
    static int dp(Context c,int n) {return (int)(n*c.getResources().getDisplayMetrics().density+.5f);}
    private static GradientDrawable pill(int color,Context c){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,30));return d;}
    // Compact floating dock. Names remain available to screen readers, not drawn on screen.
    static LinearLayout navigation(Context c,boolean battery,Runnable switchPage){
        LinearLayout bar=new LinearLayout(c);bar.setGravity(Gravity.CENTER);bar.setPadding(dp(c,8),dp(c,5),dp(c,8),dp(c,5));
        GradientDrawable shell=pill(isGlass(c)?0xe72a3a52:0xf22a2d30,c);shell.setStroke(dp(c,1),0xff444d52);bar.setBackground(shell);bar.setElevation(dp(c,8));
        String[] labels={"Bateria","Antivírus"};
        for(int i=0;i<labels.length;i++){
            boolean selected=(i==0)==battery;int ink=selected?0xffb6e0ff:0xffb4bfc5;
            FrameLayout tab=new FrameLayout(c);tab.setClickable(true);tab.setFocusable(true);tab.setSelected(selected);tab.setContentDescription(labels[i]+(selected?", aba atual":""));
            GradientDrawable active=selected?pill(0xff285877,c):pill(0x00000000,c);
            tab.setBackground(new RippleDrawable(ColorStateList.valueOf(0x5533b3ff),active,pill(0xffffffff,c)));
            tab.setOnClickListener(v->{if(!selected)switchPage.run();});
            NavIcon glyph=new NavIcon(c,i,ink);glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tab.addView(glyph,new FrameLayout.LayoutParams(dp(c,25),dp(c,25),Gravity.CENTER));
            LinearLayout.LayoutParams item=new LinearLayout.LayoutParams(dp(c,60),dp(c,48));if(i>0)item.leftMargin=dp(c,6);bar.addView(tab,item);
        }
        return bar;
    }
    static FrameLayout wrapWithDock(Context c,View content,boolean battery,Runnable switchPage){
        FrameLayout holder=new FrameLayout(c);holder.addView(content,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout dock=navigation(c,battery,switchPage);FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-2,dp(c,58),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);p.bottomMargin=dp(c,10);holder.addView(dock,p);
        DockMotion motion=new DockMotion(dock);
        if(content instanceof ScrollView){((ScrollView)content).setOnScrollChangeListener((v,x,y,ox,oy)->motion.onScroll(y-oy,y==0));}
        else if(content instanceof AbsListView){((AbsListView)content).setOnScrollListener(new DockListListener(motion));}
        return holder;
    }
    interface BatteryTabListener { void select(int tab); }
    static LinearLayout batteryNavigation(Context c,int selected,BatteryTabListener listener){
        LinearLayout bar=new LinearLayout(c);bar.setGravity(Gravity.CENTER);bar.setPadding(dp(c,6),dp(c,5),dp(c,6),dp(c,5));
        GradientDrawable shell=pill(isGlass(c)?0xf029405a:0xff262d36,c);shell.setStroke(dp(c,1),0xff60798a);bar.setBackground(shell);bar.setElevation(dp(c,5));
        String[] names={"Bateria","Aplicativos","Ajustes"};
        for(int i=0;i<names.length;i++){final int which=i;android.widget.TextView t=new android.widget.TextView(c);t.setText(names[i]);t.setTextSize(13);t.setGravity(Gravity.CENTER);t.setTextColor(i==selected?0xffffffff:0xffc5d6df);t.setTypeface(null,i==selected?Typeface.BOLD:Typeface.NORMAL);t.setContentDescription(names[i]+(i==selected?", aba atual":""));t.setSelected(i==selected);t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x5533b3ff),pill(i==selected?0xff41677e:0x00000000,c),pill(0xffffffff,c)));t.setOnClickListener(v->{if(which!=selected)listener.select(which);});bar.addView(t,new LinearLayout.LayoutParams(0,dp(c,48),1));}
        return bar;
    }
    static FrameLayout wrapWithBatteryDock(Context c,View content,int selected,BatteryTabListener listener){
        FrameLayout holder=new FrameLayout(c);holder.addView(content,new FrameLayout.LayoutParams(-1,-1));LinearLayout dock=batteryNavigation(c,selected,listener);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-1,dp(c,58),Gravity.BOTTOM);p.setMargins(dp(c,4),0,dp(c,4),dp(c,8));holder.addView(dock,p);return holder;
    }
    static final class DockListListener implements AbsListView.OnScrollListener {
        final DockMotion motion;int previousPosition=-1,previousTop;
        DockListListener(DockMotion motion){this.motion=motion;}
        public void onScrollStateChanged(AbsListView view,int state){}
        public void onScroll(AbsListView view,int first,int visible,int total){
            View child=view.getChildAt(0);if(child==null){previousPosition=-1;return;}int top=child.getTop();
            if(previousPosition>=0){int delta=first==previousPosition?previousTop-top:(first>previousPosition?dp(view.getContext(),20):-dp(view.getContext(),20));motion.onScroll(delta,first==0&&top>=view.getPaddingTop());}
            previousPosition=first;previousTop=top;
        }
    }
    static final class DockMotion {
        final View dock;final int threshold;boolean hidden;int accumulated;
        DockMotion(View dock){this.dock=dock;threshold=dp(dock.getContext(),12);}
        void onScroll(int delta,boolean atTop){
            if(atTop){accumulated=0;show();return;}if(delta==0)return;
            if((accumulated>0&&delta<0)||(accumulated<0&&delta>0))accumulated=0;
            accumulated+=Math.max(-threshold*2,Math.min(threshold*2,delta));
            if(accumulated>=threshold){hide();accumulated=0;}else if(accumulated<=-threshold){show();accumulated=0;}
        }
        private void hide(){if(hidden)return;hidden=true;dock.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);dock.animate().cancel();dock.animate().translationY(dp(dock.getContext(),80)).alpha(0f).setDuration(180).start();}
        private void show(){if(!hidden)return;hidden=false;dock.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);dock.animate().cancel();dock.animate().translationY(0f).alpha(1f).setDuration(180).start();}
    }
    private static final class NavIcon extends View {
        private final int kind,color;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        NavIcon(Context c,int kind,int color){super(c);this.kind=kind;this.color=color;}
        @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.scale(getWidth()/24f,getHeight()/24f);p.setColor(color);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
            if(kind==0){c.drawRoundRect(6,5,18,21,2,2,p);c.drawLine(10,2,14,2,p);Path b=new Path();b.moveTo(13,8);b.lineTo(10,13);b.lineTo(13,13);b.lineTo(11,18);c.drawPath(b,p);}
            else{Path shield=new Path();shield.moveTo(12,2);shield.lineTo(20,5.5f);shield.lineTo(20,12);shield.cubicTo(20,17,16,20,12,22);shield.cubicTo(8,20,4,17,4,12);shield.lineTo(4,5.5f);shield.close();c.drawPath(shield,p);c.drawCircle(11,11,2.8f,p);c.drawLine(13,13,16,16,p);}
            c.restore();
        }
    }
}
