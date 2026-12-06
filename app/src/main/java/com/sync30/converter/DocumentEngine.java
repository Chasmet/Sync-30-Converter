package com.sync30.converter;

import android.net.Uri;
import android.graphics.*;
import android.graphics.pdf.*;
import android.os.ParcelFileDescriptor;
import android.text.Html;
import android.util.Xml;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import org.xmlpull.v1.XmlPullParser;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

final class DocumentEngine {
 static final String[] DOC={"PDF","TXT","DOCX","ODT","HTML","RTF","EPUB","XML","JSON"};
 static final String[] TABLE={"CSV","TSV","XLSX","JSON"};
 static final Set<String> IN=new HashSet<>(Arrays.asList("pdf","txt","md","log","csv","tsv","json","xml","html","htm","docx","odt","epub","pptx","xlsx"));
 static final int LIMIT=16*1024*1024;
 static boolean isDoc(String mime,String name){return IN.contains(MediaEngine.extension(name))||mime.startsWith("text/")||mime.equals("application/pdf")||mime.equals("application/json")||mime.equals("application/xml");}
 static boolean isTable(String n){return Arrays.asList("csv","tsv","json","xlsx").contains(MediaEngine.extension(n));}
 static String read(InputStream i)throws IOException{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[8192];int k;while((k=i.read(b))!=-1){if(o.size()+k>LIMIT)throw new IOException("Document exceeds 16 MB text limit");o.write(b,0,k);}return new String(o.toByteArray(),StandardCharsets.UTF_8);}
 static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;").replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]","");}
 static void write(MainActivity c,Uri dst,String s)throws IOException{try(OutputStream o=Converter.out(c,dst)){o.write(s.getBytes(StandardCharsets.UTF_8));}}
 static Map<String,String> xmlParts(MainActivity c,Uri src,String type)throws Exception{
  TreeMap<String,String> parts=new TreeMap<>();int total=0;
  try(ZipInputStream z=new ZipInputStream(Converter.in(c,src))){ZipEntry e;int count=0;while((e=z.getNextEntry())!=null){if(++count>10000)throw new IOException("Too many archive entries");String n=e.getName();boolean use=false;
   switch(type){case "docx":use=n.equals("word/document.xml");break;case "odt":use=n.equals("content.xml");break;case "epub":use=n.matches("(?i).*\\.(xhtml|html|htm)");break;case "pptx":use=n.matches("ppt/slides/slide[0-9]+\\.xml");break;case "xlsx":use=n.equals("xl/sharedStrings.xml")||n.equals("xl/worksheets/sheet1.xml");break;}
   if(use){String s=read(z);total+=s.length();if(total>LIMIT)throw new IOException("Expanded document too large");parts.put(n,s);}
   z.closeEntry();
  }}if(parts.isEmpty())throw new IOException("No supported document content");return parts;
 }
 static XmlPullParser parser(String s)throws Exception{if(s.toUpperCase(Locale.ROOT).contains("<!DOCTYPE"))throw new IOException("DTD not allowed");XmlPullParser p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true);p.setInput(new StringReader(s));return p;}
 static String plainXml(String s,String kind)throws Exception{
  XmlPullParser p=parser(s);StringBuilder b=new StringBuilder();boolean collect=false;
  for(int event=p.getEventType();event!=XmlPullParser.END_DOCUMENT;event=p.next()){
   if(event==XmlPullParser.START_TAG){String tag=p.getName();if(tag.equals("t")&&(kind.equals("docx")||kind.equals("pptx")))collect=true;if(tag.equals("tab"))b.append('\t');if(tag.equals("br")||tag.equals("line-break"))b.append('\n');}
   if(event==XmlPullParser.TEXT&&(collect||kind.equals("odt")||kind.equals("xml")))b.append(p.getText());
   if(event==XmlPullParser.END_TAG){String tag=p.getName();if(tag.equals("t"))collect=false;if(tag.equals("p")||tag.equals("h")||tag.equals("row"))b.append('\n');}
  }return b.toString().trim();
 }
 static String extract(MainActivity c,Uri src)throws Exception{
  String ext=MediaEngine.extension(c.name(src));
  if(ext.equals("pdf")||c.mime(src).equals("application/pdf")){PDFBoxResourceLoader.init(c);try(InputStream i=Converter.in(c,src);PDDocument pdf=PDDocument.load(i)){String t=new PDFTextStripper().getText(pdf);if(t.trim().isEmpty())throw new IOException("PDF has no selectable text (OCR not included)");if(t.length()>LIMIT)throw new IOException("PDF text too large");return t;}}
  if(Arrays.asList("docx","odt","epub","pptx").contains(ext)){
   Map<String,String> map=xmlParts(c,src,ext);ArrayList<String> keys=new ArrayList<>(map.keySet());
   if(ext.equals("pptx"))keys.sort(Comparator.comparingInt(n->Integer.parseInt(n.replaceAll("\\D",""))));
   StringBuilder b=new StringBuilder();for(String k:keys){String s=map.get(k);b.append(ext.equals("epub")?Html.fromHtml(s,Html.FROM_HTML_MODE_LEGACY).toString():plainXml(s,ext)).append("\n\n");}
   if(b.toString().trim().isEmpty())throw new IOException("No extractable text");return b.toString();
  }
  if(ext.equals("xlsx"))return csv(readTable(c,src),',');
  String raw;try(InputStream i=Converter.in(c,src)){raw=read(i);}
  if(ext.equals("html")||ext.equals("htm"))return Html.fromHtml(raw,Html.FROM_HTML_MODE_LEGACY).toString();
  if(ext.equals("xml"))return plainXml(raw,"xml");
  return raw;
 }
 static void entry(ZipOutputStream z,String n,String s)throws IOException{z.putNextEntry(new ZipEntry(n));z.write(s.getBytes(StandardCharsets.UTF_8));z.closeEntry();}
 static void stored(ZipOutputStream z,String n,String s)throws IOException{byte[] bytes=s.getBytes(StandardCharsets.UTF_8);CRC32 crc=new CRC32();crc.update(bytes);ZipEntry e=new ZipEntry(n);e.setMethod(ZipEntry.STORED);e.setSize(bytes.length);e.setCompressedSize(bytes.length);e.setCrc(crc.getValue());z.putNextEntry(e);z.write(bytes);z.closeEntry();}
 static final String XML="<?xml version=\"1.0\" encoding=\"UTF-8\"?>";
 static final String REL="http://schemas.openxmlformats.org/package/2006/relationships";
 static final String OREL="http://schemas.openxmlformats.org/officeDocument/2006/relationships/";
 static final String CT="http://schemas.openxmlformats.org/package/2006/content-types";
 static String rootRel(String target){return XML+"<Relationships xmlns=\""+REL+"\"><Relationship Id=\"rId1\" Type=\""+OREL+"officeDocument\" Target=\""+target+"\"/></Relationships>";}
 static void docx(MainActivity c,Uri dst,String text)throws Exception{
  try(ZipOutputStream z=new ZipOutputStream(Converter.out(c,dst))){
   entry(z,"[Content_Types].xml",XML+"<Types xmlns=\""+CT+"\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>");
   entry(z,"_rels/.rels",rootRel("word/document.xml"));
   StringBuilder b=new StringBuilder(XML+"<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>");
   for(String line:text.split("\\r?\\n",-1))b.append("<w:p><w:r><w:t xml:space=\"preserve\">").append(esc(line)).append("</w:t></w:r></w:p>");
   b.append("<w:sectPr/></w:body></w:document>");entry(z,"word/document.xml",b.toString());
  }
 }
 static void odt(MainActivity c,Uri dst,String text)throws Exception{
  try(ZipOutputStream z=new ZipOutputStream(Converter.out(c,dst))){
   stored(z,"mimetype","application/vnd.oasis.opendocument.text");
   entry(z,"META-INF/manifest.xml",XML+"<manifest:manifest xmlns:manifest=\"urn:oasis:names:tc:opendocument:xmlns:manifest:1.0\" manifest:version=\"1.2\"><manifest:file-entry manifest:full-path=\"/\" manifest:media-type=\"application/vnd.oasis.opendocument.text\"/><manifest:file-entry manifest:full-path=\"content.xml\" manifest:media-type=\"text/xml\"/></manifest:manifest>");
   StringBuilder b=new StringBuilder(XML+"<office:document-content xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\" xmlns:text=\"urn:oasis:names:tc:opendocument:xmlns:text:1.0\" office:version=\"1.2\"><office:body><office:text>");
   for(String line:text.split("\\r?\\n",-1))b.append("<text:p>").append(esc(line)).append("</text:p>");entry(z,"content.xml",b+"</office:text></office:body></office:document-content>");
  }
 }
 static void epub(MainActivity c,Uri dst,String text)throws Exception{
  try(ZipOutputStream z=new ZipOutputStream(Converter.out(c,dst))){
   stored(z,"mimetype","application/epub+zip");entry(z,"META-INF/container.xml",XML+"<container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\"><rootfiles><rootfile full-path=\"OEBPS/content.opf\" media-type=\"application/oebps-package+xml\"/></rootfiles></container>");
   entry(z,"OEBPS/content.opf",XML+"<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"3.0\" unique-identifier=\"id\"><metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\"><dc:identifier id=\"id\">urn:uuid:"+UUID.randomUUID()+"</dc:identifier><dc:title>Sync 30 Converter</dc:title><dc:language>und</dc:language><meta property=\"dcterms:modified\">2026-01-01T00:00:00Z</meta></metadata><manifest><item id=\"nav\" href=\"nav.xhtml\" media-type=\"application/xhtml+xml\" properties=\"nav\"/><item id=\"body\" href=\"body.xhtml\" media-type=\"application/xhtml+xml\"/></manifest><spine><itemref idref=\"body\"/></spine></package>");
   entry(z,"OEBPS/nav.xhtml",XML+"<html xmlns=\"http://www.w3.org/1999/xhtml\" xmlns:epub=\"http://www.idpf.org/2007/ops\"><head><title>Contents</title></head><body><nav epub:type=\"toc\"><ol><li><a href=\"body.xhtml\">Document</a></li></ol></nav></body></html>");
   entry(z,"OEBPS/body.xhtml",XML+"<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><title>Document</title></head><body><pre>"+esc(text)+"</pre></body></html>");
  }
 }
 static String rtf(String s){StringBuilder b=new StringBuilder("{\\rtf1\\ansi\\uc1 ");for(int i=0;i<s.length();i++){char ch=s.charAt(i);if(ch=='\n')b.append("\\par\n");else if(ch=='\r'){}else if(ch=='\t')b.append("\\tab ");else if(ch=='\\'||ch=='{'||ch=='}')b.append('\\').append(ch);else if(ch<128)b.append(ch);else b.append("\\u").append((short)ch).append('?');}return b.append('}').toString();}
 static void convert(MainActivity c,Uri src,Uri dst,String f)throws Exception{
  if(f.equals("PDF_PAGES_ZIP")){pdfPages(c,src,dst);return;}
  if(f.equals("XLSX")||f.equals("CSV")||f.equals("TSV")||(f.equals("JSON")&&isTable(c.name(src))&&!MediaEngine.extension(c.name(src)).equals("json"))){
   List<List<String>> rows=readTable(c,src);
   switch(f){case "XLSX":xlsx(c,dst,rows);return;case "CSV":write(c,dst,csv(rows,','));return;case "TSV":write(c,dst,csv(rows,'\t'));return;default:JSONArray a=new JSONArray();for(List<String> row:rows){JSONArray cells=new JSONArray();for(String cell:row)cells.put(cell);a.put(cells);}write(c,dst,a.toString(2));return;}
  }
  String t=extract(c,src);
  switch(f){
   case "TXT":write(c,dst,t);break;
   case "HTML":write(c,dst,"<!doctype html><html><head><meta charset=\"utf-8\"><title>Document</title></head><body><pre style=\"white-space:pre-wrap\">"+esc(t)+"</pre></body></html>");break;
   case "DOCX":docx(c,dst,t);break;
   case "ODT":odt(c,dst,t);break;
   case "EPUB":epub(c,dst,t);break;
   case "RTF":write(c,dst,rtf(t));break;
   case "XML":write(c,dst,XML+"<document><text>"+esc(t)+"</text></document>");break;
   case "JSON":if(MediaEngine.extension(c.name(src)).equals("json")){Object value=new JSONTokener(t).nextValue();write(c,dst,value instanceof JSONObject?((JSONObject)value).toString(2):value instanceof JSONArray?((JSONArray)value).toString(2):JSONObject.wrap(value).toString());}else write(c,dst,new JSONObject().put("text",t).toString(2));break;
   case "PDF":File temp=File.createTempFile("doc-",".txt",c.getCacheDir());try{try(OutputStream o=new FileOutputStream(temp)){o.write(t.getBytes(StandardCharsets.UTF_8));}Converter.textPdf(c,Uri.fromFile(temp),dst);}finally{temp.delete();}break;
   default:throw new IOException("Unsupported document output "+f);
  }
 }
 static List<List<String>> parseCsv(String raw,char delimiter)throws IOException{
  if(raw.startsWith("\ufeff"))raw=raw.substring(1);ArrayList<List<String>> rows=new ArrayList<>();ArrayList<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();boolean quoted=false;
  for(int i=0;i<raw.length();i++){char ch=raw.charAt(i);if(ch=='"'){if(quoted&&i+1<raw.length()&&raw.charAt(i+1)=='"'){cell.append('"');i++;}else if(quoted||cell.length()==0)quoted=!quoted;else cell.append(ch);}else if(!quoted&&ch==delimiter){row.add(cell.toString());cell.setLength(0);}else if(!quoted&&(ch=='\r'||ch=='\n')){if(ch=='\r'&&i+1<raw.length()&&raw.charAt(i+1)=='\n')i++;row.add(cell.toString());cell.setLength(0);rows.add(row);row=new ArrayList<>();}else cell.append(ch);}
  if(quoted)throw new IOException("Unclosed CSV quote");if(cell.length()>0||!row.isEmpty()||rows.isEmpty()){row.add(cell.toString());rows.add(row);}return rows;
 }
 static String csv(List<List<String>> rows,char sep){StringBuilder b=new StringBuilder();for(List<String> row:rows){boolean first=true;for(String s:row){if(!first)b.append(sep);first=false;if(s.indexOf(sep)>=0||s.contains("\"")||s.contains("\n")||s.contains("\r"))b.append('"').append(s.replace("\"","\"\"")).append('"');else b.append(s);}b.append("\r\n");}return b.toString();}
 static List<List<String>> readTable(MainActivity c,Uri src)throws Exception{
  String ext=MediaEngine.extension(c.name(src));if(ext.equals("xlsx"))return readXlsx(c,src);
  String s;try(InputStream i=Converter.in(c,src)){s=read(i);}if(ext.equals("tsv"))return parseCsv(s,'\t');if(ext.equals("csv"))return parseCsv(s,s.indexOf(';')>=0&&s.indexOf(',')<0?';':',');
  if(ext.equals("json")){JSONArray a=new JSONArray(s);List<List<String>> rows=new ArrayList<>();if(a.length()==0)return rows;if(a.get(0) instanceof JSONObject){LinkedHashSet<String> keys=new LinkedHashSet<>();for(int i=0;i<a.length();i++){Iterator<String> it=a.getJSONObject(i).keys();while(it.hasNext())keys.add(it.next());}rows.add(new ArrayList<>(keys));for(int i=0;i<a.length();i++){ArrayList<String> row=new ArrayList<>();for(String k:keys)row.add(a.getJSONObject(i).isNull(k)?"":a.getJSONObject(i).optString(k,""));rows.add(row);}}else{for(int i=0;i<a.length();i++){JSONArray ar=a.getJSONArray(i);ArrayList<String> row=new ArrayList<>();for(int j=0;j<ar.length();j++)row.add(ar.isNull(j)?"":ar.optString(j,""));rows.add(row);}}return rows;}
  throw new IOException("Table input must be CSV, TSV, XLSX or JSON array");
 }
 static String col(int i){String s="";for(i++;i>0;i=(i-1)/26)s=(char)('A'+(i-1)%26)+s;return s;}
 static void xlsx(MainActivity c,Uri dst,List<List<String>> rows)throws Exception{
  if(rows.size()>100000)throw new IOException("Too many rows");
  try(ZipOutputStream z=new ZipOutputStream(Converter.out(c,dst))){
   entry(z,"[Content_Types].xml",XML+"<Types xmlns=\""+CT+"\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
   entry(z,"_rels/.rels",rootRel("xl/workbook.xml"));entry(z,"xl/workbook.xml",XML+"<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Sheet1\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");entry(z,"xl/_rels/workbook.xml.rels",XML+"<Relationships xmlns=\""+REL+"\"><Relationship Id=\"rId1\" Type=\""+OREL+"worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>");
   z.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));z.write((XML+"<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>").getBytes(StandardCharsets.UTF_8));
   for(int i=0;i<rows.size();i++){List<String> row=rows.get(i);if(row.size()>16384)throw new IOException("Too many columns");StringBuilder b=new StringBuilder("<row r=\""+(i+1)+"\">");for(int j=0;j<row.size();j++)b.append("<c r=\"").append(col(j)).append(i+1).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(esc(row.get(j))).append("</t></is></c>");z.write(b.append("</row>").toString().getBytes(StandardCharsets.UTF_8));}
   z.write("</sheetData></worksheet>".getBytes(StandardCharsets.UTF_8));z.closeEntry();
  }
 }
 static List<List<String>> readXlsx(MainActivity c,Uri src)throws Exception{
  Map<String,String> parts=xmlParts(c,src,"xlsx");ArrayList<String> shared=new ArrayList<>();String s=parts.get("xl/sharedStrings.xml");if(s!=null){XmlPullParser p=parser(s);StringBuilder item=null;for(int e=p.getEventType();e!=XmlPullParser.END_DOCUMENT;e=p.next()){if(e==XmlPullParser.START_TAG&&p.getName().equals("si"))item=new StringBuilder();else if(e==XmlPullParser.START_TAG&&p.getName().equals("t")&&item!=null)item.append(p.nextText());else if(e==XmlPullParser.END_TAG&&p.getName().equals("si")&&item!=null){shared.add(item.toString());item=null;}}}
  s=parts.get("xl/worksheets/sheet1.xml");if(s==null)throw new IOException("First XLSX worksheet missing");XmlPullParser p=parser(s);List<List<String>> rows=new ArrayList<>();List<String> row=null;int idx=-1;String type="",value="";
  for(int e=p.getEventType();e!=XmlPullParser.END_DOCUMENT;e=p.next()){if(e==XmlPullParser.START_TAG){String n=p.getName();if(n.equals("row")){row=new ArrayList<>();}else if(n.equals("c")&&row!=null){String ref=p.getAttributeValue(null,"r");type=p.getAttributeValue(null,"t");value="";idx=0;if(ref!=null){for(int k=0;k<ref.length()&&Character.isLetter(ref.charAt(k));k++)idx=idx*26+Character.toUpperCase(ref.charAt(k))-'A'+1;idx--;}if(idx<0)idx=row.size();if(idx>=16384)throw new IOException("Invalid XLSX column");}else if((n.equals("v")||n.equals("t"))&&idx>=0)value+=p.nextText();}else if(e==XmlPullParser.END_TAG){if(p.getName().equals("c")&&row!=null&&idx>=0){if("s".equals(type))value=shared.get(Integer.parseInt(value));while(row.size()<=idx)row.add("");row.set(idx,value);idx=-1;}else if(p.getName().equals("row")&&row!=null){rows.add(row);row=null;if(rows.size()>100000)throw new IOException("Too many rows");}}}
  return rows;
 }
 static void pdfPages(MainActivity c,Uri src,Uri dst)throws Exception{
  ParcelFileDescriptor fd=c.getContentResolver().openFileDescriptor(src,"r");if(fd==null)throw new IOException("Cannot open PDF");
  try(PdfRenderer pdf=new PdfRenderer(fd);ZipOutputStream z=new ZipOutputStream(Converter.out(c,dst))){
   for(int i=0;i<pdf.getPageCount();i++){try(PdfRenderer.Page page=pdf.openPage(i)){float scale=Math.min(2f,2000f/Math.max(page.getWidth(),page.getHeight()));Bitmap b=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);try{b.eraseColor(Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);z.putNextEntry(new ZipEntry(String.format(Locale.ROOT,"page-%04d.png",i+1)));if(!b.compress(Bitmap.CompressFormat.PNG,100,z))throw new IOException("PNG write failed");z.closeEntry();}finally{b.recycle();}}}
  }
 }
}
