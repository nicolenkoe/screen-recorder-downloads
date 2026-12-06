package ru.screenrecorder.app;
import android.app.*;import android.content.*;import android.graphics.*;import android.media.*;import android.net.Uri;import android.os.*;import android.view.*;import android.widget.*;import android.text.*;import java.util.*;
final class EditorUi {
 final MainActivity a;final Uri input;final String name;VideoView video;TextView clock,note;SeekBar seek;EditText from,to;Spinner rangesView;Film film;Button save;RadioButton keepMode,removeMode;MediaPlayer player;Spinner exportQuality;CheckBox split32;TextView sizeText;Button calculate,cancelExport,shareOutput;volatile VideoExport.Prepared prepared;ArrayList<Uri> saved=new ArrayList<>();int restorePosition;
 final ArrayList<double[]> ranges=new ArrayList<>();double duration=0;int active=0,generation;boolean remove=false,updating=false,dragging=false;volatile boolean closed=false,busy=false;ProgressDialog analysisDialog;Thread exportThread;Handler handler=new Handler();Bitmap[] thumbnails=new Bitmap[12];
 EditorUi(MainActivity activity,Uri uri,String title){a=activity;input=uri;name=title;}
 void show(){
  a.base("Просмотр и обрезка");TextView back=a.text("← Галерея",14);back.setOnClickListener(v->askClose());a.body.addView(back);a.body.addView(a.text(name,16));
  video=new VideoView(a);a.body.addView(video,new LinearLayout.LayoutParams(-1,Math.max(a.dp(120),a.unit(230))));video.setVideoURI(input);
  clock=a.text("Загрузка видео…",18);a.body.addView(clock);seek=new SeekBar(a);seek.setMax(10000);a.body.addView(seek);
  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){dragging=true;video.pause();}public void onStopTrackingTouch(SeekBar b){dragging=false;position(duration*b.getProgress()/10000.);}public void onProgressChanged(SeekBar b,int p,boolean user){if(user)time(duration*p/10000.);}});
  a.button("Воспроизвести / Пауза",()->{if(video.isPlaying())video.pause();else video.start();},false);
  RadioGroup modes=new RadioGroup(a);modes.setOrientation(1);keepMode=new RadioButton(a);keepMode.setText("Оставить выделенное");removeMode=new RadioButton(a);removeMode.setText("Удалить выделенное");for(RadioButton r:new RadioButton[]{keepMode,removeMode}){r.setTextColor(MainActivity.TEXT);r.setTextSize(16*a.font());r.setId(View.generateViewId());modes.addView(r);}if(remove)removeMode.setChecked(true);else keepMode.setChecked(true);modes.setOnCheckedChangeListener((g,id)->{remove=id==removeMode.getId();if(film!=null)film.invalidate();changed();});a.body.addView(modes);
  film=new Film();a.body.addView(film,new LinearLayout.LayoutParams(-1,a.dp(150)));
  a.body.addView(a.text("Потяните края. Долгое нажатие на оставленный кусочек — сохранить его отдельно.",14));
  LinearLayout fields=new LinearLayout(a);from=new EditText(a);to=new EditText(a);for(EditText e:new EditText[]{from,to}){e.setTextColor(MainActivity.TEXT);e.setTextSize(17*a.font());e.setInputType(8194);fields.addView(e,new LinearLayout.LayoutParams(0,-2,1));}from.setHint("Начало, с");to.setHint("Конец, с");a.body.addView(fields);
  TextWatcher watcher=new TextWatcher(){public void beforeTextChanged(CharSequence s,int p,int c,int after){}public void onTextChanged(CharSequence s,int p,int before,int c){if(!updating&&validFields()){refreshRangeNames();film.invalidate();changed();}}public void afterTextChanged(Editable e){}};from.addTextChangedListener(watcher);to.addTextChangedListener(watcher);
  rangesView=new Spinner(a);a.body.addView(rangesView);rangesView.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int index,long id){if(!busy&&!updating&&index<ranges.size()&&index!=active){active=index;fields();position(ranges.get(active)[0]);}}});
  a.button("+ Добавить фрагмент",()->{if(busy||duration<=0)return;if(!validFields()){a.message("Исправьте границы текущего фрагмента");return;}if(ranges.size()>=EditPlan.MAX){a.message("Можно выделить до 64 фрагментов");return;}double start=Math.min(video.getCurrentPosition()/1000.,Math.max(0,duration-.1));ranges.add(new double[]{start,Math.min(duration,start+Math.max(.1,Math.min(5,duration/4)))});active=ranges.size()-1;fields();},false);
  a.button("Убрать фрагмент",()->{if(busy||ranges.isEmpty())return;if(ranges.size()>1){ranges.remove(active);active=Math.min(active,ranges.size()-1);}else{ranges.set(0,new double[]{0,duration});keepMode.setChecked(true);}fields();},false);
  a.button("Начало — текущий кадр",()->{if(!ranges.isEmpty()){ranges.get(active)[0]=Math.min(video.getCurrentPosition()/1000.,ranges.get(active)[1]-.01);fields();}},false);
  a.button("Конец — текущий кадр",()->{if(!ranges.isEmpty()){ranges.get(active)[1]=Math.max(video.getCurrentPosition()/1000.,ranges.get(active)[0]+.01);fields();}},false);
  a.button("Убрать паузы…",()->pauseSettings(),false);
  note=a.text("Копия сохраняется отдельно. Исходник не меняется. Перекодирование сохраняет выбранные границы и звук.",14);a.body.addView(note);
  exportFooter();
  final VideoView current=video;video.setOnPreparedListener(p->{if(closed||video!=current)return;player=p;duration=video.getDuration()/1000.;if(ranges.isEmpty())ranges.add(new double[]{0,duration});fields();video.seekTo(Math.max(1,restorePosition));if(thumbnails[0]==null)thumbnails();handler.post(tick);});
  video.setOnErrorListener((m,w,e)->{if(closed||video!=current)return true;a.message("Не удалось воспроизвести файл. Поддержка формата зависит от Android.");return true;});
  if(duration>0&&!ranges.isEmpty())fields();
 }
 void pauseSettings(){
  if(busy||duration<=0)return;EditText seconds=new EditText(a);seconds.setInputType(8194);seconds.setText(a.prefs.getString("pauseRetain","1"));
  LinearLayout box=new LinearLayout(a);box.setOrientation(1);box.setPadding(a.dp(20),0,a.dp(20),0);box.addView(a.text("Оставлять неподвижный участок не длиннее (секунд). Анализ заменит текущее выделение. При включённой защите звуковые участки сохраняются. Если выключить защиту, звук внутри вырезок удалится.\n\nAndroid: проверка картинки каждые 0,2 с. Короткие движения могут быть пропущены — проверьте результат.",14));box.addView(seconds);Switch protect=new Switch(a);protect.setText("Сохранять речь и звук");protect.setTextColor(MainActivity.TEXT);protect.setChecked(a.prefs.getBoolean("protectPauseSound",true));box.addView(protect);box.addView(a.text("Защищаем любой звук громче −50 дБ, с запасом 0,25 с. Это защита звука, а не распознавание речи. Выключите для обработки только по картинке.",14));
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle("Убрать паузы").setView(box).setNegativeButton("Отмена",null).setPositiveButton("Найти паузы",null).create();dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{
   try{double retain=Double.parseDouble(seconds.getText().toString().replace(',','.'));PausePlan.cuts(Collections.emptyList(),duration,retain);a.prefs.edit().putString("pauseRetain",seconds.getText().toString()).apply();a.prefs.edit().putBoolean("protectPauseSound",protect.isChecked()).apply();dialog.dismiss();findPauses(retain,protect.isChecked());}catch(Exception e){seconds.setError("Укажите число от 0,1 до 600");}
  }));dialog.show();
 }
 void findPauses(double retain,boolean protect){
  busy=true;video.pause();save.setEnabled(false);note.setText("Ищем неподвижные участки… Исходник не изменяется.");
  ProgressDialog progress=new ProgressDialog(a);analysisDialog=progress;progress.setMessage("Ищем неподвижные участки…");progress.setCancelable(false);progress.setButton(-2,"Отменить",(d,w)->{if(exportThread!=null)exportThread.interrupt();});progress.show();
  exportThread=new Thread(()->{try{ArrayList<double[]> detected=PauseDetector.find(a,input,duration,retain);ArrayList<double[]> cuts=protect?PausePlan.protect(detected,SoundProtection.find(a,input,duration),duration):detected;a.runOnUiThread(()->{progress.dismiss();busy=false;if(closed)return;save.setEnabled(true);if(cuts.isEmpty()){note.setText("Нет подходящих пауз: картинка меняется либо звук защищён. Выделение не изменено.");return;}ranges.clear();ranges.addAll(cuts);active=0;removeMode.setChecked(true);fields();position(cuts.get(0)[0]);double removed=0;for(double[] r:cuts)removed+=r[1]-r[0];note.setText(String.format(Locale.US,"Найдено пауз: %d. Предлагается убрать %.2f с. Защита звука учитывает выбранный режим. Проверьте шкалу. На Android границы сохранения зависят от ключевых кадров.",cuts.size(),removed));});}catch(Exception e){a.runOnUiThread(()->{progress.dismiss();busy=false;if(!closed){save.setEnabled(true);note.setText(e instanceof InterruptedException?"Анализ отменён. Выделение не изменено.":"Не удалось проанализировать видео: "+e.getMessage());}});}},"video-pause-analysis");exportThread.start();
 }
 void time(double seconds){if(clock!=null)clock.setText(EditPlan.clock(seconds)+" / "+EditPlan.clock(duration)+"\n"+String.format(Locale.US,"Текущая позиция: %.3f с",seconds));}
 void position(double seconds){video.pause();video.seekTo((int)(Math.max(0,Math.min(duration,seconds))*1000));time(seconds);if(!dragging)seek.setProgress(duration>0?(int)(seconds*10000/duration):0);film.invalidate();}
 boolean validFields(){
  if(ranges.isEmpty()||busy)return false;try{double start=Double.parseDouble(from.getText().toString().replace(',','.')),end=Double.parseDouble(to.getText().toString().replace(',','.'));if(!Double.isFinite(start)||!Double.isFinite(end)||start<0||end<=start||end>duration+.001)return false;ranges.set(active,new double[]{start,Math.min(duration,end)});return true;}catch(Exception e){return false;}
 }
 void fields(){if(ranges.isEmpty())return;updating=true;from.setText(String.format(Locale.US,"%.3f",ranges.get(active)[0]));to.setText(String.format(Locale.US,"%.3f",ranges.get(active)[1]));updating=false;refreshRangeNames();film.invalidate();changed();}
 void refreshRangeNames(){if(rangesView==null)return;updating=true;ArrayList<String> labels=new ArrayList<>();for(int i=0;i<ranges.size();i++)labels.add((i+1)+". "+EditPlan.clock(ranges.get(i)[0])+" — "+EditPlan.clock(ranges.get(i)[1]));rangesView.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,labels));rangesView.setSelection(active);updating=false;}
 int selectedHeight(){int[] values={0,1080,720,480,360,240};return values[Math.max(0,Math.min(5,exportQuality.getSelectedItemPosition()))];}
 void exportFooter(){
  LinearLayout footer=new LinearLayout(a);footer.setOrientation(1);footer.setPadding(a.dp(12),a.dp(4),a.dp(12),a.dp(8));footer.setBackground(a.round(MainActivity.SURFACE));
  exportQuality=new Spinner(a);exportQuality.setMinimumHeight(a.dp(48));exportQuality.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,new String[]{"Исходное разрешение · до 32 МБ","1080p · до 32 МБ","720p · до 32 МБ","480p · до 32 МБ","360p · до 32 МБ","240p · до 32 МБ"}));exportQuality.setSelection(Math.max(0,Math.min(5,a.prefs.getInt("exportQuality",2))));footer.addView(exportQuality);
  split32=new CheckBox(a);split32.setText("Разделить на файлы до 32 МБ");split32.setTextColor(MainActivity.TEXT);split32.setTextSize(15*a.font());split32.setMinHeight(a.dp(48));split32.setChecked(a.prefs.getBoolean("exportSplit",false));footer.addView(split32);
  sizeText=a.text("Точный размер — «Рассчитать размер»",14);sizeText.setMaxLines(3);footer.addView(sizeText);
  LinearLayout buttons=new LinearLayout(a);calculate=footerButton("Рассчитать размер",()->startExport(false,false),false);save=footerButton("Сохранить копию",()->startExport(true,false),true);buttons.addView(calculate,new LinearLayout.LayoutParams(0,-2,1));buttons.addView(save,new LinearLayout.LayoutParams(0,-2,1));footer.addView(buttons);
  cancelExport=footerButton("Отменить обработку",()->{if(exportThread!=null)exportThread.interrupt();},false);cancelExport.setVisibility(View.GONE);footer.addView(cancelExport);
  shareOutput=footerButton("Поделиться сохранённым видео",()->shareSaved(),false);shareOutput.setVisibility(saved.isEmpty()?View.GONE:View.VISIBLE);footer.addView(shareOutput);
  a.root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
  exportQuality.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int index,long id){a.prefs.edit().putInt("exportQuality",index).apply();changed();}});split32.setOnCheckedChangeListener((b,on)->{a.prefs.edit().putBoolean("exportSplit",on).apply();changed();});changed();
 }
 Button footerButton(String label,Runnable action,boolean primary){Button b=new Button(a);b.setText(label);b.setAllCaps(false);b.setTextSize(15*a.font());b.setTextColor(primary?MainActivity.BG:MainActivity.TEXT);b.setBackground(a.round(primary?MainActivity.MINT:MainActivity.SURFACE));b.setMinHeight(a.dp(48));b.setOnClickListener(v->action.run());return b;}
 void enable(View view,boolean enabled){view.setEnabled(enabled);if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)enable(group.getChildAt(i),enabled);}}
 void working(boolean on){busy=on;enable(a.body,!on);exportQuality.setEnabled(!on);split32.setEnabled(!on);save.setEnabled(!on&&duration>0);calculate.setEnabled(!on&&duration>0);shareOutput.setEnabled(!on);cancelExport.setVisibility(on?View.VISIBLE:View.GONE);}
 String currentKey(){return ExportPolicy.key(EditPlan.keep(ranges,duration,remove),selectedHeight(),split32.isChecked());}
 void changed(){
  if(sizeText==null||busy||duration<=0)return;String key;try{key=currentKey();}catch(Exception e){key="invalid";}
  if(prepared!=null&&!prepared.key.equals(key)){prepared.close();prepared=null;saved.clear();if(shareOutput!=null)shareOutput.setVisibility(View.GONE);}
  if(prepared!=null)showSize(prepared);else sizeText.setText("Лимит каждой копии: 32 МБ. Точный размер — «Рассчитать размер».");save.setEnabled(true);calculate.setEnabled(true);
 }
 void showSize(VideoExport.Prepared p){long max=0;for(java.io.File f:p.files)max=Math.max(max,f.length());sizeText.setText(p.files.size()==1?String.format(Locale.US,"Рассчитано: %.2f МБ · %d байт",p.bytes/1048576.,p.bytes):String.format(Locale.US,"Частей: %d · самая большая %.2f МБ · всего %.2f МБ",p.files.size(),max/1048576.,p.bytes/1048576.));}
 void startExport(boolean publish,boolean single){if(busy||duration<=0)return;try{if(!validFields())throw new Exception("Проверьте границы");runExport(EditPlan.keep(ranges,duration,remove),single,publish);}catch(Exception e){a.message(e.getMessage());}}
 void export(List<double[]> keep,boolean single){runExport(keep,single,true);}
 void runExport(List<double[]> keep,boolean single,boolean publish){
  if(busy)return;if(keep.isEmpty()){a.message("После обрезки не остаётся видео");return;}ArrayList<double[]> copy=new ArrayList<>();for(double[] r:keep)copy.add(r.clone());VideoExport.Options options=new VideoExport.Options(selectedHeight(),split32.isChecked());String key=ExportPolicy.key(copy,options.height,options.split);working(true);video.pause();sizeText.setText("Подготавливаем видео… Исходник не изменяется.");
  exportThread=new Thread(()->{VideoExport.Prepared result=null;try{
   if(prepared!=null&&prepared.key.equals(key))result=prepared;else{if(prepared!=null){prepared.close();prepared=null;}result=VideoExport.prepare(a.getApplicationContext(),input,copy,options,text->a.runOnUiThread(()->{if(!closed)sizeText.setText(text);}));}
   final VideoExport.Prepared ready=result;
   if(publish){ArrayList<Uri> output=VideoExport.save(a,ready);a.runOnUiThread(()->{if(closed){ready.close();return;}prepared=ready;saved=output;working(false);showSize(ready);shareOutput.setVisibility(View.VISIBLE);note.setText("Сохранено файлов: "+output.size()+". Каждый не больше 32 МБ. Исходник не изменён.");});}
   else a.runOnUiThread(()->{if(closed){ready.close();return;}prepared=ready;working(false);showSize(ready);note.setText("Размер измерен по готовым файлам. «Сохранить копию» сохранит их без повторного сжатия.");});
  }catch(Exception e){if(result!=null&&result!=prepared)result.close();a.runOnUiThread(()->{if(!closed){working(false);sizeText.setText(e instanceof InterruptedException?"Обработка отменена. Исходник сохранён.":"Не удалось подготовить видео");if(!(e instanceof InterruptedException))a.message(e.getMessage());}});}finally{ExportService.end(a.getApplicationContext(),Thread.currentThread());}},"video-compress");
  try{ExportService.begin(a,exportThread);exportThread.start();}catch(Exception e){working(false);a.message("Не удалось начать обработку: "+e.getMessage());}
 }
 void shareSaved(){if(saved.isEmpty()){a.message("Сначала сохраните сжатую копию");return;}Intent i=new Intent(saved.size()==1?Intent.ACTION_SEND:Intent.ACTION_SEND_MULTIPLE).setType("video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);if(saved.size()==1)i.putExtra(Intent.EXTRA_STREAM,saved.get(0));else i.putParcelableArrayListExtra(Intent.EXTRA_STREAM,saved);ClipData clips=ClipData.newRawUri("Видео",saved.get(0));for(int n=1;n<saved.size();n++)clips.addItem(new ClipData.Item(saved.get(n)));i.setClipData(clips);a.startActivity(Intent.createChooser(i,"Отправить подготовленное видео"));}
 void restyle(){if(busy)return;restorePosition=video.getCurrentPosition();handler.removeCallbacks(tick);generation++;video.stopPlayback();show();}

 void piece(double at){
  if(busy||duration<=0)return;try{List<double[]> keep=EditPlan.keep(ranges,duration,remove);for(double[] r:keep)if(at>=r[0]&&at<=r[1]){new AlertDialog.Builder(a).setTitle(EditPlan.clock(r[0])+" — "+EditPlan.clock(r[1])).setItems(new String[]{"Сохранить этот фрагмент отдельно"},(d,w)->export(Collections.singletonList(r),true)).show();return;}a.message("Этот участок помечен на удаление.");}catch(Exception e){a.message(e.getMessage());}
 }
 void thumbnails(){int epoch=++generation;new Thread(()->{MediaMetadataRetriever meta=new MediaMetadataRetriever();try{meta.setDataSource(a,input);for(int i=0;i<thumbnails.length&&!closed;i++){Bitmap b=meta.getScaledFrameAtTime((long)(duration*(i+.5)/thumbnails.length*1000000),MediaMetadataRetriever.OPTION_CLOSEST_SYNC,160,90);final int index=i;a.runOnUiThread(()->{if(!closed&&generation==epoch){thumbnails[index]=b;film.invalidate();}else if(b!=null)b.recycle();});}}catch(Exception ignored){}finally{try{meta.release();}catch(Exception ignored){}}},"filmstrip-thumbnails").start();}
 final Runnable tick=new Runnable(){public void run(){if(closed)return;if(!dragging){double at=video.getCurrentPosition()/1000.;time(at);seek.setProgress(duration>0?(int)(at*10000/duration):0);film.invalidate();}handler.postDelayed(this,150);}};
 void askClose(){if(busy)new AlertDialog.Builder(a).setMessage("Отменить сохранение копии и выйти? Исходник останется.").setNegativeButton("Остаться",null).setPositiveButton("Выйти",(d,w)->{close();a.gallery();}).show();else{close();a.gallery();}}
 void close(){closed=true;if(prepared!=null){prepared.close();prepared=null;}if(analysisDialog!=null)analysisDialog.dismiss();if(exportThread!=null)exportThread.interrupt();generation++;handler.removeCallbacks(tick);if(video!=null)video.stopPlayback();for(Bitmap b:thumbnails)if(b!=null&&!b.isRecycled())b.recycle();}
 final class Film extends View{
  final Paint paint=new Paint(3);final GestureDetector gesture;int handle=-1;float left,right,top,bottom;
  Film(){super(a);setLayerType(View.LAYER_TYPE_SOFTWARE,null);gesture=new GestureDetector(a,new GestureDetector.SimpleOnGestureListener(){public boolean onDown(android.view.MotionEvent e){return true;}public void onLongPress(android.view.MotionEvent e){if(handle<0)piece(at(e.getX()));}});}
  double at(float x){return Math.max(0,Math.min(duration,duration*(x-left)/Math.max(1,right-left)));}
  float x(double sec){return left+(float)(duration>0?(right-left)*sec/duration:0);}
  protected void onDraw(Canvas c){
   super.onDraw(c);left=a.dp(14);right=getWidth()-a.dp(14);top=a.dp(16);bottom=a.dp(106);paint.setColor(MainActivity.SURFACE);c.drawRoundRect(left,top,right,bottom,a.dp(8),a.dp(8),paint);
   for(int i=0;i<thumbnails.length;i++)if(thumbnails[i]!=null&&!thumbnails[i].isRecycled())c.drawBitmap(thumbnails[i],null,new RectF(left+(right-left)*i/12,top,left+(right-left)*(i+1)/12,bottom),paint);
   if(!ranges.isEmpty()&&duration>0){
    try{List<double[]> keep=EditPlan.keep(ranges,duration,remove);paint.setColor(0x99000000);c.drawRect(left,top,right,bottom,paint);for(double[] r:keep){int save=c.save();c.clipRect(x(r[0]),top,x(r[1]),bottom);for(int i=0;i<thumbnails.length;i++)if(thumbnails[i]!=null&&!thumbnails[i].isRecycled())c.drawBitmap(thumbnails[i],null,new RectF(left+(right-left)*i/12,top,left+(right-left)*(i+1)/12,bottom),null);c.restoreToCount(save);}}catch(Exception ignored){}
    for(int i=0;i<ranges.size();i++){double[] r=ranges.get(i);paint.setColor(remove?0x66ff4155:0x3370edbb);paint.setStyle(Paint.Style.FILL);c.drawRect(x(r[0]),top,x(r[1]),bottom,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(a.dp(i==active?3:1));paint.setColor(remove?0xffff4155:MainActivity.MINT);c.drawRect(x(r[0]),top,x(r[1]),bottom,paint);}paint.setStyle(Paint.Style.FILL);
    for(double edge:ranges.get(active)){float e=x(edge);paint.setColor(remove?0xffff536a:MainActivity.MINT);c.drawRoundRect(e-a.dp(8),top-a.dp(2),e+a.dp(8),bottom+a.dp(2),a.dp(6),a.dp(6),paint);paint.setColor(MainActivity.BG);paint.setStrokeWidth(a.dp(2));c.drawLine(e-a.dp(2),top+a.dp(28),e-a.dp(2),bottom-a.dp(28),paint);c.drawLine(e+a.dp(2),top+a.dp(28),e+a.dp(2),bottom-a.dp(28),paint);}
   }
   paint.setColor(MainActivity.TEXT);paint.setStrokeWidth(a.dp(2));float cursor=x(video.getCurrentPosition()/1000.);c.drawLine(cursor,top-a.dp(6),cursor,bottom+a.dp(4),paint);
   paint.setTextSize(a.dp(12));paint.setColor(MainActivity.MUTED);String end=EditPlan.clock(duration);c.drawText("00:00",left,bottom+a.dp(24),paint);c.drawText(end,Math.max(left,right-paint.measureText(end)),bottom+a.dp(24),paint);
  }
  public boolean onTouchEvent(android.view.MotionEvent e){
   if(busy||duration<=0||ranges.isEmpty())return true;gesture.onTouchEvent(e);
   if(e.getAction()==MotionEvent.ACTION_DOWN){float start=x(ranges.get(active)[0]),end=x(ranges.get(active)[1]);handle=Math.abs(e.getX()-start)<=a.dp(25)||Math.abs(e.getX()-end)<=a.dp(25)?(Math.abs(e.getX()-start)<=Math.abs(e.getX()-end)?0:1):-1;if(handle>=0)getParent().requestDisallowInterceptTouchEvent(true);video.pause();return true;}
   if(e.getAction()==MotionEvent.ACTION_MOVE&&handle>=0){double[] r=ranges.get(active);double gap=Math.min(.05,duration/100);if(handle==0)r[0]=Math.min(at(e.getX()),r[1]-gap);else r[1]=Math.max(at(e.getX()),r[0]+gap);fields();return true;}
   if(e.getAction()==MotionEvent.ACTION_UP){if(handle>=0)position(ranges.get(active)[handle]);else if(e.getEventTime()-e.getDownTime()<400)position(at(e.getX()));handle=-1;getParent().requestDisallowInterceptTouchEvent(false);return true;}
   if(e.getAction()==MotionEvent.ACTION_CANCEL){handle=-1;getParent().requestDisallowInterceptTouchEvent(false);}return true;
  }
 }
}
