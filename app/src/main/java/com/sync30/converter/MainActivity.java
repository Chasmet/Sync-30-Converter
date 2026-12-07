package com.sync30.converter;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.net.*;
import java.io.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 static final int BG=0xff0b1125,CARD=0xff181f35,FG=0xfff1f3ff,MUTED=0xffaab3d2,ACC=0xff7668ef;
 final ExecutorService worker=Executors.newSingleThreadExecutor(); final ExecutorService updates=Executors.newSingleThreadExecutor();
 final ArrayList<Uri> selected=new ArrayList<>();
 android.content.SharedPreferences prefs; LinearLayout root, history; TextView chosen,status,source,formatInfo,folderInfo; Spinner formats; Button convert; ProgressBar progress; LinearLayout categoryBox; String categoryFilter="all"; boolean pendingConversion=false;
 int lang; boolean running=false; Uri folder; int screen=0; ResizeScreen resizer;
 String tr(String fr,String en,String es){return lang==1?en:lang==2?es:fr;}
 int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("settings",Context.MODE_PRIVATE);lang=prefs.getInt("lang",0);String f=prefs.getString("folder",""); if(!f.isEmpty())folder=Uri.parse(f);resizer=new ResizeScreen(this);boolean qa=(getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0&&getIntent().getBooleanExtra("sync30_selftest",false);if(qa)screen=1;render();if(qa){new Handler(Looper.getMainLooper()).postDelayed(this::runDiagnostic,500);}else if(BuildConfig.DEBUG && prefs.getBoolean("auto",true))new Handler(Looper.getMainLooper()).postDelayed(()->checkUpdate(false),2000);}
 GradientDrawable bg(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(15));return d;}
 LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 TextView text(String s,int size,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);return t;}
 void gap(LinearLayout p,int n){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(n)));}
 LinearLayout card(LinearLayout p){LinearLayout l=vertical();l.setBackground(bg(CARD));l.setPadding(dp(16),dp(16),dp(16),dp(16));p.addView(l,new LinearLayout.LayoutParams(-1,-2));gap(p,12);return l;}
 Button button(String s,int c){Button b=new Button(this);b.setText(s);b.setTextColor(FG);b.setAllCaps(false);b.setTextSize(15);b.setBackground(bg(c));b.setMinHeight(dp(44));b.setPadding(dp(8),dp(8),dp(8),dp(8));return b;}
 private android.window.OnBackInvokedCallback toolBack;
 void render(){
  if (Build.VERSION.SDK_INT >= 33) {
   if (toolBack != null) {
    getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(toolBack);
    toolBack = null;
   }
   if (screen != 0) {
    toolBack = this::onBackPressed;
    getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, toolBack);
   }
  }
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);root=vertical();root.setPadding(dp(16),dp(16),dp(16),dp(24));scroll.addView(root);setContentView(scroll);
  if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(dp(16)+a.left,dp(16)+a.top,dp(16)+a.right,dp(24)+a.bottom);return i;});
  LinearLayout top=row();ImageView logo=new ImageView(this);logo.setImageResource(com.sync30.converter.R.drawable.logo);top.addView(logo,new LinearLayout.LayoutParams(dp(42),dp(42)));TextView title=text("Sync 30 Converter",20,FG);title.setTypeface(null,android.graphics.Typeface.BOLD);title.setPadding(dp(10),0,0,0);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));Button settings=button("⚙",CARD);if(screen!=0)top.addView(settings,new LinearLayout.LayoutParams(dp(54),dp(48)));settings.setContentDescription(tr("Réglages","Settings","Ajustes"));settings.setOnClickListener(v->settings());root.addView(top);gap(root,16);
  if(screen==0){home();return;}
  Button back=button(tr("‹  Accueil","‹  Home","‹  Inicio"),CARD);root.addView(back,new LinearLayout.LayoutParams(-1,dp(46)));back.setOnClickListener(v->{if(!running){screen=0;render();}});gap(root,12);
  LinearLayout langs=row();String[] ls={"Français","English","Español"};for(int i=0;i<3;i++){final int k=i;Button b=button(ls[i],i==lang?ACC:CARD);b.setTextSize(12);langs.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));b.setOnClickListener(v->{if(!running){lang=k;prefs.edit().putInt("lang",k).apply();render();}});}root.addView(langs);gap(root,12);
  if(screen==2){resizer.render(root);root.addView(text("Sync 30 Numérique • " + BuildConfig.VERSION_NAME,12,MUTED));return;}
  LinearLayout overview=card(root);
  TextView headline=text(tr("Convertisseur universel","Universal converter","Conversor universal"),21,FG);headline.setTypeface(null,android.graphics.Typeface.BOLD);overview.addView(headline);
  overview.addView(text(tr("Audio • Vidéo • Image • Documents • Archives","Audio • Video • Image • Documents • Archives","Audio • Vídeo • Imagen • Documentos • Archivos"),13,MUTED));gap(overview,12);
  categoryBox=vertical();overview.addView(categoryBox);renderCategories();
  gap(overview,8);Button catalog=button(tr("Voir le catalogue des formats","View format catalog","Ver catálogo de formatos"),0xff27334e);overview.addView(catalog,new LinearLayout.LayoutParams(-1,dp(46)));catalog.setOnClickListener(v->catalog());
  LinearLayout c=card(root);c.addView(text(tr("Nouvelle conversion","New conversion","Nueva conversión"),20,FG));gap(c,8);chosen=text("",14,MUTED);c.addView(chosen);Button pick=button(tr("Sélectionner des fichiers","Select files","Seleccionar archivos"),ACC);c.addView(pick);pick.setOnClickListener(v->{if(!running){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivityForResult(i,1);}});
  gap(c,16);
  c.addView(text(tr("Format source (automatique)","Source format (automatic)","Formato de origen (automático)"),13,MUTED));source=text("—",18,FG);c.addView(source);gap(c,12);
  c.addView(text(tr("Convertir vers","Convert to","Convertir a"),14,MUTED));formats=new Spinner(this,Spinner.MODE_DROPDOWN);LinearLayout targetRow=row();targetRow.setBackground(bg(0xff28314a));formats.setPadding(dp(12),0,dp(12),0);targetRow.addView(formats,new LinearLayout.LayoutParams(0,dp(54),1));c.addView(targetRow,new LinearLayout.LayoutParams(-1,dp(54)));
  formatInfo=text("",12,MUTED);formatInfo.setPadding(0,dp(6),0,0);c.addView(formatInfo);formats.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){updateFormatInfo();}public void onNothingSelected(AdapterView<?> parent){}});gap(c,12);
  folderInfo=text(folder==null?tr("Téléchargements / Sync 30 Converter","Downloads / Sync 30 Converter","Descargas / Sync 30 Converter"):folder.getLastPathSegment(),12,MUTED);c.addView(folderInfo);gap(c,6);Button dest=button(tr("Choisir le dossier de destination","Choose output folder","Elegir carpeta de destino"),0xff27334e);c.addView(dest,new LinearLayout.LayoutParams(-1,dp(48)));dest.setOnClickListener(v->{if(!running){pendingConversion=false;pickFolder();}});gap(c,12);
  convert=button(tr("Convertir","Convert","Convertir"),ACC);c.addView(convert,new LinearLayout.LayoutParams(-1,dp(60)));convert.setOnClickListener(v->{if(folder==null&&Build.VERSION.SDK_INT<29){pendingConversion=true;pickFolder();}else startConvert();});
  gap(c,8);progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setVisibility(View.GONE);c.addView(progress,new LinearLayout.LayoutParams(-1,dp(6)));status=text("",13,MUTED);c.addView(status);
  LinearLayout h=card(root);h.addView(text(tr("Conversions récentes","Recent conversions","Conversiones recientes"),19,FG));history=vertical();h.addView(history);refreshHistory();
  root.addView(text("Sync 30 Numérique • " + BuildConfig.VERSION_NAME,12,MUTED));refreshSelection();
 }
 void home(){
  TextView subtitle=text(tr("Choisissez votre outil","Choose your tool","Elige tu herramienta"),17,MUTED);root.addView(subtitle);gap(root,16);
  homeTile(tr("Convertisseur classique","Classic converter","Conversor clásico"),tr("Audio, vidéo, images, documents et archives","Audio, video, images, documents and archives","Audio, vídeo, imágenes, documentos y archivos"),"⇄",1);
  homeTile(tr("Redimensionner image","Resize image","Redimensionar imagen"),tr("Largeur, hauteur, pourcentage et proportions","Width, height, percentage and aspect ratio","Ancho, alto, porcentaje y proporciones"),"↔",2);
 }
 void homeTile(String title,String summary,String glyph,int destination){
  LinearLayout tile=row();tile.setBackground(bg(CARD));tile.setPadding(dp(16),dp(20),dp(16),dp(20));tile.setClickable(true);tile.setFocusable(true);tile.setContentDescription(title);
  TextView symbol=text(glyph,31,FG);symbol.setGravity(Gravity.CENTER);symbol.setBackground(bg(ACC));tile.addView(symbol,new LinearLayout.LayoutParams(dp(48),dp(48)));
  LinearLayout labels=vertical();labels.setPadding(dp(12),0,dp(8),0);TextView heading=text(title,19,FG);heading.setTypeface(null,android.graphics.Typeface.BOLD);labels.addView(heading);gap(labels,5);labels.addView(text(summary,13,MUTED));tile.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
  tile.addView(text("›",27,MUTED));root.addView(tile,new LinearLayout.LayoutParams(-1,-2));gap(root,14);tile.setOnClickListener(v->{if(!running){screen=destination;render();}});
 }
 @Override public void onBackPressed(){if(running){toast(tr("Traitement en cours","Processing","Procesando"));return;}if(screen!=0){screen=0;render();}else super.onBackPressed();}
 void settings(){if(running)return;LinearLayout p=vertical();p.setPadding(dp(22),dp(10),dp(22),dp(10));if(BuildConfig.DEBUG){Switch auto=new Switch(this);auto.setText(tr("Vérifier automatiquement les mises à jour","Check updates automatically","Buscar actualizaciones automáticamente"));auto.setChecked(prefs.getBoolean("auto",true));auto.setOnCheckedChangeListener((b,x)->prefs.edit().putBoolean("auto",x).apply());p.addView(auto);}Button defaultFolder=button(tr("Enregistrer dans Téléchargements","Save in Downloads","Guardar en Descargas"),CARD);p.addView(defaultFolder);defaultFolder.setOnClickListener(v->{folder=null;prefs.edit().remove("folder").apply();if(screen==1&&folderInfo!=null)folderInfo.setText(tr("Téléchargements / Sync 30 Converter","Downloads / Sync 30 Converter","Descargas / Sync 30 Converter"));if(screen==2)resizer.updateFolder();});
 Button diag=button(tr("Diagnostic des conversions","Conversion diagnostic","Diagnóstico de conversiones"),ACC);p.addView(diag);diag.setOnClickListener(v->{if(screen!=1){screen=1;render();}runDiagnostic();});
 Button update=button(tr("Rechercher une mise à jour","Check for updates","Buscar actualización"),ACC);p.addView(update);update.setOnClickListener(v->{
  if(BuildConfig.DEBUG) checkUpdate(true);
  else openLink("https://play.google.com/store/apps/details?id=" + getPackageName());
 });
 Button privacy=button(tr("Politique de confidentialité","Privacy policy","Política de privacidad"),CARD);
 p.addView(privacy);
 privacy.setOnClickListener(v->openLink("https://sync30.onrender.com/confidentialite/sync-30-converter.html"));
 Button licenses=button(tr("Licences des composants","Software licenses","Licencias de software"),CARD);
 p.addView(licenses);
 licenses.setOnClickListener(v->showLicenses());
 Button clear=button(tr("Effacer l’historique","Clear history","Borrar historial"),CARD);p.addView(clear);clear.setOnClickListener(v->new AlertDialog.Builder(this).setMessage(tr("Effacer l’historique ? Les fichiers restent intacts.","Clear history? Files are not deleted.","¿Borrar historial? Los archivos no se eliminan.")).setPositiveButton("OK",(d,w)->{prefs.edit().remove("history").apply();if(screen==1)refreshHistory();}).setNegativeButton(tr("Annuler","Cancel","Cancelar"),null).show());ScrollView settingsScroll=new ScrollView(this);settingsScroll.addView(p);new AlertDialog.Builder(this).setTitle(tr("Réglages","Settings","Ajustes")).setView(settingsScroll).setPositiveButton("OK",null).show();}
 void openLink(String url) {
  try {
   startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
  } catch (ActivityNotFoundException e) {
   toast(tr("Aucune application pour ouvrir ce lien","No app can open this link","Ninguna aplicación puede abrir este enlace"));
  }
 }
 void showLicenses() {
  android.webkit.WebView web = new android.webkit.WebView(this);
  web.getSettings().setAllowContentAccess(false);
  web.setWebViewClient(new android.webkit.WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(android.webkit.WebView view, android.webkit.WebResourceRequest request) {
    Uri uri=request.getUrl();
    if ("https".equals(uri.getScheme())) { openLink(uri.toString()); return true; }
    return !uri.toString().startsWith("file:///android_asset/notices/");
   }
  });
  web.loadUrl("file:///android_asset/notices/index.html");
  AlertDialog d = new AlertDialog.Builder(this)
      .setTitle(tr("Licences des composants","Software licenses","Licencias de software"))
      .setView(web).setPositiveButton("OK",null).create();
  d.setOnDismissListener(dialog->web.destroy());
  d.show();
 }
 void checkUpdate(boolean explicit){updates.execute(()->{try{HttpURLConnection conn=(HttpURLConnection)new URL("https://api.github.com/repos/Chasmet/Sync-30-Converter/releases/latest").openConnection();conn.setConnectTimeout(6000);conn.setReadTimeout(6000);conn.setRequestProperty("Accept","application/vnd.github+json");int code=conn.getResponseCode();if(code==404){if(explicit)runOnUiThread(()->toast(tr("Aucune version publiée","No release published","No hay versión publicada")));return;}if(code!=200)throw new IOException("HTTP "+code);String raw;try(InputStream in=conn.getInputStream()){ByteArrayOutputStream buf=new ByteArrayOutputStream();Converter.copy(in,buf);raw=new String(buf.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);}JSONObject j=new JSONObject(raw);String tag=j.getString("tag_name");String digits=tag.replaceFirst("^v","").split("-")[0];String[] parts=digits.split("\\.");int major=Integer.parseInt(parts[0]),minor=parts.length>1?Integer.parseInt(parts[1]):0,patch=parts.length>2?Integer.parseInt(parts[2]):0;boolean newer=major>2||major==2&&(minor>2||minor==2&&patch>0);if(newer)runOnUiThread(()->new AlertDialog.Builder(this).setTitle(tr("Nouvelle version","New version","Nueva versión")).setMessage(tag+" — "+tr("Consultez la release et installez uniquement une APK de signature compatible.","Review the release and install only a compatible signed APK.","Consulte la versión e instale solo un APK con firma compatible.")).setPositiveButton(tr("Ouvrir GitHub","Open GitHub","Abrir GitHub"),(d,w)->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/Chasmet/Sync-30-Converter/releases/latest")))).setNegativeButton("OK",null).show());else if(explicit)runOnUiThread(()->toast(tr("Aucune mise à jour détectée","No update found","No se detectó actualización")));}catch(Exception e){if(explicit)runOnUiThread(()->toast(tr("Vérification indisponible","Update check unavailable","Comprobación no disponible")));}});}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 void pickFolder(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,2);}
 @Override protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);if(result!=RESULT_OK||data==null){if(r==2){pendingConversion=false;resizer.waitingFolder=false;}return;}if(r==3){Uri u=data.getData();if(u!=null){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}resizer.picked(u);}return;}if(r==1){categoryFilter="all";selected.clear();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)selected.add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)selected.add(data.getData());renderCategories();refreshSelection();}else if(r==2&&data.getData()!=null){folder=data.getData();try{if((data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0||(data.getFlags()&Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==0)throw new SecurityException("Read and write permissions required");getContentResolver().takePersistableUriPermission(folder,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);prefs.edit().putString("folder",folder.toString()).apply();if(screen==1&&folderInfo!=null)folderInfo.setText(folder.getLastPathSegment());if(screen==2)resizer.updateFolder();toast(tr("Dossier sélectionné","Folder selected","Carpeta seleccionada"));if(pendingConversion){pendingConversion=false;startConvert();}else if(resizer.waitingFolder){resizer.waitingFolder=false;resizer.start();}}catch(Exception e){folder=null;pendingConversion=false;resizer.waitingFolder=false;toast(e.getMessage());}}}
 String name(Uri u){if("file".equals(u.getScheme())&&u.getPath()!=null)return new File(u.getPath()).getName();try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)return c.getString(0);}catch(Exception e){}return "file";}
 String mime(Uri u){if("file".equals(u.getScheme())){String ext=MediaEngine.extension(name(u));return ext.equals("png")?"image/png":ext.equals("txt")?"text/plain":"";}try{String s=getContentResolver().getType(u);return s==null?"":s;}catch(Exception e){return "";}}
 String fmtLabel(String f){if(f.equals("PDF_PAGES_ZIP"))return tr("ZIP — pages PDF (PNG)","ZIP — PDF pages (PNG)","ZIP — páginas PDF (PNG)");if(f.equals("NONE"))return tr("Aucun format compatible","No compatible format","Sin formato compatible");return f;}
 void renderCategories(){
  categoryBox.removeAllViews();
  String[] keys={"all","audio","video","image","document","table","archive"};
  String[] labels={tr("Tous","All","Todos"),"Audio",tr("Vidéo","Video","Vídeo"),tr("Images","Images","Imágenes"),tr("Documents","Documents","Documentos"),tr("Tableurs","Tables","Tablas"),tr("Archives","Archives","Archivos")};
  for(int base=0;base<keys.length;base+=3){LinearLayout line=row();for(int j=base;j<Math.min(base+3,keys.length);j++){final String key=keys[j];Button b=button(labels[j],key.equals(categoryFilter)?ACC:0xff27334e);b.setTextSize(12);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(45),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));line.addView(b,lp);b.setOnClickListener(v->{if(!running){categoryFilter=key;renderCategories();refreshSelection();}});}categoryBox.addView(line);}
 }
 void catalog(){
  String message=tr("Formats de sortie intégrés (selon le fichier source et les codecs)","Integrated output formats (depending on source and codecs)","Formatos de salida integrados (según origen y códecs)")+"\n\n"+
  "AUDIO\n"+String.join(", ",MediaEngine.AUDIO)+"\n\nVIDEO\n"+String.join(", ",MediaEngine.VIDEO)+"\n\nIMAGES\n"+String.join(", ",MediaEngine.IMAGE)+"\n\nDOCUMENTS\n"+String.join(", ",DocumentEngine.DOC)+"\n\n"+
  tr("TABLEURS / DONNÉES","SPREADSHEETS / DATA","HOJAS DE CÁLCULO / DATOS")+"\n"+String.join(", ",DocumentEngine.TABLE)+"\n\nARCHIVES\n"+String.join(", ",ArchiveEngine.FORMATS)+"\n\n"+
  tr("Sources supplémentaires : APE, ALAC, DTS, VOB, MXF, AVIF, HEIC, SVG, PSD, PPTX et autres selon décodeurs. Les fichiers DOCX, ODT, EPUB, PDF et PPTX sont traités en extraction de texte. XLSX : première feuille, valeurs sans mise en forme. Les sorties DOC, XLS, PPT, PPTX, ODS, HEIC, SVG vectoriel, RAR et OCR ne sont pas encore prises en charge.","Additional sources: APE, ALAC, DTS, VOB, MXF, AVIF, HEIC, SVG, PSD, PPTX and others depending on decoders. DOCX, ODT, EPUB, PDF and PPTX are text-extracted. XLSX: first sheet, values only. DOC, XLS, PPT, PPTX, ODS, HEIC, vector SVG, RAR and OCR outputs are not yet supported.","Fuentes adicionales: APE, ALAC, DTS, VOB, MXF, AVIF, HEIC, SVG, PSD, PPTX y otros según decodificadores. DOCX, ODT, EPUB, PDF y PPTX: extracción de texto. XLSX: primera hoja, solo valores. Salidas DOC, XLS, PPT, PPTX, ODS, HEIC, SVG vectorial, RAR y OCR aún no disponibles.");
  new AlertDialog.Builder(this).setTitle(tr("Catalogue des formats","Format catalog","Catálogo de formatos")).setMessage(message).setPositiveButton("OK",null).show();
 }
 void refreshSelection(){
  chosen.setText(selected.isEmpty()?tr("Aucun fichier sélectionné","No file selected","Ningún archivo seleccionado"):selected.size()+" • "+name(selected.get(0))+(selected.size()>1?" …":""));
  Set<String> common=null;LinkedHashSet<String> sourceTypes=new LinkedHashSet<>();
  for(Uri u:selected){String n=name(u);sourceTypes.add(MediaEngine.extension(n).toUpperCase(Locale.ROOT));Set<String> opts=new LinkedHashSet<>(Converter.formats(mime(u),n));if(common==null)common=opts;else common.retainAll(opts);}
  source.setText(sourceTypes.isEmpty()?"—":String.join(" / ",sourceTypes));
  List<String> list=common==null?Converter.allFormats():new ArrayList<>(common);
  if(!categoryFilter.equals("all"))list.removeIf(x->!Converter.category(x).equals(categoryFilter)&&!(categoryFilter.equals("table")&&x.equals("JSON")));
  if(selected.size()>1)list.remove("GZ");if(list.isEmpty())list.add("NONE");
  ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,list){
   @Override public View getView(int pos,View view,android.view.ViewGroup parent){View v=super.getView(pos,view,parent);if(v instanceof TextView){((TextView)v).setText(fmtLabel(getItem(pos)));((TextView)v).setTextColor(FG);((TextView)v).setTextSize(18);}return v;}
   @Override public View getDropDownView(int pos,View view,android.view.ViewGroup parent){View v=super.getDropDownView(pos,view,parent);if(v instanceof TextView){((TextView)v).setText(fmtLabel(getItem(pos)));((TextView)v).setPadding(dp(12),dp(12),dp(12),dp(12));}return v;}
  };
  formats.setAdapter(a);convert.setEnabled(!running&&!selected.isEmpty()&&!list.contains("NONE"));updateFormatInfo();
 }
 void updateFormatInfo(){if(formats==null||formatInfo==null)return;Object o=formats.getSelectedItem();String f=o==null?"":o.toString();String info="";
  if(f.equals("NONE"))info=tr("Choisis une autre catégorie.","Choose another category.","Elige otra categoría.");
  else if(f.equals("MP3"))info=tr("Encodage MP3 • 320 kb/s","MP3 encoding • 320 kb/s","MP3 • 320 kb/s");
  else if(f.equals("GIF"))info=tr("Animation jusqu’à 30 s, largeur 640 px max.","Animation up to 30 s, max width 640 px.","Animación hasta 30 s, ancho máx. 640 px.");
  else if(f.equals("PDF_PAGES_ZIP"))info=tr("Toutes les pages PDF en images PNG dans un ZIP.","All PDF pages as PNG images in ZIP.","Todas las páginas PDF como PNG en ZIP.");
  else if(ArchiveEngine.isArchive(f))info=tr("Archive des fichiers sélectionnés (sans extraction).","Archive selected files (no extraction).","Archivar archivos seleccionados (sin extracción).");
  else if(Converter.category(f).equals("document")||Converter.category(f).equals("table"))info=tr("Texte / valeurs uniquement pour les documents complexes ; pas de mise en page originale ni OCR.","Text/values only for complex documents; no original layout or OCR.","Solo texto/valores para documentos complejos; sin diseño original ni OCR.");
  else if(Converter.category(f).equals("video"))info=tr("Réencodage vidéo local. Peut prendre du temps.","Local video re-encoding. May take time.","Recodificación local. Puede tardar.");
  else if(Converter.category(f).equals("image"))info=tr("Image fixe (première page/image), sauf GIF.","Still image (first page/frame), except GIF.","Imagen fija (primera página/fotograma), salvo GIF.");
  formatInfo.setText(info);
 }
 void startConvert(){
  if(running||selected.isEmpty())return;
  String fmt=(String)formats.getSelectedItem();if(fmt==null||fmt.equals("NONE"))return;
  ArrayList<Uri> inputs=new ArrayList<>(selected);Uri target=folder;
  running=true;convert.setEnabled(false);progress.setVisibility(View.VISIBLE);status.setText(tr("Préparation…","Preparing…","Preparando…"));
  worker.execute(()->{
   int ok=0;ArrayList<String> errs=new ArrayList<>();
   if(ArchiveEngine.isArchive(fmt)){
    File local=null;
    try{
     String n=(fmt.equals("GZ")?name(inputs.get(0)):"Sync30-"+System.currentTimeMillis())+"."+Converter.extension(fmt);
     local=File.createTempFile("sync-result-","."+Converter.extension(fmt),getCacheDir());
     ArchiveEngine.create(this,inputs,Uri.fromFile(local),fmt);
     Uri out=OutputStore.save(this,local,n,Converter.outputMime(fmt),target);
     addHistory(name(out),out);ok++;
    }catch(Exception|LinkageError|OutOfMemoryError e){errs.add(detail(e));}
    finally{if(local!=null)local.delete();}
   }else for(int index=0;index<inputs.size();index++){
    Uri u=inputs.get(index);String n=name(u);String base=n.replaceFirst("\\.[^.]+$","");if(base.isEmpty())base="file";
    String ext=Converter.extension(fmt);String dest=base+"-converted."+ext;
    File local=null;
    final int number=index+1;runOnUiThread(()->status.setText(tr("Conversion","Conversion","Conversión")+" "+number+"/"+inputs.size()+" • "+n+" → "+fmt));
    try{
     local=File.createTempFile("sync-result-","."+ext,getCacheDir());
     Converter.convert(this,u,Uri.fromFile(local),fmt);
     if(local.length()==0)throw new IOException("Empty output");
     Uri out=OutputStore.save(this,local,dest,Converter.outputMime(fmt),target);
     addHistory(n+" → "+name(out),out);ok++;
    }catch(Exception|LinkageError|OutOfMemoryError e){errs.add(n+": "+detail(e));}
    finally{if(local!=null)local.delete();}
   }
   int done=ok;
   runOnUiThread(()->{running=false;convert.setEnabled(true);progress.setVisibility(View.GONE);
    status.setText(done+" "+tr("fichier(s) créé(s)","file(s) created","archivo(s) creado(s)")+(errs.isEmpty()?"":"\n"+String.join("\n",errs)));
    refreshHistory();
    if(!errs.isEmpty()){String report=String.join("\n\n",errs);new AlertDialog.Builder(this).setTitle(tr("Détail des erreurs","Error details","Detalles de errores")).setMessage(report).setPositiveButton("OK",null).setNeutralButton(tr("Copier","Copy","Copiar"),(d,w)->copyReport(report)).show();}
   });
  });
 }
 static String detail(Throwable t){StringBuilder b=new StringBuilder(t.getClass().getSimpleName());if(t.getMessage()!=null)b.append(": ").append(t.getMessage());Throwable cause=t.getCause();if(cause!=null&&cause!=t)b.append(" | ").append(cause.getClass().getSimpleName()).append(": ").append(cause.getMessage());return b.toString();}
 void copyReport(String s){android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);if(cm!=null)cm.setPrimaryClip(ClipData.newPlainText("Sync 30 diagnostic",s));}
 void runDiagnostic(){
  if(running)return;running=true;convert.setEnabled(false);progress.setVisibility(View.VISIBLE);status.setText(tr("Diagnostic en cours…","Diagnostic running…","Diagnóstico en curso…"));
  worker.execute(()->{String report;try{report=Diagnostics.run(this);}catch(Exception|LinkageError|OutOfMemoryError e){report=detail(e);}final String value=report;android.util.Log.i(Diagnostics.TAG,"FINAL "+value.split("\\n",2)[0]);
   runOnUiThread(()->{running=false;progress.setVisibility(View.GONE);refreshSelection();status.setText(value);new AlertDialog.Builder(this).setTitle(tr("Rapport de diagnostic","Diagnostic report","Informe de diagnóstico")).setMessage(value).setPositiveButton("OK",null).setNeutralButton(tr("Copier","Copy","Copiar"),(d,w)->copyReport(value)).show();});
  });
 }
 synchronized void addHistory(String n,Uri u){try{JSONArray old=new JSONArray(prefs.getString("history","[]"));JSONArray a=new JSONArray();JSONObject j=new JSONObject();j.put("name",n);j.put("uri",u.toString());a.put(j);for(int i=0;i<Math.min(49,old.length());i++)a.put(old.get(i));prefs.edit().putString("history",a.toString()).apply();}catch(Exception ignored){}}
 void refreshHistory(){history.removeAllViews();try{JSONArray a=new JSONArray(prefs.getString("history","[]"));if(a.length()==0)history.addView(text(tr("Aucune conversion","No conversions","Sin conversiones"),14,MUTED));for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);TextView t=text(j.getString("name"),14,FG);t.setPadding(0,dp(12),0,dp(12));history.addView(t);Uri u=Uri.parse(j.getString("uri"));t.setOnClickListener(v->{try{Intent open=new Intent(Intent.ACTION_VIEW).setDataAndType(u,getContentResolver().getType(u)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(open);}catch(Exception e){toast(tr("Fichier indisponible","File unavailable","Archivo no disponible"));}});}}catch(Exception ignored){}}
}
