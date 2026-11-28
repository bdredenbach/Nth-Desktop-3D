package com.nth.desktop3d;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Read-only access to individual restored photos when the owner opens one in a viewer. */
public final class CardPhotoProvider extends ContentProvider {
    static File directory(Context context){return new File(context.getFilesDir(),"card-photos");}
    static Uri uri(Context context,String hash){
        return new Uri.Builder().scheme("content").authority(context.getPackageName()+".cardphotos").appendPath(hash).build();
    }
    private File file(Uri uri){
        String name=uri.getLastPathSegment();
        if(uri.getPathSegments().size()!=1||name==null||!name.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("Invalid photo");
        return new File(directory(getContext()),name);
    }
    static String imageType(File file)throws IOException {
        BitmapFactory.Options bounds=new BitmapFactory.Options();
        bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(file.getPath(),bounds);
        if(bounds.outWidth<1||bounds.outHeight<1||bounds.outMimeType==null)throw new IOException("Unreadable card photo");
        return bounds.outMimeType;
    }
    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri uri){try{return imageType(file(uri));}catch(IOException e){return null;}}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException {
        if(!"r".equals(mode))throw new FileNotFoundException("Read only");
        return ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){
        File photo=file(uri);
        String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor cursor=new MatrixCursor(columns);
        MatrixCursor.RowBuilder row=cursor.newRow();
        for(String column:columns)row.add(OpenableColumns.SIZE.equals(column)?photo.length():
            OpenableColumns.DISPLAY_NAME.equals(column)?"Card photo":null);
        return cursor;
    }
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
