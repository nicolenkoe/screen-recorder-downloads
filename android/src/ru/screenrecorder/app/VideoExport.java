package ru.screenrecorder.app;

import android.content.*;import android.media.*;import android.net.Uri;import android.os.*;import android.provider.MediaStore;
import androidx.media3.common.*;import androidx.media3.common.util.UnstableApi;import androidx.media3.effect.Presentation;import androidx.media3.transformer.*;
import java.io.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;

@UnstableApi
final class VideoExport {
 interface Progress {void update(String text);}
 static final class Options {
  final int height;final boolean split;final long limit;
  Options(int height,boolean split){this(height,split,ExportPolicy.LIMIT);}
  Options(int height,boolean split,long limit){if(limit<=0||limit>ExportPolicy.LIMIT)throw new IllegalArgumentException("Неверный лимит");this.height=height;this.split=split;this.limit=limit;}
 }
 static final class Prepared implements AutoCloseable {
  final File directory;final ArrayList<File> files=new ArrayList<>();final Options options;final String key;long bytes;
  Prepared(File dir,Options options,String key){directory=dir;this.options=options;this.key=key;}
  public void close(){File[] children=directory.listFiles();if(children!=null)for(File f:children)f.delete();directory.delete();}
 }
 static void check()throws InterruptedException{if(Thread.currentThread().isInterrupted())throw new InterruptedException("Операция отменена");}
 static Prepared prepare(Context context,Uri input,List<double[]> keep,Options options,Progress progress)throws Exception{
  double seconds=ExportPolicy.duration(keep);File dir=new File(context.getCacheDir(),"video-export-"+UUID.randomUUID());if(!dir.mkdirs())throw new IOException("Нет места для подготовки видео");Prepared result=new Prepared(dir,options,ExportPolicy.key(keep,options.height,options.split));boolean ok=false;
  try{
   if(options.split){
    int rate=ExportPolicy.highRate(options.height);double position=0,chunk=Math.max(.5,options.limit*8*.75/(rate+ExportPolicy.AUDIO_RATE));
    while(position<seconds-.00001){check();if(result.files.size()>=10000)throw new IOException("Слишком много частей");double length=Math.min(chunk,seconds-position);File part=new File(dir,"part-"+result.files.size()+".mp4");
     progress.update("Готовим часть "+(result.files.size()+1));render(context,input,ExportPolicy.slice(keep,position,position+length),options.height,rate,part,progress);
     if(part.length()>options.limit){part.delete();if(length<=.5)throw new IOException("Не удаётся уложить часть в лимит. Выберите меньшее разрешение.");chunk=Math.max(.5,length/2);continue;}
     verify(part);result.files.add(part);result.bytes+=part.length();position+=length;
     if(part.length()>0)chunk=Math.max(.5,Math.min(chunk*2,length*options.limit*.78/part.length()));
    }
   }else{
    int rate=ExportPolicy.initialRate(seconds,options.height,options.limit),bestRate=-1;File best=null;
    for(int attempt=0;attempt<5;attempt++){
     check();progress.update("Подбираем качество: попытка "+(attempt+1));File candidate=new File(dir,"candidate-"+attempt+".mp4");render(context,input,keep,options.height,rate,candidate,progress);verify(candidate);long size=candidate.length();
     if(size<=options.limit){if(rate>bestRate){if(best!=null)best.delete();best=candidate;bestRate=rate;}else candidate.delete();
      if(rate>=ExportPolicy.highRate(options.height)||size>=options.limit*.92)break;
      int next=(int)Math.min(ExportPolicy.highRate(options.height),Math.max(rate+64000L,rate*(options.limit*.94/size)));if(next<=rate)break;rate=next;
     }else{candidate.delete();int next=(int)(rate*(options.limit*.84/size));if(next<ExportPolicy.MIN_RATE)break;rate=next;}
    }
    if(best==null)throw new IOException("Не удалось сжать до 32 МБ. Уменьшите разрешение или включите разбиение.");result.files.add(best);result.bytes=best.length();
   }
   check();ok=true;return result;
  }finally{if(!ok)result.close();}
 }
 static void verify(File file)throws Exception{
  if(!file.isFile()||file.length()==0)throw new IOException("Видеофайл пуст");MediaExtractor ex=new MediaExtractor();try{ex.setDataSource(file.getAbsolutePath());int video=-1;for(int i=0;i<ex.getTrackCount();i++)if(ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith("video/")){video=i;break;}if(video<0)throw new IOException("Не получена видеодорожка");ex.selectTrack(video);if(ex.getSampleTime()<0)throw new IOException("Не получены кадры видео");}finally{ex.release();}
 }
 static void render(Context context,Uri input,List<double[]> ranges,int height,int rate,File output,Progress progress)throws Exception{
  int requestedHeight=height;if(height>0){MediaMetadataRetriever meta=new MediaMetadataRetriever();try{meta.setDataSource(context,input);String rotation=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);int rawWidth=Integer.parseInt(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)),rawHeight=Integer.parseInt(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));boolean rotated="90".equals(rotation)||"270".equals(rotation);int displayWidth=rotated?rawHeight:rawWidth,displayHeight=rotated?rawWidth:rawHeight;requestedHeight=Math.max(2,(int)Math.round(displayHeight*Math.min(1.,height/(double)Math.min(displayWidth,displayHeight))));}finally{meta.release();}}final int outputHeight=requestedHeight;
  Handler main=new Handler(Looper.getMainLooper());CountDownLatch done=new CountDownLatch(1);AtomicReference<Exception> error=new AtomicReference<>();AtomicReference<Transformer> engine=new AtomicReference<>();
  main.post(()->{try{
   ArrayList<EditedMediaItem> items=new ArrayList<>();for(double[] r:ranges){MediaItem media=new MediaItem.Builder().setUri(input).setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder().setStartPositionMs(Math.round(r[0]*1000)).setEndPositionMs(Math.round(r[1]*1000)).build()).build();
    EditedMediaItem.Builder item=new EditedMediaItem.Builder(media);if(outputHeight>0)item.setEffects(new Effects(Collections.emptyList(),Collections.singletonList(Presentation.createForHeight(outputHeight))));items.add(item.build());
   }
   DefaultEncoderFactory encoders=new DefaultEncoderFactory.Builder(context).setEnableFallback(true).setRequestedVideoEncoderSettings(new VideoEncoderSettings.Builder().setBitrate(rate).build()).setRequestedAudioEncoderSettings(new AudioEncoderSettings.Builder().setBitrate(ExportPolicy.AUDIO_RATE).build()).build();
   Transformer transformer=new Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC).setEncoderFactory(encoders).addListener(new Transformer.Listener(){public void onCompleted(Composition c,ExportResult r){done.countDown();}public void onError(Composition c,ExportResult r,ExportException e){error.set(e);done.countDown();}}).build();
   engine.set(transformer);transformer.start(new Composition.Builder(new EditedMediaItemSequence.Builder(items).build()).build(),output.getAbsolutePath());
  }catch(Exception e){error.set(e);done.countDown();}});
  long deadline=SystemClock.elapsedRealtime()+30*60*1000;
  try{while(!done.await(300,TimeUnit.MILLISECONDS)){check();if(SystemClock.elapsedRealtime()>deadline)throw new IOException("Превышено время обработки. Выберите меньший фрагмент.");main.post(()->{Transformer tr=engine.get();if(tr!=null&&done.getCount()!=0){ProgressHolder p=new ProgressHolder();tr.getProgress(p);progress.update("Обработка видео: "+p.progress+"%");}});}}
  catch(Exception e){CountDownLatch canceled=new CountDownLatch(1);main.post(()->{try{Transformer tr=engine.get();if(tr!=null)tr.cancel();}finally{canceled.countDown();}});try{canceled.await(10,TimeUnit.SECONDS);}catch(InterruptedException ignored){}throw e;}
  if(error.get()!=null)throw new IOException("Не удалось перекодировать видео: "+error.get().getMessage(),error.get());check();
 }
 static ArrayList<Uri> save(Context context,Prepared prepared)throws Exception{
  ArrayList<Uri> created=new ArrayList<>();boolean ok=false;long stamp=System.currentTimeMillis();
  try{for(int i=0;i<prepared.files.size();i++){check();File file=prepared.files.get(i);if(!file.isFile()||file.length()==0||file.length()>prepared.options.limit)throw new IOException("Файл не прошёл проверку лимита");ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.DISPLAY_NAME,"Видео_"+stamp+(prepared.files.size()>1?String.format(Locale.ROOT,"_часть_%03d",i+1):"")+".mp4");v.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");v.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/ScreenRecorder");v.put(MediaStore.Video.Media.IS_PENDING,1);Uri uri=context.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IOException("Не удалось создать файл в галерее");created.add(uri);long copied=0;
    try(InputStream in=new FileInputStream(file);OutputStream out=context.getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("Нет доступа к файлу");byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;){check();out.write(b,0,n);copied+=n;}}
    if(copied!=file.length()||copied>prepared.options.limit)throw new IOException("Ошибка сохранения размера");
   }
   check();ContentValues ready=new ContentValues();ready.put(MediaStore.Video.Media.IS_PENDING,0);for(Uri uri:created){check();if(context.getContentResolver().update(uri,ready,null,null)!=1)throw new IOException("Не удалось завершить сохранение");}ok=true;return created;
  }finally{if(!ok)for(Uri uri:created)try{context.getContentResolver().delete(uri,null,null);}catch(Exception ignored){}}
 }
}
