package com.sync30.converter;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

final class ResizeScreen {
 final MainActivity c;
 Uri source,lastOutput;
 Bitmap thumbnail;
 int originalW=0,originalH=0,targetW=0,targetH=0,quality=95;
 String format="JPG";
 boolean percent=false,locked=true,editing=false,waitingFolder=false;
 String message="";
 EditText width,height; TextView original,estimate,folderText,result,qualityLabel; ImageView preview; Spinner types; Button action,open,share; ProgressBar progress; SeekBar qualityBar;
 ResizeScreen(MainActivity c){this.c=c;}
 String tr(String fr,String en,String es){return c.tr(fr,en,es);}
 void render(LinearLayout root){
  LinearLayout card=c.card(root);
  TextView title=c.text(tr("Redimensionner image","Resize image","Redimensionar imagen"),22,MainActivity.FG);title.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(title);
  card.addView(c.text(tr("Modifiez les dimensions sans toucher à l’original.","Change dimensions without altering the original.","Cambia las dimensiones sin modificar el original."),13,MainActivity.MUTED));c.gap(card,12);
  Button pick=c.button(tr("Sélectionner une image","Select an image","Seleccionar imagen"),MainActivity.ACC);card.addView(pick,new LinearLayout.LayoutParams(-1,c.dp(50)));pick.setOnClickListener(v->{if(!c.running){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);c.startActivityForResult(i,3);}});
  c.gap(card,12);original=c.text("",13,MainActivity.MUTED);card.addView(original);
  preview=new ImageView(c);preview.setBackground(c.bg(MainActivity.BG));preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setAdjustViewBounds(false);preview.setContentDescription(tr("Aperçu de l’image","Image preview","Vista previa de la imagen"));LinearLayout.LayoutParams imageLp=new LinearLayout.LayoutParams(-1,c.dp(230));imageLp.topMargin=c.dp(8);card.addView(preview,imageLp);
  c.gap(card,14);
  LinearLayout control=c.row();TextView dimensions=c.text(tr("Dimensions","Dimensions","Dimensiones"),18,MainActivity.FG);control.addView(dimensions,new LinearLayout.LayoutParams(0,-2,1));
  Switch unit=new Switch(c);unit.setText(tr("Pourcentage (%)","Percentage (%)","Porcentaje (%)"));unit.setChecked(percent);control.addView(unit);card.addView(control);
  LinearLayout dims=c.row();
  LinearLayout left=c.vertical(),right=c.vertical();left.addView(c.text(tr("Largeur","Width","Ancho"),13,MainActivity.MUTED));right.addView(c.text(tr("Hauteur","Height","Alto"),13,MainActivity.MUTED));
  width=field();height=field();left.addView(width);right.addView(height);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(0,0,c.dp(5),0);dims.addView(left,lp);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-2,1);rp.setMargins(c.dp(5),0,0,0);dims.addView(right,rp);card.addView(dims);
  CheckBox lock=new CheckBox(c);lock.setText(tr("Rapport d’aspect fixe","Keep aspect ratio","Mantener proporciones"));lock.setTextColor(MainActivity.FG);lock.setChecked(locked);card.addView(lock);
  estimate=c.text("",13,MainActivity.MUTED);card.addView(estimate);c.gap(card,8);
  LinearLayout presets=c.row();for(int size:new int[]{1080,2048,3000}){Button b=c.button(size+" px",0xff27334e);b.setTextSize(12);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,c.dp(44),1);bp.setMargins(c.dp(2),0,c.dp(2),0);presets.addView(b,bp);b.setOnClickListener(v->{if(source==null||c.running)return;percent=false;unit.setChecked(false);targetW=size;targetH=locked?ImageResizer.proportional(size,originalW,originalH):size;syncFields();});}card.addView(presets);
  c.gap(card,14);card.addView(c.text(tr("Format de sortie","Output format","Formato de salida"),14,MainActivity.MUTED));
  types=new Spinner(c);ArrayAdapter<String> adapter=new ArrayAdapter<>(c,android.R.layout.simple_spinner_dropdown_item,new String[]{"JPG","PNG","WEBP"});types.setAdapter(adapter);types.setSelection(format.equals("PNG")?1:format.equals("WEBP")?2:0);card.addView(types,new LinearLayout.LayoutParams(-1,c.dp(52)));
  qualityLabel=c.text("",13,MainActivity.MUTED);card.addView(qualityLabel);qualityBar=new SeekBar(c);qualityBar.setMax(100);qualityBar.setMin(1);qualityBar.setProgress(quality);card.addView(qualityBar);
  qualityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){quality=v;showQuality();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
  types.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){format=(String)types.getSelectedItem();showQuality();}public void onNothingSelected(AdapterView<?> p){}});
  c.gap(card,12);folderText=c.text("",12,MainActivity.MUTED);card.addView(folderText);Button choose=c.button(tr("Choisir le dossier","Choose folder","Elegir carpeta"),0xff27334e);card.addView(choose,new LinearLayout.LayoutParams(-1,c.dp(46)));choose.setOnClickListener(v->{if(!c.running){waitingFolder=false;c.pickFolder();}});
  c.gap(card,12);action=c.button(tr("Redimensionner","Resize","Redimensionar"),MainActivity.ACC);card.addView(action,new LinearLayout.LayoutParams(-1,c.dp(58)));action.setOnClickListener(v->start());
  c.gap(card,8);progress=new ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setVisibility(View.GONE);card.addView(progress,new LinearLayout.LayoutParams(-1,c.dp(6)));
  result=c.text(message,14,MainActivity.FG);card.addView(result);c.gap(card,8);
  LinearLayout resultActions=c.row();open=c.button(tr("Ouvrir","Open","Abrir"),0xff27334e);share=c.button(tr("Partager","Share","Compartir"),0xff27334e);resultActions.addView(open,new LinearLayout.LayoutParams(0,c.dp(46),1));LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,c.dp(46),1);sp.setMargins(c.dp(8),0,0,0);resultActions.addView(share,sp);card.addView(resultActions);
  open.setOnClickListener(v->{if(lastOutput!=null)try{c.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(lastOutput,c.getContentResolver().getType(lastOutput)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}catch(Exception e){c.toast(MainActivity.detail(e));}});
  share.setOnClickListener(v->{if(lastOutput!=null)try{Intent i=new Intent(Intent.ACTION_SEND).setType(c.getContentResolver().getType(lastOutput)).putExtra(Intent.EXTRA_STREAM,lastOutput).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("image",lastOutput));c.startActivity(Intent.createChooser(i,tr("Partager l’image","Share image","Compartir imagen")));}catch(Exception e){c.toast(MainActivity.detail(e));}});
  width.addTextChangedListener(watcher(true));height.addTextChangedListener(watcher(false));
  unit.setOnCheckedChangeListener((b,x)->{if(!editing){percent=x;syncFields();}});
  lock.setOnCheckedChangeListener((b,x)->{locked=x;if(x&&originalW>0&&targetW>0){targetH=ImageResizer.proportional(targetW,originalW,originalH);syncFields();}});
  update();
 }
 EditText field(){EditText e=new EditText(c);e.setSingleLine(true);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setTextColor(MainActivity.FG);e.setTextSize(19);e.setPadding(c.dp(12),c.dp(10),c.dp(12),c.dp(10));e.setBackground(c.bg(0xff28314a));e.setLayoutParams(new LinearLayout.LayoutParams(-1,c.dp(54)));return e;}
 TextWatcher watcher(boolean isWidth){return new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){if(editing||originalW==0)return;int v=parse(s.toString());int value=percent&&v>0?ImageResizer.percent(isWidth?originalW:originalH,v):v;if(isWidth){targetW=value;if(locked&&value>0)targetH=ImageResizer.proportional(value,originalW,originalH);}else{targetH=value;if(locked&&value>0)targetW=ImageResizer.proportional(value,originalH,originalW);}if(locked&&value>0){editing=true;EditText other=isWidth?height:width;other.setText(display(isWidth?targetH:targetW,isWidth?originalH:originalW));editing=false;}showEstimate();}public void afterTextChanged(Editable e){}};}
 int parse(String s){try{return Integer.parseInt(s);}catch(Exception e){return 0;}}
 String display(int v,int original){if(v<=0||original<=0)return "";return String.valueOf(percent?Math.max(1,Math.round(v*100.0/original)):v);}
 void syncFields(){editing=true;width.setText(display(targetW,originalW));height.setText(display(targetH,originalH));editing=false;showEstimate();}
 void showEstimate(){boolean valid=false;try{ImageResizer.validate(targetW,targetH);valid=source!=null;}catch(Exception ignored){}estimate.setText(source==null?tr("Sélectionnez une image pour commencer.","Select an image to begin.","Selecciona una imagen para empezar."):targetW+" × "+targetH+" px"+(valid?"":tr(" — limite : 8192 px / 25 Mpx"," — limit: 8192 px / 25 MP"," — límite: 8192 px / 25 MP")));action.setEnabled(valid&&!c.running);}
 void showQuality(){if(qualityLabel==null)return;boolean active=!format.equals("PNG");qualityBar.setEnabled(active);qualityLabel.setText(active?tr("Qualité","Quality","Calidad")+" : "+quality+" %":tr("PNG : compression sans perte","PNG: lossless compression","PNG: compresión sin pérdida"));}
 void updateFolder(){if(folderText!=null)folderText.setText(c.folder==null?tr("Téléchargements / Sync 30 Converter","Downloads / Sync 30 Converter","Descargas / Sync 30 Converter"):c.folder.getLastPathSegment());}
 void update(){
  original.setText(source==null?tr("Aucune image sélectionnée","No image selected","Ninguna imagen seleccionada"):c.name(source)+" • "+originalW+" × "+originalH+" px");preview.setImageBitmap(thumbnail);preview.setVisibility(thumbnail==null?View.GONE:View.VISIBLE);
  syncFields();showQuality();updateFolder();result.setText(message);open.setEnabled(lastOutput!=null);share.setEnabled(lastOutput!=null);
 }
 void picked(Uri uri){
  if(c.running||uri==null)return;c.running=true;action.setEnabled(false);progress.setVisibility(View.VISIBLE);result.setText(tr("Chargement de l’image…","Loading image…","Cargando imagen…"));
  c.worker.execute(()->{try{
   int[] d=ImageResizer.dimensions(c,uri);Bitmap bmp=ImageResizer.decode(c,uri,720);
   c.runOnUiThread(()->{if(thumbnail!=null)thumbnail.recycle();thumbnail=bmp;source=uri;originalW=d[0];originalH=d[1];targetW=d[0];targetH=d[1];lastOutput=null;message="";c.running=false;progress.setVisibility(View.GONE);update();});
  }catch(Exception|OutOfMemoryError e){c.runOnUiThread(()->{c.running=false;progress.setVisibility(View.GONE);message=MainActivity.detail(e);update();});}});
 }
 void start(){
  if(c.running||source==null)return;try{ImageResizer.validate(targetW,targetH);}catch(Exception e){c.toast(MainActivity.detail(e));return;}
  if(c.folder==null&&Build.VERSION.SDK_INT<29){waitingFolder=true;c.pickFolder();return;}
  Uri input=source,folder=c.folder;int w=targetW,h=targetH,q=quality;String fmt=format;String base=c.name(input).replaceFirst("\\.[^.]+$","");if(base.isEmpty())base="image";final String outputName=base+"-"+w+"x"+h+"."+fmt.toLowerCase(Locale.ROOT);
  c.running=true;action.setEnabled(false);progress.setVisibility(View.VISIBLE);result.setText(tr("Redimensionnement…","Resizing…","Redimensionando…"));
  c.worker.execute(()->{File temp=null;try{
   temp=File.createTempFile("resize-","."+fmt.toLowerCase(Locale.ROOT),c.getCacheDir());ImageResizer.resize(c,input,temp,w,h,fmt,q);long bytes=temp.length();Uri saved=OutputStore.save(c,temp,outputName,Converter.outputMime(fmt),folder);c.addHistory(c.name(saved),saved);
   c.runOnUiThread(()->{lastOutput=saved;message=tr("Image enregistrée","Image saved","Imagen guardada")+" : "+w+" × "+h+" px • "+String.format(Locale.ROOT,"%.2f Mo",bytes/1048576.0)+"\n"+c.name(saved);c.running=false;progress.setVisibility(View.GONE);update();});
  }catch(Exception|LinkageError|OutOfMemoryError e){c.runOnUiThread(()->{message=MainActivity.detail(e);c.running=false;progress.setVisibility(View.GONE);update();new AlertDialog.Builder(c).setTitle(tr("Erreur","Error","Error")).setMessage(message).setPositiveButton("OK",null).show();});}
  finally{if(temp!=null)temp.delete();}});
 }
}
