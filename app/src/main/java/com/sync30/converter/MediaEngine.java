package com.sync30.converter;

import android.net.Uri;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import java.io.*;
import java.util.*;

final class MediaEngine {
 static final String[] AUDIO={"MP3","WAV","FLAC","M4A","AAC","OGG","OPUS","WMA","AIFF","AMR","AC3","MP2","AU","CAF","MKA"};
 static final String[] VIDEO={"MP4","MKV","AVI","MOV","WEBM","FLV","3GP","MPEG","TS","WMV","M4V","OGV"};
 static final String[] IMAGE={"JPG","PNG","WEBP","GIF","BMP","TIFF","ICO","TGA","PPM","PGM","PBM","JP2","AVIF"};
 static final Set<String> AUDIO_IN=new HashSet<>(Arrays.asList("mp3","wav","wave","flac","m4a","aac","ogg","oga","opus","wma","aiff","aif","aifc","amr","ac3","eac3","mp2","mpa","au","caf","mka","ape","alac","tta","wv","dts","m4b","ra","spx","voc"));
 static final Set<String> VIDEO_IN=new HashSet<>(Arrays.asList("mp4","mkv","avi","mov","webm","flv","3gp","3g2","mpeg","mpg","ts","mts","m2ts","wmv","m4v","ogv","vob","asf","rm","rmvb","f4v","mxf","divx","m2v","h264","hevc"));
 static final Set<String> IMAGE_IN=new HashSet<>(Arrays.asList("jpg","jpeg","png","webp","gif","bmp","tiff","tif","ico","tga","ppm","pgm","pbm","jp2","j2k","avif","heic","heif","apng","svg","psd","exr","hdr","dds","pcx","pnm"));
 static String extension(String name){int n=name.lastIndexOf('.');return n<0?"":name.substring(n+1).toLowerCase(Locale.ROOT);}
 static boolean isAudio(String mime,String name){return mime.startsWith("audio/")||AUDIO_IN.contains(extension(name));}
 static boolean isVideo(String mime,String name){return !isAudio(mime,name)&&(mime.startsWith("video/")||VIDEO_IN.contains(extension(name)));}
 static boolean isImage(String mime,String name){return mime.startsWith("image/")||IMAGE_IN.contains(extension(name));}
 static boolean contains(String[] list,String f){return Arrays.asList(list).contains(f);}
 static void add(List<String> args,String... more){Collections.addAll(args,more);}
 static void convert(MainActivity c,Uri src,Uri dst,String f)throws Exception{
  String original=extension(c.name(src));
  String suffix=original.matches("[a-z0-9]{1,8}")?"."+original:".bin";
  File input=File.createTempFile("sync-input-",suffix,c.getCacheDir());
  File output=File.createTempFile("sync-output-","."+f.toLowerCase(Locale.ROOT),c.getCacheDir());
  try {
   try(InputStream i=Converter.in(c,src);OutputStream o=new FileOutputStream(input)){Converter.copy(i,o);}
   if(input.length()==0)throw new IOException("Empty input");
   List<String> args=new ArrayList<>(Arrays.asList("-hide_banner","-loglevel","error","-nostdin","-y","-protocol_whitelist","file,pipe","-i",input.getAbsolutePath(),"-map_metadata","-1","-map_chapters","-1"));
   if(contains(AUDIO,f)){
    add(args,"-map","0:a:0","-vn","-sn","-dn","-ac","2","-ar","44100");
    switch(f){
     case "MP3":add(args,"-c:a","libmp3lame","-b:a","320k","-f","mp3");break;
     case "WAV":add(args,"-c:a","pcm_s16le","-f","wav");break;
     case "FLAC":add(args,"-c:a","flac","-compression_level","5","-f","flac");break;
     case "M4A":add(args,"-c:a","aac","-b:a","256k","-f","ipod");break;
     case "AAC":add(args,"-c:a","aac","-b:a","256k","-f","adts");break;
     case "OGG":add(args,"-c:a","libvorbis","-q:a","6","-f","ogg");break;
     case "OPUS":add(args,"-c:a","libopus","-b:a","160k","-ar","48000","-f","opus");break;
     case "WMA":add(args,"-c:a","wmav2","-b:a","192k","-ar","44100","-f","asf");break;
     case "AIFF":add(args,"-c:a","pcm_s16be","-f","aiff");break;
     case "AMR":add(args,"-c:a","libopencore_amrnb","-ar","8000","-ac","1","-b:a","12.2k","-f","amr");break;
     case "AC3":add(args,"-c:a","ac3","-b:a","192k","-f","ac3");break;
     case "MP2":add(args,"-c:a","mp2","-b:a","192k","-ar","48000","-f","mp2");break;
     case "AU":add(args,"-c:a","pcm_mulaw","-f","au");break;
     case "CAF":add(args,"-c:a","pcm_s16le","-f","caf");break;
     case "MKA":add(args,"-c:a","flac","-f","matroska");break;
    }
   }else if(contains(VIDEO,f)){
    add(args,"-map","0:v:0","-map","0:a:0?","-sn","-dn","-vf","scale=trunc(iw/2)*2:trunc(ih/2)*2","-pix_fmt","yuv420p");
    switch(f){
     case "MP4":case "M4V":add(args,"-c:v","libopenh264","-b:v","4000k","-c:a","aac","-b:a","192k","-movflags","+faststart","-f","mp4");break;
     case "MOV":add(args,"-c:v","mpeg4","-q:v","3","-c:a","aac","-b:a","192k","-f","mov");break;
     case "MKV":add(args,"-c:v","mpeg4","-q:v","3","-c:a","aac","-b:a","192k","-f","matroska");break;
     case "AVI":add(args,"-c:v","mpeg4","-q:v","3","-c:a","libmp3lame","-b:a","192k","-f","avi");break;
     case "WEBM":add(args,"-c:v","libvpx","-crf","15","-b:v","1500k","-deadline","good","-cpu-used","4","-c:a","libopus","-b:a","128k","-f","webm");break;
     case "FLV":add(args,"-c:v","flv","-q:v","3","-c:a","aac","-b:a","128k","-f","flv");break;
     case "3GP":add(args,"-c:v","mpeg4","-vf","scale=640:480:force_original_aspect_ratio=decrease:force_divisible_by=2","-q:v","4","-c:a","aac","-b:a","96k","-f","3gp");break;
     case "MPEG":add(args,"-c:v","mpeg2video","-q:v","3","-r","25","-c:a","mp2","-ar","48000","-b:a","192k","-f","mpeg");break;
     case "TS":add(args,"-c:v","mpeg2video","-q:v","3","-r","25","-c:a","mp2","-ar","48000","-b:a","192k","-f","mpegts");break;
     case "WMV":add(args,"-c:v","wmv2","-q:v","3","-c:a","wmav2","-ar","44100","-b:a","128k","-f","asf");break;
     case "OGV":add(args,"-c:v","libtheora","-q:v","7","-c:a","libvorbis","-q:a","4","-f","ogg");break;
    }
   }else if(contains(IMAGE,f)){
    add(args,"-map","0:v:0","-an","-sn","-dn");
    if(f.equals("GIF")){
     if(isVideo(c.mime(src),c.name(src))||original.equals("gif")||original.equals("apng"))add(args,"-vf","fps=12,scale=640:-2","-t","30");
     else add(args,"-vf","scale=640:-2","-frames:v","1");
     add(args,"-loop","0","-f","gif");
    }
    else{
     add(args,"-frames:v","1");
     switch(f){
      case "JPG":add(args,"-c:v","mjpeg","-q:v","2","-f","image2","-update","1");break;
      case "PNG":add(args,"-c:v","png","-f","image2","-update","1");break;
      case "WEBP":throw new IOException("WEBP must use Android bitmap encoder");
      case "BMP":add(args,"-c:v","bmp","-f","image2","-update","1");break;
      case "TIFF":add(args,"-c:v","tiff","-f","image2","-update","1");break;
      case "ICO":add(args,"-vf","scale=256:256:force_original_aspect_ratio=decrease,pad=256:256:(ow-iw)/2:(oh-ih)/2","-c:v","png","-pix_fmt","rgba","-f","ico");break;
      case "TGA":add(args,"-c:v","targa","-f","image2","-update","1");break;
      case "PPM":case "PGM":case "PBM":add(args,"-c:v",f.toLowerCase(Locale.ROOT),"-f","image2","-update","1");break;
      case "JP2":add(args,"-c:v","jpeg2000","-format","jp2","-f","image2","-update","1");break;
      case "AVIF":add(args,"-c:v","libaom-av1","-still-picture","1","-crf","25","-b:v","0","-cpu-used","6","-pix_fmt","yuv420p","-f","avif");break;
     }
    }
   }else throw new IOException("Unsupported media output: "+f);
   args.add(output.getAbsolutePath());
   FFmpegSession session=FFmpegKit.executeWithArguments(args.toArray(new String[0]));
   if((!ReturnCode.isSuccess(session.getReturnCode())||output.length()==0)&&(f.equals("MP4")||f.equals("M4V"))){int codec=args.indexOf("libopenh264");if(codec>=0){args.set(codec,"mpeg4");session=FFmpegKit.executeWithArguments(args.toArray(new String[0]));}}
   if(!ReturnCode.isSuccess(session.getReturnCode())||output.length()==0){
    String logs=session.getOutput();if(logs==null)logs="";String trace=session.getFailStackTrace();if(trace!=null&&!trace.isEmpty())logs+="\n"+trace;logs=logs.trim();if(logs.length()>2200)logs=logs.substring(logs.length()-2200);throw new IOException("FFmpeg "+session.getReturnCode()+": "+logs);
   }
   try(InputStream i=new FileInputStream(output);OutputStream o=Converter.out(c,dst)){Converter.copy(i,o);}
  } finally {input.delete();output.delete();}
 }
}
