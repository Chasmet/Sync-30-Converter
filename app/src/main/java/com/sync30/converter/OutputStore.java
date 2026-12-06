package com.sync30.converter;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import java.io.*;

final class OutputStore {
 static String clean(String name){String n=name.replaceAll("[/\\\\\\p{Cntrl}]","_").trim();return n.isEmpty()||n.equals(".")||n.equals("..")?"file":n;}
 static Uri save(MainActivity c,File file,String name,String mime,Uri folder)throws Exception{
  if(!file.isFile()||file.length()==0)throw new IOException("Conversion produced an empty file");
  name=clean(name);
  Uri result=null;boolean media=false;
  try {
   if(folder!=null){
    Uri dir=DocumentsContract.buildDocumentUriUsingTree(folder,DocumentsContract.getTreeDocumentId(folder));
    result=DocumentsContract.createDocument(c.getContentResolver(),dir,mime,name);
   }else if(Build.VERSION.SDK_INT>=29){
    ContentValues values=new ContentValues();
    values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
    values.put(MediaStore.MediaColumns.MIME_TYPE,mime);
    values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Sync 30 Converter");
    values.put(MediaStore.MediaColumns.IS_PENDING,1);
    result=c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);media=true;
   }else throw new IOException("Choose a destination folder on Android 8/9");
   if(result==null)throw new IOException("Android could not create the destination file");
   try(InputStream in=new FileInputStream(file);OutputStream out=Converter.out(c,result)){Converter.copy(in,out);}
   if(media&&Build.VERSION.SDK_INT>=29){ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.IS_PENDING,0);if(c.getContentResolver().update(result,v,null,null)<1)throw new IOException("Cannot publish download");}
   return result;
  }catch(Exception e){
   if(result!=null)try{if(media)c.getContentResolver().delete(result,null,null);else DocumentsContract.deleteDocument(c.getContentResolver(),result);}catch(Exception ignored){}
   throw e;
  }
 }
}
