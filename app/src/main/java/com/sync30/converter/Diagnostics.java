package com.sync30.converter;

import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import com.arthenica.ffmpegkit.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

final class Diagnostics {
 static final String TAG="Sync30QA";
 static final class Result {
  int passed=0,failed=0;
  final StringBuilder report=new StringBuilder();
  void record(String name, Throwable problem){
   String line;
   if(problem==null){passed++;line="PASS "+name;}
   else{failed++;line="FAIL "+name+" | "+MainActivity.detail(problem);}
   report.append(line).append('\n');Log.i(TAG,line);
  }
  String finish(){return "PASS="+passed+" FAIL="+failed+"\n"+report;}
 }
 interface Task{void run()throws Exception;}
 static void test(Result r,String label,Task t){try{t.run();r.record(label,null);}catch(Exception|LinkageError|OutOfMemoryError e){r.record(label,e);}}
 static void ensure(boolean b,String message)throws IOException{if(!b)throw new IOException(message);}
 static void text(File file,String value)throws Exception{try(OutputStream o=new FileOutputStream(file)){o.write(value.getBytes(StandardCharsets.UTF_8));}}
 static void wave(File file)throws Exception{
  int rate=44100,samples=rate/2,bytes=samples*2;ByteBuffer b=ByteBuffer.allocate(44+bytes).order(ByteOrder.LITTLE_ENDIAN);
  b.put(new byte[]{82,73,70,70}).putInt(36+bytes).put(new byte[]{87,65,86,69,102,109,116,32}).putInt(16).putShort((short)1).putShort((short)1).putInt(rate).putInt(rate*2).putShort((short)2).putShort((short)16).put(new byte[]{100,97,116,97}).putInt(bytes);
  for(int i=0;i<samples;i++)b.putShort((short)(Math.sin(2*Math.PI*440*i/rate)*12000));
  try(OutputStream o=new FileOutputStream(file)){o.write(b.array());}
 }
 static void image(File file)throws Exception{
  Bitmap b=Bitmap.createBitmap(96,64,Bitmap.Config.ARGB_8888);
  try{Canvas c=new Canvas(b);c.drawColor(Color.BLUE);Paint p=new Paint();p.setColor(Color.YELLOW);c.drawCircle(48,32,20,p);try(OutputStream o=new FileOutputStream(file)){ensure(b.compress(Bitmap.CompressFormat.PNG,100,o),"PNG fixture");}}finally{b.recycle();}
 }
 static void ff(String... args)throws IOException{
  FFmpegSession s=FFmpegKit.executeWithArguments(args);
  if(!ReturnCode.isSuccess(s.getReturnCode()))throw new IOException("FFmpeg "+s.getReturnCode()+": "+s.getOutput()+" "+s.getFailStackTrace());
 }
 static void verifyMedia(File file)throws Exception{
  ensure(file.length()>16,"empty media");
  ff("-hide_banner","-loglevel","error","-nostdin","-threads","2","-i",file.getAbsolutePath(),"-map","0:v?","-map","0:a?","-f","null","-");
 }
 static File convert(MainActivity c,File dir,File input,String format)throws Exception{
  File target=new File(dir,input.getName()+"-test."+Converter.extension(format));
  if(target.exists()&&!target.delete())throw new IOException("Cannot reset test output");
  Converter.convert(c,Uri.fromFile(input),Uri.fromFile(target),format);
  ensure(target.isFile()&&target.length()>0,"empty conversion output");
  return target;
 }
 static void zipEntry(File f,String name)throws Exception{try(ZipFile z=new ZipFile(f)){ensure(z.getEntry(name)!=null,"missing "+name);}}
 static void delete(File f){File[] children=f.listFiles();if(children!=null)for(File x:children)delete(x);f.delete();}
 static String run(MainActivity c)throws Exception{
  Result r=new Result();File dir=new File(c.getCacheDir(),"qa-"+UUID.randomUUID());ensure(dir.mkdirs(),"create QA folder");
  try{
   File wav=new File(dir,"sample.wav"),png=new File(dir,"sample.png"),txt=new File(dir,"sample.txt"),csv=new File(dir,"sample.csv"),mp4=new File(dir,"sample.mp4");
   wave(wav);image(png);text(txt,"Sync 30 — conversion test\nBonjour / Hello / Hola\n");text(csv,"name,value\r\nalpha,42\r\n\"beta, gamma\",99\r\n");
   test(r,"FFmpeg native startup",()->ff("-version"));
   test(r,"Generate video fixture",()->{ff("-hide_banner","-loglevel","error","-y","-loop","1","-framerate","12","-i",png.getAbsolutePath(),"-i",wav.getAbsolutePath(),"-t","0.5","-c:v","mpeg4","-pix_fmt","yuv420p","-c:a","aac","-threads","2",mp4.getAbsolutePath());verifyMedia(mp4);});
   for(String f:MediaEngine.AUDIO)test(r,"WAV -> "+f,()->verifyMedia(convert(c,dir,wav,f)));
   for(String f:MediaEngine.VIDEO)test(r,"MP4 -> "+f,()->verifyMedia(convert(c,dir,mp4,f)));
   for(String f:MediaEngine.IMAGE)test(r,"PNG -> "+f,()->verifyMedia(convert(c,dir,png,f)));
   test(r,"MP4 -> MP3",()->verifyMedia(convert(c,dir,mp4,"MP3")));
   test(r,"MP4 -> GIF",()->verifyMedia(convert(c,dir,mp4,"GIF")));
   test(r,"SVG -> PNG",()->{File svg=new File(dir,"sample.svg");text(svg,"<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"96\" height=\"64\"><rect width=\"96\" height=\"64\" fill=\"blue\"/></svg>");verifyMedia(convert(c,dir,svg,"PNG"));});
   test(r,"TXT -> PDF -> TXT",()->{File pdf=convert(c,dir,txt,"PDF");String text=DocumentEngine.extract(c,Uri.fromFile(pdf));ensure(text.contains("Bonjour"),"PDF extraction mismatch");});
   test(r,"PDF -> DOCX",()->{File pdf=convert(c,dir,txt,"PDF");File doc=convert(c,dir,pdf,"DOCX");zipEntry(doc,"word/document.xml");ensure(DocumentEngine.extract(c,Uri.fromFile(doc)).contains("Bonjour"),"DOCX roundtrip mismatch");});
   test(r,"PDF -> all pages ZIP",()->{File pdf=convert(c,dir,txt,"PDF");zipEntry(convert(c,dir,pdf,"PDF_PAGES_ZIP"),"page-0001.png");});
   test(r,"PNG -> PDF",()->{File pdf=convert(c,dir,png,"PDF");ensure(pdf.length()>100,"invalid PDF");});
   for(String f:new String[]{"DOCX","ODT","HTML","RTF","EPUB","XML","JSON"})test(r,"TXT -> "+f,()->{
    File out=convert(c,dir,txt,f);switch(f){case "DOCX":zipEntry(out,"word/document.xml");break;case "ODT":zipEntry(out,"content.xml");break;case "EPUB":zipEntry(out,"OEBPS/body.xhtml");break;default:ensure(out.length()>10,"document too short");}
   });
   test(r,"CSV -> XLSX -> CSV",()->{File x=convert(c,dir,csv,"XLSX");zipEntry(x,"xl/worksheets/sheet1.xml");File back=convert(c,dir,x,"CSV");try(InputStream in=new FileInputStream(back)){ensure(DocumentEngine.read(in).contains("\"beta, gamma\",99"),"CSV roundtrip mismatch");}});
   test(r,"CSV -> JSON / TSV",()->{convert(c,dir,csv,"JSON");convert(c,dir,csv,"TSV");});
   for(String f:ArchiveEngine.FORMATS)test(r,"Archive "+f,()->{
    File out=new File(dir,"bundle."+Converter.extension(f));ArchiveEngine.create(c,f.equals("GZ")?Collections.singletonList(Uri.fromFile(txt)):Arrays.asList(Uri.fromFile(txt),Uri.fromFile(csv)),Uri.fromFile(out),f);ensure(out.length()>12,"archive too short");if(f.equals("ZIP"))zipEntry(out,"sample.txt");
    if(f.equals("GZ"))try(InputStream in=new GZIPInputStream(new FileInputStream(out))){ensure(DocumentEngine.read(in).contains("Bonjour"),"gzip mismatch");}
    if(f.equals("TAR")||f.equals("TAR.GZ"))try(InputStream raw=new FileInputStream(out);InputStream data=f.equals("TAR.GZ")?new GZIPInputStream(raw):raw;org.apache.commons.compress.archivers.tar.TarArchiveInputStream tar=new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(data)){ensure(tar.getNextEntry()!=null,"empty TAR");ensure(DocumentEngine.read(tar).contains("Bonjour"),"tar mismatch");}
    if(f.equals("7Z"))try(org.apache.commons.compress.archivers.sevenz.SevenZFile seven=new org.apache.commons.compress.archivers.sevenz.SevenZFile(out)){ensure(seven.getNextEntry()!=null,"empty 7Z");}
   });
   if(Build.VERSION.SDK_INT>=29)test(r,"Android Downloads save/read/delete",()->{
    File out=convert(c,dir,wav,"MP3");
    Uri uri=OutputStore.save(c,out,"Sync30-selftest-"+UUID.randomUUID()+".mp3","audio/mpeg",null);
    try(InputStream in=Converter.in(c,uri)){ensure(in.read()!=-1,"saved file empty");}finally{c.getContentResolver().delete(uri,null,null);}
   });
   test(r,"Reject malformed WAV",()->{File bad=new File(dir,"bad.wav");text(bad,"not a media file");boolean rejected=false;try{convert(c,dir,bad,"MP3");}catch(Exception e){rejected=true;}ensure(rejected,"malformed file was accepted");});
   test(r,"Resize JPG 3000x3000",()->{File out=new File(dir,"resized.jpg");ImageResizer.resize(c,Uri.fromFile(png),out,3000,3000,"JPG",95);int[] d=ImageResizer.dimensions(c,Uri.fromFile(out));ensure(d[0]==3000&&d[1]==3000,"wrong dimensions");});
   test(r,"Resize PNG proportional 192x128",()->{int h=ImageResizer.proportional(192,96,64);File out=new File(dir,"resize.png");ImageResizer.resize(c,Uri.fromFile(png),out,192,h,"PNG",100);int[] d=ImageResizer.dimensions(c,Uri.fromFile(out));ensure(d[0]==192&&d[1]==128,"aspect mismatch");});
   test(r,"Resize WEBP 50 percent",()->{File out=new File(dir,"resize.webp");ImageResizer.resize(c,Uri.fromFile(png),out,ImageResizer.percent(96,50),ImageResizer.percent(64,50),"WEBP",90);int[] d=ImageResizer.dimensions(c,Uri.fromFile(out));ensure(d[0]==48&&d[1]==32,"percent mismatch");});
   test(r,"Resize exact independent dimensions 81x121",()->{File out=new File(dir,"independent.png");ImageResizer.resize(c,Uri.fromFile(png),out,81,121,"PNG",100);int[] d=ImageResizer.dimensions(c,Uri.fromFile(out));ensure(d[0]==81&&d[1]==121,"independent mismatch");});
   test(r,"Reject invalid resize limits",()->{boolean rejected=false;try{ImageResizer.validate(8192,8192);}catch(IOException e){rejected=true;}ensure(rejected,"oversized accepted");rejected=false;try{ImageResizer.validate(0,100);}catch(IOException e){rejected=true;}ensure(rejected,"zero accepted");});
   test(r,"Resize source preserved",()->{int[] d=ImageResizer.dimensions(c,Uri.fromFile(png));ensure(d[0]==96&&d[1]==64,"original modified");});
   if(Build.VERSION.SDK_INT>=29)test(r,"Resize save to Android Downloads and verify dimensions",()->{File out=new File(dir,"export.png");ImageResizer.resize(c,Uri.fromFile(png),out,240,160,"PNG",100);Uri uri=OutputStore.save(c,out,"Sync30-resize-"+UUID.randomUUID()+".png","image/png",null);try{int[] d=ImageResizer.dimensions(c,uri);ensure(d[0]==240&&d[1]==160,"export dimensions mismatch");}finally{c.getContentResolver().delete(uri,null,null);}});
   return r.finish();
  }finally{delete(dir);}
 }
}
