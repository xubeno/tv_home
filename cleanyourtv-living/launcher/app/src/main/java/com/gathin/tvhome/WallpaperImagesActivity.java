package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Browses the app-owned static-wallpapers folder in the editor's visual style. */
public final class WallpaperImagesActivity extends Activity {
    private static final int OTHER_IMAGE=51;
    private static final int TEXT=0xfff3f6fa,MUTED=0xffa7b0be,BLUE=0xffb7d9ff;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final List<XiaomiWallpapers.Picture> pictures=new ArrayList<>();
    private final List<View> tiles=new ArrayList<>();
    private LinearLayout grid;
    private ImageView preview;
    private TextView name,details,status,count;
    private Button confirm;
    private int selected=-1,generation;
    private String restoredChoice;

    @Override protected void attachBaseContext(Context base){super.attachBaseContext(LauncherLocale.wrap(base));}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);restoredChoice=state==null?getIntent().getStringExtra(XiaomiWallpapers.EXTRA_CHOICE):state.getString("choice");build();
        worker.execute(()->{
            try{
                List<XiaomiWallpapers.Picture> loaded=XiaomiWallpapers.localCollection(this);
                List<Bitmap> thumbs=new ArrayList<>();
                for(XiaomiWallpapers.Picture p:loaded)thumbs.add(StaticWallpapers.thumbnail(p.file,400,225));
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    pictures.addAll(loaded);populate(thumbs);
                    count.setText(getString(R.string.wg_count,pictures.size()));
                    if(pictures.isEmpty()){status.setText(R.string.wg_empty);return;}
                    int index=0;for(int i=0;i<pictures.size();i++)if(pictures.get(i).choice().equals(restoredChoice))index=i;
                    select(index);
                });
            }catch(Exception|OutOfMemoryError failure){
                android.util.Log.w("TvHome.WallpaperCatalog","Static wallpaper folder unavailable",failure);
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())status.setText(R.string.wg_empty);});
            }
        });
    }

    private void build(){
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        LinearLayout root=column();root.setPadding(dp(40),dp(18),dp(40),dp(20));root.setBackgroundColor(0xff101318);setContentView(root);
        LinearLayout header=row();header.setGravity(Gravity.CENTER_VERTICAL);
        Button back=button(getString(R.string.wp_title),false);back.setId(R.id.wgBack);icon(back,R.drawable.wp_ic_arrow_left,getString(R.string.wp_title));back.setOnClickListener(v->finish());
        header.addView(back,new LinearLayout.LayoutParams(-2,dp(28)));
        TextView location=text(getString(R.string.wg_location),13,MUTED);location.setPadding(dp(20),0,0,0);header.addView(location,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(text(android.text.format.DateFormat.format("HH:mm",new java.util.Date()).toString(),13,MUTED));root.addView(header);
        root.addView(text(getString(R.string.wg_title),26,TEXT),space(-1,-2,16));
        root.addView(text(getString(R.string.wg_subtitle),13,MUTED),space(-1,-2,6));
        LinearLayout body=row();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout left=column();LinearLayout.LayoutParams leftLp=new LinearLayout.LayoutParams(0,-1,1.8f);leftLp.setMarginEnd(dp(28));leftLp.topMargin=dp(24);body.addView(left,leftLp);
        LinearLayout label=row();label.addView(text(getString(R.string.wg_collection),16,TEXT),new LinearLayout.LayoutParams(0,-2,1));count=text("",12,MUTED);label.addView(count);left.addView(label);
        ScrollView scroll=new ScrollView(this);scroll.setClipToPadding(false);scroll.setPadding(0,dp(12),0,dp(10));grid=column();scroll.addView(grid);left.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout right=column();LinearLayout.LayoutParams rightLp=new LinearLayout.LayoutParams(0,-1,1);rightLp.topMargin=dp(24);body.addView(right,rightLp);
        TextView previewLabel=text("",14,MUTED);icon(previewLabel,R.drawable.wp_ic_monitor,getString(R.string.wg_preview));right.addView(previewLabel);
        preview=new ImageView(this);preview.setId(R.id.wgPreview);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setBackground(round(0xff19212b,10,0));preview.setClipToOutline(true);right.addView(preview,space(-1,dp(166),12));
        LinearLayout caption=row();caption.setGravity(Gravity.CENTER_VERTICAL);
        name=text("",18,TEXT);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);caption.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        details=text("",12,MUTED);caption.addView(details);right.addView(caption,space(-1,-2,14));
        confirm=button(getString(R.string.wg_use),true);confirm.setId(R.id.wgConfirm);confirm.setEnabled(false);confirm.setAlpha(.45f);right.addView(confirm,space(-1,dp(44),16));
        confirm.setOnClickListener(v->{
            if(selected<0||selected>=pictures.size()||!confirm.isEnabled())return;
            XiaomiWallpapers.Picture p=pictures.get(selected);
            setResult(RESULT_OK,new Intent().putExtra(XiaomiWallpapers.EXTRA_CHOICE,p.choice()).putExtra(XiaomiWallpapers.EXTRA_LABEL,p.label));finish();
        });
        status=text(getString(R.string.wp_loading),12,MUTED);right.addView(status,space(-1,-2,12));
        LinearLayout footer=row();footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.addView(text(getString(R.string.wg_remote_hint),12,MUTED),new LinearLayout.LayoutParams(0,-2,1));
        Button other=button(getString(R.string.wg_other),false);other.setId(R.id.wgOther);icon(other,R.drawable.wp_ic_image_plus,getString(R.string.wg_other));other.setOnClickListener(v->other());footer.addView(other,new LinearLayout.LayoutParams(-2,dp(36)));root.addView(footer,space(-1,-2,12));
    }

    private void populate(List<Bitmap> thumbs){
        for(int i=0;i<pictures.size();i++){
            if(i%3==0)grid.addView(row(),space(-1,-2,i==0?0:14));
            LinearLayout line=(LinearLayout)grid.getChildAt(grid.getChildCount()-1);
            int index=i;LinearLayout tile=column();tile.setId(View.generateViewId());tile.setFocusable(true);tile.setClickable(true);
            tile.setPadding(dp(4),dp(4),dp(4),dp(4));tile.setBackground(tileBackground());
            tile.setContentDescription(pictures.get(i).label);
            ImageView thumb=new ImageView(this);thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);thumb.setImageBitmap(thumbs.get(i));thumb.setBackground(round(Color.TRANSPARENT,8,0));thumb.setClipToOutline(true);tile.addView(thumb,new LinearLayout.LayoutParams(-1,dp(78)));
            TextView title=text(pictures.get(i).label,13,TEXT);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(dp(3),dp(7),0,dp(2));tile.addView(title);
            tile.setOnClickListener(v->select(index));tile.setNextFocusRightId(i%3==2?R.id.wgConfirm:View.NO_ID);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i%3!=2)lp.setMarginEnd(dp(10));line.addView(tile,lp);tiles.add(tile);
        }
        if(!tiles.isEmpty()){
            for(int i=pictures.size()%3;i>0&&i<3;i++)((LinearLayout)grid.getChildAt(grid.getChildCount()-1)).addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            findViewById(R.id.wgBack).setNextFocusDownId(tiles.get(0).getId());findViewById(R.id.wgBack).setNextFocusRightId(tiles.get(0).getId());confirm.setNextFocusLeftId(tiles.get(0).getId());
        }
    }

    private void select(int index){
        selected=index;int ticket=++generation;XiaomiWallpapers.Picture p=pictures.get(index);
        confirm.setNextFocusLeftId(tiles.get(index).getId());
        for(int i=0;i<tiles.size();i++)tiles.get(i).setSelected(i==index);
        name.setText(p.label);details.setText(getString(R.string.wg_dimensions,p.width,p.height));confirm.setEnabled(false);confirm.setAlpha(.45f);
        worker.execute(()->{
            Bitmap image=null;try{image=StaticWallpapers.thumbnail(p.file,1000,600);}catch(RuntimeException|OutOfMemoryError ignored){}
            Bitmap decoded=image;runOnUiThread(()->{if(isFinishing()||isDestroyed()||ticket!=generation)return;preview.setImageBitmap(decoded);confirm.setEnabled(decoded!=null);confirm.setAlpha(decoded==null?.45f:1f);status.setText(decoded==null?R.string.wp_load_error:R.string.wg_confirm_hint);});
        });
    }

    private void other(){
        for(String action:new String[]{Intent.ACTION_OPEN_DOCUMENT,Intent.ACTION_GET_CONTENT}){
            Intent intent=new Intent(action).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            for(ResolveInfo info:getPackageManager().queryIntentActivities(intent,0)){
                if(info.activityInfo.name.contains("Stub")||info.activityInfo.name.contains("CTSDummy"))continue;
                try{startActivityForResult(intent.setClassName(info.activityInfo.packageName,info.activityInfo.name),OTHER_IMAGE);return;}
                catch(android.content.ActivityNotFoundException|SecurityException ignored){}
            }
        }
        android.widget.Toast.makeText(this,R.string.wp_no_picker,android.widget.Toast.LENGTH_LONG).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==OTHER_IMAGE&&result==RESULT_OK&&data!=null&&data.getData()!=null){setResult(RESULT_OK,data);finish();}}
    @Override protected void onSaveInstanceState(Bundle out){if(selected>=0)out.putString("choice",pictures.get(selected).choice());super.onSaveInstanceState(out);}
    @Override protected void onDestroy(){generation++;worker.shutdownNow();super.onDestroy();}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);return v;}
    private LinearLayout.LayoutParams space(int w,int h,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);p.topMargin=dp(top);return p;}
    private TextView text(String value,int size,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);return v;}
    private Button button(String value,boolean primary){Button b=new Button(this);b.setText(value);b.setTextSize(14);b.setAllCaps(false);b.setTextColor(primary?0xff152334:TEXT);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(10),0,dp(10),0);b.setStateListAnimator(null);b.setBackgroundTintList(null);StateListDrawable s=new StateListDrawable();s.addState(new int[]{android.R.attr.state_focused},round(primary?0xffcee5ff:0xff1d2a3a,9,BLUE));s.addState(new int[]{},round(primary?BLUE:Color.TRANSPARENT,9,0));b.setBackground(s);return b;}
    private StateListDrawable tileBackground(){StateListDrawable s=new StateListDrawable();s.addState(new int[]{android.R.attr.state_focused},round(Color.TRANSPARENT,11,0xffeef6ff));s.addState(new int[]{android.R.attr.state_selected},round(Color.TRANSPARENT,11,BLUE));s.addState(new int[]{},round(Color.TRANSPARENT,11,0));return s;}
    private GradientDrawable round(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(2),stroke);return d;}
    private void icon(TextView view,int id,String label){android.graphics.drawable.Drawable d=getDrawable(id);d.setBounds(0,0,dp(16),dp(16));android.text.SpannableString s=new android.text.SpannableString("\ufffc  "+label);s.setSpan(new android.text.style.ImageSpan(d),0,1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);view.setText(s);view.setContentDescription(label);}
}
