package com.sync30.converter;

import android.graphics.*;
import android.net.Uri;
import java.io.*;

final class ImageResizer {
 static final int MAX_SIDE=8192;
 static final long MAX_PIXELS=25000000L;
 static int[] dimensions(MainActivity c,Uri uri)throws Exception{
  BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
  try(InputStream in=Converter.in(c,uri)){BitmapFactory.decodeStream(in,null,o);}
  if(o.outWidth<1||o.outHeight<1)throw new IOException("Unsupported image");
  int orientation=orientation(c,uri);
  return orientation>=5&&orientation<=8?new int[]{o.outHeight,o.outWidth}:new int[]{o.outWidth,o.outHeight};
 }
 static int orientation(MainActivity c,Uri u){try(InputStream in=Converter.in(c,u)){return new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);}catch(Exception e){return 1;}}
 static Bitmap decode(MainActivity c,Uri u,int desired)throws Exception{
  BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
  try(InputStream in=Converter.in(c,u)){BitmapFactory.decodeStream(in,null,o);}
  if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Unsupported image");
  int sample=1;while((long)(o.outWidth/sample)*(o.outHeight/sample)>MAX_PIXELS||Math.max(o.outWidth,o.outHeight)/sample>Math.max(1,desired)*2L)sample*=2;
  o.inSampleSize=sample;o.inJustDecodeBounds=false;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
  Bitmap b;try(InputStream in=Converter.in(c,u)){b=BitmapFactory.decodeStream(in,null,o);}
  if(b==null)throw new IOException("Cannot decode image");
  int ex=orientation(c,u);Matrix m=new Matrix();
  switch(ex){case 2:m.setScale(-1,1);break;case 3:m.setRotate(180);break;case 4:m.setScale(1,-1);break;case 5:m.setRotate(90);m.postScale(-1,1);break;case 6:m.setRotate(90);break;case 7:m.setRotate(-90);m.postScale(-1,1);break;case 8:m.setRotate(-90);break;}
  if(!m.isIdentity()){Bitmap rotated=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);if(rotated!=b)b.recycle();b=rotated;}
  return b;
 }
 static int proportional(int value,int sourceA,int sourceB){return (int)Math.min(Integer.MAX_VALUE,Math.max(1L,Math.round((double)value*sourceB/sourceA)));}
 static int percent(int source,int value){return proportional(value,100,source);}
 static void validate(int w,int h)throws IOException{if(w<1||h<1||w>MAX_SIDE||h>MAX_SIDE||(long)w*h>MAX_PIXELS)throw new IOException("Dimensions: 1–8192 px, maximum 25 megapixels");}
 static void resize(MainActivity c,Uri source,File target,int w,int h,String format,int quality)throws Exception{
  validate(w,h);
  Bitmap original=decode(c,source,Math.max(w,h)),out=null;
  try{
   if(format.equals("JPG")){
    out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(out);canvas.drawColor(Color.WHITE);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    canvas.drawBitmap(original,null,new Rect(0,0,w,h),p);
   }else out=Bitmap.createScaledBitmap(original,w,h,true);
   Bitmap.CompressFormat type=format.equals("JPG")?Bitmap.CompressFormat.JPEG:format.equals("WEBP")?Bitmap.CompressFormat.WEBP:Bitmap.CompressFormat.PNG;
   try(OutputStream stream=new FileOutputStream(target)){if(!out.compress(type,quality,stream))throw new IOException("Image encoding failed");}
  }finally{if(out!=null&&out!=original)out.recycle();original.recycle();}
  BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(target.getAbsolutePath(),bounds);
  if(bounds.outWidth!=w||bounds.outHeight!=h)throw new IOException("Output dimensions mismatch");
 }
}
