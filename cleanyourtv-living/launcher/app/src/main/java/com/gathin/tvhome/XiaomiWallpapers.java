package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.BitmapFactory;
import android.util.AtomicFile;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Reads installed Gallery's public wallpaper resources; no access to its private output folder. */
final class XiaomiWallpapers {
    static final String PACKAGE = "com.mitv.gallery";
    static final String EXTRA_CHOICE = "wallpaper_local_choice";
    static final String EXTRA_LABEL = "wallpaper_picture_label";
    static final class Picture {
        final File file; final String label, source; final int width, height;
        Picture(File file, String label, String source, int width, int height) {
            this.file=file;this.label=label;this.source=source;this.width=width;this.height=height;
        }
        String choice() { return StaticWallpapers.PREFIX+file.getName(); }
    }
    private XiaomiWallpapers() { }

    static boolean wallpaperName(String name) {
        return name != null && name.matches("wallpaper_[1-5]");
    }

    static List<Picture> localCollection(Context context) {
        List<Picture> pictures=new ArrayList<>();int imported=0;
        for(File file:WallpaperRotation.images(StaticWallpapers.directory(context))){
            if(file.getName().matches("xiaomi-wallpaper_[1-5]_720p\\.jpg"))continue;
            if(StaticWallpapers.resolve(context,StaticWallpapers.PREFIX+file.getName())==null)continue;
            BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(file.getPath(),bounds);
            if(bounds.outWidth<=0||bounds.outHeight<=0)continue;
            String label=StaticWallpapers.label(context,file);
            if(file.getName().startsWith("import-"))label+=" "+(++imported);
            pictures.add(new Picture(file,label,file.getName(),bounds.outWidth,bounds.outHeight));
        }
        return pictures;
    }

    static List<Picture> load(Context context) throws Exception {
        Resources resources = context.getPackageManager().getResourcesForApplication(PACKAGE);
        List<Picture> result = new ArrayList<>();
        for (int number=1; number<=5; number++) {
            String name="wallpaper_"+number;
            int id=resources.getIdentifier(name,"raw",PACKAGE);
            if(id==0 || !wallpaperName(resources.getResourceEntryName(id))) continue;
            BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            try(InputStream input=resources.openRawResource(id)){BitmapFactory.decodeStream(input,null,bounds);}
            if(bounds.outWidth<=0||bounds.outHeight<=0)continue;
            File target=new File(StaticWallpapers.directory(context),"xiaomi-"+name+".jpg");
            if(!target.isFile()||target.length()==0)try(InputStream input=resources.openRawResource(id)){copy(input,target);}
            result.add(new Picture(target,name,"raw/"+name,bounds.outWidth,bounds.outHeight));
            Log.i("TvHome.WallpaperCatalog","wallpaper=raw/"+name+" "+bounds.outWidth+"x"+bounds.outHeight);
        }
        Log.i("TvHome.WallpaperCatalog","wallpapers="+result.size());
        return result;
    }

    private static void copy(InputStream input,File target) throws Exception {
        if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs())throw new java.io.IOException("Storage unavailable");
        AtomicFile atomic=new AtomicFile(target);FileOutputStream output=null;
        try {output=atomic.startWrite();StaticWallpapers.copy(input,output);atomic.finishWrite(output);}
        catch(Exception failure){if(output!=null)atomic.failWrite(output);throw failure;}
    }
}
