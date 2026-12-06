package com.sync30.converter;

import android.net.Uri;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile;

final class ArchiveEngine {
 static final String[] FORMATS={"ZIP","7Z","TAR","TAR.GZ","GZ"};
 static boolean isArchive(String f){return Arrays.asList(FORMATS).contains(f);}
 static String safeName(MainActivity c,Uri u,Set<String> seen){String n=c.name(u).replaceAll("[/\\\\\\p{Cntrl}]","_");if(n.isEmpty()||n.equals(".")||n.equals(".."))n="file";String base=n;int i=1;while(!seen.add(n))n=(i++)+"-"+base;return n;}
 static File stage(MainActivity c,Uri u)throws Exception{File tmp=File.createTempFile("archive-",".tmp",c.getCacheDir());try(InputStream in=Converter.in(c,u);OutputStream out=new FileOutputStream(tmp)){Converter.copy(in,out);return tmp;}catch(Exception e){tmp.delete();throw e;}}
 static void create(MainActivity c,List<Uri> inputs,Uri target,String f)throws Exception{
  if(f.equals("ZIP")){Converter.zip(c,inputs,target);return;}
  if(f.equals("GZ")){if(inputs.size()!=1)throw new IOException("GZ requires exactly one file");try(InputStream in=Converter.in(c,inputs.get(0));GZIPOutputStream z=new GZIPOutputStream(Converter.out(c,target))){Converter.copy(in,z);}return;}
  Set<String> names=new HashSet<>();
  if(f.equals("7Z")){
   File temp=File.createTempFile("sync-",".7z",c.getCacheDir());
   try{try(SevenZOutputFile z=new SevenZOutputFile(temp)){for(Uri u:inputs){File staged=stage(c,u);try{SevenZArchiveEntry e=z.createArchiveEntry(staged,safeName(c,u,names));z.putArchiveEntry(e);try(InputStream i=new FileInputStream(staged)){byte[] b=new byte[65536];int n;while((n=i.read(b))!=-1)z.write(b,0,n);}z.closeArchiveEntry();}finally{staged.delete();}}}try(InputStream i=new FileInputStream(temp);OutputStream o=Converter.out(c,target)){Converter.copy(i,o);}}finally{temp.delete();}return;
  }
  if(f.equals("TAR")||f.equals("TAR.GZ")){
   try(OutputStream raw=Converter.out(c,target);OutputStream sink=f.equals("TAR.GZ")?new GZIPOutputStream(raw):raw;TarArchiveOutputStream tar=new TarArchiveOutputStream(sink,"UTF-8")){
    tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX);
    for(Uri u:inputs){File staged=stage(c,u);try{TarArchiveEntry e=new TarArchiveEntry(safeName(c,u,names));e.setSize(staged.length());tar.putArchiveEntry(e);try(InputStream i=new FileInputStream(staged)){Converter.copy(i,tar);}tar.closeArchiveEntry();}finally{staged.delete();}}
   }return;
  }
  throw new IOException("Unsupported archive output");
 }
}
