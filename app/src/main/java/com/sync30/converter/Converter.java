package com.sync30.converter;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.*;
import android.media.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.zip.*;

final class Converter {
 static String category(String f){if(MediaEngine.contains(MediaEngine.AUDIO,f))return "audio";if(MediaEngine.contains(MediaEngine.VIDEO,f))return "video";if(MediaEngine.contains(MediaEngine.IMAGE,f))return "image";if(f.equals("PDF_PAGES_ZIP"))return "document";if(f.equals("CSV")||f.equals("TSV")||f.equals("XLSX"))return "table";if(MediaEngine.contains(DocumentEngine.DOC,f))return "document";if(ArchiveEngine.isArchive(f))return "archive";return "other";}
 static String extension(String f){return f.equals("PDF_PAGES_ZIP")?"zip":f.toLowerCase(Locale.ROOT);}
 static List<String> allFormats(){LinkedHashSet<String> a=new LinkedHashSet<>();a.addAll(Arrays.asList(MediaEngine.AUDIO));a.addAll(Arrays.asList(MediaEngine.VIDEO));a.addAll(Arrays.asList(MediaEngine.IMAGE));a.addAll(Arrays.asList(DocumentEngine.DOC));a.addAll(Arrays.asList(DocumentEngine.TABLE));a.add("PDF_PAGES_ZIP");a.addAll(Arrays.asList(ArchiveEngine.FORMATS));return new ArrayList<>(a);}
 static List<String> formats(String mime,String name){
  String ext=MediaEngine.extension(name);LinkedHashSet<String> a=new LinkedHashSet<>();
  if(ext.equals("pdf")||mime.equals("application/pdf")){a.addAll(Arrays.asList("DOCX","TXT","HTML","ODT","RTF","EPUB","XML","JSON","PNG","JPG","PDF_PAGES_ZIP"));}
  else if(DocumentEngine.isDoc(mime,name)&&!MediaEngine.isImage(mime,name)){
   if(DocumentEngine.isTable(name))a.addAll(Arrays.asList(DocumentEngine.TABLE));
   a.addAll(Arrays.asList(DocumentEngine.DOC));
  } else if(MediaEngine.isAudio(mime,name)){a.addAll(Arrays.asList(MediaEngine.AUDIO));}
  else if(MediaEngine.isVideo(mime,name)){a.addAll(Arrays.asList(MediaEngine.VIDEO));a.addAll(Arrays.asList(MediaEngine.AUDIO));a.addAll(Arrays.asList("GIF","JPG","PNG","WEBP","BMP","TIFF"));}
  else if(MediaEngine.isImage(mime,name)){a.addAll(Arrays.asList(MediaEngine.IMAGE));a.add("PDF");}
  String original=ext.toUpperCase(Locale.ROOT);if(original.equals("JPEG"))original="JPG";if(original.equals("TIF"))original="TIFF";if(original.equals("MPG"))original="MPEG";a.remove(original);
  a.addAll(Arrays.asList(ArchiveEngine.FORMATS));return new ArrayList<>(a);
 }
 static String outputMime(String f){
 switch(f){
  case "JPG":return "image/jpeg";case "PNG":return "image/png";case "WEBP":return "image/webp";case "GIF":return "image/gif";case "BMP":return "image/bmp";case "TIFF":return "image/tiff";case "ICO":return "image/x-icon";case "TGA":return "image/x-tga";case "PPM":return "image/x-portable-pixmap";case "PGM":return "image/x-portable-graymap";case "PBM":return "image/x-portable-bitmap";case "JP2":return "image/jp2";case "AVIF":return "image/avif";
  case "PDF":return "application/pdf";case "DOCX":return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";case "ODT":return "application/vnd.oasis.opendocument.text";case "XLSX":return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";case "RTF":return "application/rtf";case "EPUB":return "application/epub+zip";case "TXT":return "text/plain";case "CSV":return "text/csv";case "TSV":return "text/tab-separated-values";case "HTML":return "text/html";case "JSON":return "application/json";case "XML":return "application/xml";
  case "MP3":return "audio/mpeg";case "WAV":return "audio/wav";case "FLAC":return "audio/flac";case "M4A":return "audio/mp4";case "AAC":return "audio/aac";case "OGG":return "audio/ogg";case "OPUS":return "audio/ogg";case "WMA":return "audio/x-ms-wma";case "AIFF":return "audio/x-aiff";case "AMR":return "audio/amr";case "AC3":return "audio/ac3";case "MP2":return "audio/mpeg";case "AU":return "audio/basic";case "CAF":return "audio/x-caf";case "MKA":return "audio/x-matroska";
  case "MP4":case "M4V":return "video/mp4";case "MKV":return "video/x-matroska";case "AVI":return "video/x-msvideo";case "MOV":return "video/quicktime";case "WEBM":return "video/webm";case "FLV":return "video/x-flv";case "3GP":return "video/3gpp";case "MPEG":return "video/mpeg";case "TS":return "video/mp2t";case "WMV":return "video/x-ms-wmv";case "OGV":return "video/ogg";
  case "ZIP":case "PDF_PAGES_ZIP":return "application/zip";case "7Z":return "application/x-7z-compressed";case "TAR":return "application/x-tar";case "GZ":case "TAR.GZ":return "application/gzip";default:return "application/octet-stream";
 }
 }
 static void convert(MainActivity c,Uri src,Uri dst,String f)throws Exception{
  String name=c.name(src),mime=c.mime(src),ext=MediaEngine.extension(name);
  if(ArchiveEngine.isArchive(f)){ArchiveEngine.create(c,Collections.singletonList(src),dst,f);return;}
  if(f.equals("WEBP")){File temp=File.createTempFile("sync-webp-",".png",c.getCacheDir());try{convert(c,src,Uri.fromFile(temp),"PNG");nativeImage(c,Uri.fromFile(temp),dst,"WEBP");}finally{temp.delete();}return;}
  if(ext.equals("pdf")||mime.equals("application/pdf")){
   if(f.equals("JPG")||f.equals("PNG")){nativeImage(c,src,dst,f);return;}
   DocumentEngine.convert(c,src,dst,f);return;
  }
  if(DocumentEngine.isDoc(mime,name)&&!MediaEngine.isImage(mime,name)){DocumentEngine.convert(c,src,dst,f);return;}
  if(MediaEngine.isImage(mime,name)){
   if(ext.equals("svg")||mime.equals("image/svg+xml")||ext.equals("heic")||ext.equals("heif")){
    File temp=File.createTempFile("sync-render-",".png",c.getCacheDir());
    try{
     if(ext.equals("svg")||mime.equals("image/svg+xml")){
      com.caverock.androidsvg.SVG svg;try(InputStream i=in(c,src)){svg=com.caverock.androidsvg.SVG.getFromInputStream(i);}
      float w=svg.getDocumentWidth(),h=svg.getDocumentHeight();if(!(w>0&&h>0)){w=1024;h=1024;}float scale=Math.min(1f,2048f/Math.max(w,h));int width=Math.max(1,(int)(w*scale)),height=Math.max(1,(int)(h*scale));
      Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
      try{svg.setDocumentWidth(width);svg.setDocumentHeight(height);svg.renderToCanvas(new Canvas(bitmap));try(OutputStream o=new FileOutputStream(temp)){if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,o))throw new IOException("SVG render failed");}}finally{bitmap.recycle();}
     }else{
      BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;try(InputStream i=in(c,src)){BitmapFactory.decodeStream(i,null,opt);}if((long)opt.outWidth*opt.outHeight>25000000L)throw new IOException("Image exceeds 25 megapixels");opt.inJustDecodeBounds=false;Bitmap b;try(InputStream i=in(c,src)){b=BitmapFactory.decodeStream(i,null,opt);}if(b==null){if(f.equals("PDF")){MediaEngine.convert(c,src,Uri.fromFile(temp),"PNG");nativeImage(c,Uri.fromFile(temp),dst,f);}else MediaEngine.convert(c,src,dst,f);return;}try{try(OutputStream o=new FileOutputStream(temp)){b.compress(Bitmap.CompressFormat.PNG,100,o);}}finally{b.recycle();}
     }
     if(f.equals("PDF"))nativeImage(c,Uri.fromFile(temp),dst,f);else MediaEngine.convert(c,Uri.fromFile(temp),dst,f);
    }finally{temp.delete();}return;
   }
   if(f.equals("PDF")){
    if(Arrays.asList("jpg","jpeg","png","webp","bmp","gif").contains(ext)){nativeImage(c,src,dst,f);return;}
    File temp=File.createTempFile("sync-render-",".png",c.getCacheDir());try{MediaEngine.convert(c,src,Uri.fromFile(temp),"PNG");nativeImage(c,Uri.fromFile(temp),dst,"PDF");}finally{temp.delete();}return;
   }
  }
  if(MediaEngine.isAudio(mime,name)||MediaEngine.isVideo(mime,name)||MediaEngine.isImage(mime,name)){MediaEngine.convert(c,src,dst,f);return;}
  throw new IOException("Unsupported input/output combination");
 }
 static InputStream in(MainActivity c,Uri u)throws IOException{if("file".equals(u.getScheme()))return new FileInputStream(u.getPath());InputStream i=c.getContentResolver().openInputStream(u);if(i==null)throw new IOException("Cannot read input");return i;}
 static OutputStream out(MainActivity c,Uri u)throws IOException{if("file".equals(u.getScheme()))return new FileOutputStream(u.getPath());OutputStream o=c.getContentResolver().openOutputStream(u,"w");if(o==null)throw new IOException("Cannot write output");return o;}
 static void copy(InputStream i,OutputStream o)throws IOException{byte[] b=new byte[65536];int n;while((n=i.read(b))!=-1)o.write(b,0,n);}
 static void zip(MainActivity c,List<Uri> inputs,Uri u)throws Exception{try(ZipOutputStream z=new ZipOutputStream(out(c,u))){Set<String> used=new HashSet<>();for(Uri item:inputs){String base=c.name(item).replaceAll("[/\\\\]","_");if(base.equals(".")||base.equals("..")||base.isEmpty())base="file";String n=base;int k=1;while(!used.add(n))n=(k++)+"-"+base;z.putNextEntry(new ZipEntry(n));try(InputStream i=in(c,item)){copy(i,z);}z.closeEntry();}}}
 static void nativeImage(MainActivity c,Uri src,Uri dst,String f)throws Exception{
 String n=c.name(src).toLowerCase(Locale.ROOT), m=c.mime(src);
 if(f.equals("PDF")&&(m.startsWith("text/")||n.matches(".*\\.(txt|csv|md|log)$"))){textPdf(c,src,dst);return;}
 Bitmap b;
 if(m.equals("application/pdf")||n.endsWith(".pdf")){try(ParcelFileDescriptor fd=c.getContentResolver().openFileDescriptor(src,"r");PdfRenderer pdf=new PdfRenderer(fd)){if(pdf.getPageCount()<1)throw new IOException("Empty PDF");try(PdfRenderer.Page page=pdf.openPage(0)){float scale=Math.min(2f,2400f/Math.max(page.getWidth(),page.getHeight()));b=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);b.eraseColor(Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);}}}
 else {BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;try(InputStream i=in(c,src)){BitmapFactory.decodeStream(i,null,opt);}if(opt.outWidth<=0||opt.outHeight<=0)throw new IOException("Unsupported image");if((long)opt.outWidth*opt.outHeight>25000000L)throw new IOException("Image exceeds 25 megapixels");opt.inJustDecodeBounds=false;try(InputStream i=in(c,src)){b=BitmapFactory.decodeStream(i,null,opt);}if(b==null)throw new IOException("Unsupported image");}
 try{if(f.equals("PDF")){PdfDocument p=new PdfDocument();try(OutputStream o=out(c,dst)){PdfDocument.Page page=p.startPage(new PdfDocument.PageInfo.Builder(b.getWidth(),b.getHeight(),1).create());page.getCanvas().drawColor(Color.WHITE);page.getCanvas().drawBitmap(b,0,0,null);p.finishPage(page);p.writeTo(o);}finally{p.close();}}else{if(f.equals("JPG")&&b.hasAlpha()){Bitmap flat=Bitmap.createBitmap(b.getWidth(),b.getHeight(),Bitmap.Config.ARGB_8888);Canvas cv=new Canvas(flat);cv.drawColor(Color.WHITE);cv.drawBitmap(b,0,0,null);b.recycle();b=flat;}Bitmap.CompressFormat type=f.equals("JPG")?Bitmap.CompressFormat.JPEG:f.equals("PNG")?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.WEBP;try(OutputStream o=out(c,dst)){if(!b.compress(type,90,o))throw new IOException("Encoding failed");}}}finally{b.recycle();}
 }
 static void textPdf(MainActivity c,Uri src,Uri dst)throws Exception{PdfDocument p=new PdfDocument();try(BufferedReader r=new BufferedReader(new InputStreamReader(in(c,src),java.nio.charset.StandardCharsets.UTF_8));OutputStream o=out(c,dst)){Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setTextSize(12);int pn=1,y=45;PdfDocument.Page page=p.startPage(new PdfDocument.PageInfo.Builder(595,842,pn).create());String line;while((line=r.readLine())!=null){if(line.isEmpty())line=" ";while(!line.isEmpty()){if(y>800){p.finishPage(page);page=p.startPage(new PdfDocument.PageInfo.Builder(595,842,++pn).create());y=45;}int count=Math.max(1,paint.breakText(line,true,515,null));page.getCanvas().drawText(line.substring(0,count),40,y,paint);line=line.substring(count);y+=17;}}p.finishPage(page);p.writeTo(o);}finally{p.close();}}
 static void remux(MainActivity c,Uri src,Uri dst,String fmt)throws Exception{MediaExtractor e=new MediaExtractor();File tmp=File.createTempFile("mux",".mp4",c.getCacheDir());MediaMuxer mux=null;boolean started=false;try{e.setDataSource(c,src,null);mux=new MediaMuxer(tmp.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);Map<Integer,Integer> map=new HashMap<>();boolean video=false;for(int i=0;i<e.getTrackCount();i++){MediaFormat f=e.getTrackFormat(i);String m=f.getString(MediaFormat.KEY_MIME);if(m==null)continue;if(fmt.equals("M4A")&&!m.equals("audio/mp4a-latm"))continue;if(fmt.equals("MP4")&&!Arrays.asList("audio/mp4a-latm","video/avc","video/hevc","video/mp4v-es").contains(m))continue;int t=mux.addTrack(f);map.put(i,t);e.selectTrack(i);if(m.startsWith("video/"))video=true;}if(map.isEmpty()||(fmt.equals("MP4")&&!video))throw new IOException("No compatible track; remux only, not re-encoding");mux.start();started=true;ByteBuffer b=ByteBuffer.allocate(16*1024*1024);MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();while(true){int t=e.getSampleTrackIndex();if(t<0)break;b.clear();int size=e.readSampleData(b,0);if(size<0)break;info.set(0,size,e.getSampleTime(),(e.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);mux.writeSampleData(map.get(t),b,info);e.advance();}mux.stop();started=false;mux.release();mux=null;try(InputStream i=new FileInputStream(tmp);OutputStream o=out(c,dst)){copy(i,o);}}finally{if(mux!=null){if(started)try{mux.stop();}catch(Exception ignored){}mux.release();}e.release();tmp.delete();}}
 static void wav(MainActivity c,Uri src,Uri dst)throws Exception{MediaExtractor e=new MediaExtractor();MediaCodec codec=null;File raw=File.createTempFile("pcm",".raw",c.getCacheDir());int rate=0,channels=0;long bytes=0;try{e.setDataSource(c,src,null);MediaFormat f=null;for(int i=0;i<e.getTrackCount();i++){MediaFormat q=e.getTrackFormat(i);String m=q.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("audio/")){e.selectTrack(i);f=q;break;}}if(f==null)throw new IOException("No audio track");rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);f.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);codec=MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));codec.configure(f,null,null,0);codec.start();boolean inputEnd=false,outputEnd=false;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long last=SystemClockCompat.now();try(OutputStream pcm=new BufferedOutputStream(new FileOutputStream(raw))){while(!outputEnd){if(SystemClockCompat.now()-last>30000)throw new IOException("Decoder timeout");if(!inputEnd){int idx=codec.dequeueInputBuffer(10000);if(idx>=0){ByteBuffer b=codec.getInputBuffer(idx);b.clear();int n=e.readSampleData(b,0);if(n<0){codec.queueInputBuffer(idx,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}else{codec.queueInputBuffer(idx,0,n,e.getSampleTime(),0);e.advance();}last=SystemClockCompat.now();}}int idx=codec.dequeueOutputBuffer(info,10000);if(idx==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat o=codec.getOutputFormat();rate=o.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=o.getInteger(MediaFormat.KEY_CHANNEL_COUNT);if(o.containsKey(MediaFormat.KEY_PCM_ENCODING)&&o.getInteger(MediaFormat.KEY_PCM_ENCODING)!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException("Unsupported PCM encoding");}else if(idx>=0){if(info.size>0){ByteBuffer b=codec.getOutputBuffer(idx);b.position(info.offset);b.limit(info.offset+info.size);byte[] chunk=new byte[info.size];b.get(chunk);pcm.write(chunk);bytes+=chunk.length;if(bytes>0xffffff00L)throw new IOException("WAV exceeds 4 GB");}outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(idx,false);last=SystemClockCompat.now();}}}try(OutputStream o=out(c,dst);InputStream i=new FileInputStream(raw)){ByteBuffer header=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);header.put(new byte[]{82,73,70,70}).putInt((int)(36+bytes)).put(new byte[]{87,65,86,69,102,109,116,32}).putInt(16).putShort((short)1).putShort((short)channels).putInt(rate).putInt(rate*channels*2).putShort((short)(channels*2)).putShort((short)16).put(new byte[]{100,97,116,97}).putInt((int)bytes);o.write(header.array());copy(i,o);}}finally{if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}e.release();raw.delete();}}
 static class SystemClockCompat {static long now(){return android.os.SystemClock.elapsedRealtime();}}
}
