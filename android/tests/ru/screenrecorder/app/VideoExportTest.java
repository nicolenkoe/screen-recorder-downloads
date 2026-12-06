package ru.screenrecorder.app;
import android.content.*;import android.media.*;import android.net.Uri;import android.os.*;import android.provider.MediaStore;
import androidx.test.ext.junit.runners.AndroidJUnit4;import androidx.test.platform.app.InstrumentationRegistry;import org.junit.*;import org.junit.runner.RunWith;
import java.io.*;import java.util.*;import java.security.*;import java.util.concurrent.atomic.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class VideoExportTest {
 Context context;Uri source;byte[] sourceHash;ArrayList<Uri> outputs=new ArrayList<>();
 byte[] hash(InputStream in)throws Exception{try(InputStream input=in){MessageDigest md=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];for(int n;(n=input.read(b))!=-1;)md.update(b,0,n);return md.digest();}}
 @Before public void setup()throws Exception{
  context=InstrumentationRegistry.getInstrumentation().getTargetContext();ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.DISPLAY_NAME,"ExportTest_input.mp4");v.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");v.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/ScreenRecorderTests");v.put(MediaStore.Video.Media.IS_PENDING,1);source=context.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,v);
  try(InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("fixture.mp4");OutputStream out=context.getContentResolver().openOutputStream(source)){byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);}v.clear();v.put(MediaStore.Video.Media.IS_PENDING,0);context.getContentResolver().update(source,v,null,null);sourceHash=hash(context.getContentResolver().openInputStream(source));
 }
 @After public void cleanup()throws Exception{if(source!=null){if(sourceHash!=null)assertArrayEquals(sourceHash,hash(context.getContentResolver().openInputStream(source)));context.getContentResolver().delete(source,null,null);}for(Uri uri:outputs)context.getContentResolver().delete(uri,null,null);}
 @Test public void lowerResolutionAndExactSave()throws Exception{
  List<double[]> keep=Arrays.asList(new double[]{0,2},new double[]{4,6});
  try(VideoExport.Prepared p=VideoExport.prepare(context,source,keep,new VideoExport.Options(240,false),s->{})){
   assertEquals(1,p.files.size());assertTrue(p.bytes>0&&p.bytes<=32000000);MediaMetadataRetriever meta=new MediaMetadataRetriever();meta.setDataSource(p.files.get(0).getAbsolutePath());assertEquals(240,Integer.parseInt(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)));long duration=Long.parseLong(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));assertTrue(duration>=3700&&duration<=4300);assertNotNull(meta.getFrameAtTime(1000000));meta.release();MediaExtractor tracks=new MediaExtractor();tracks.setDataSource(p.files.get(0).getAbsolutePath());boolean audio=false;for(int i=0;i<tracks.getTrackCount();i++)audio|=tracks.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith("audio/");tracks.release();assertTrue("sound track was lost",audio);
   byte[] expected=hash(new FileInputStream(p.files.get(0)));outputs.addAll(VideoExport.save(context,p));assertEquals(1,outputs.size());assertArrayEquals(expected,hash(context.getContentResolver().openInputStream(outputs.get(0))));
  }
 }
 @Test public void splittingChecksEveryPart()throws Exception{
  try(VideoExport.Prepared p=VideoExport.prepare(context,source,Collections.singletonList(new double[]{0,6}),new VideoExport.Options(240,true,500000),s->{})){
   assertTrue(p.files.size()>=2);for(File file:p.files){assertTrue(file.length()>0&&file.length()<=500000);VideoExport.verify(file);}outputs.addAll(VideoExport.save(context,p));assertEquals(p.files.size(),outputs.size());
   for(int i=0;i<outputs.size();i++)assertArrayEquals(hash(new FileInputStream(p.files.get(i))),hash(context.getContentResolver().openInputStream(outputs.get(i))));
  }
 }
 @Test public void cancellationTerminatesWithoutPublishing()throws Exception{
  AtomicReference<Throwable> outcome=new AtomicReference<>();Thread t=new Thread(()->{try(VideoExport.Prepared p=VideoExport.prepare(context,source,Arrays.asList(new double[]{0,6},new double[]{0,6},new double[]{0,6},new double[]{0,6}),new VideoExport.Options(720,false),s->{})){}catch(Throwable e){outcome.set(e);}});t.start();Thread.sleep(100);t.interrupt();t.join(20000);assertFalse("cancel left a worker running",t.isAlive());
 }
 @Test public void portraitKeepsOrientationAndShortEdge()throws Exception{
  File file=new File(context.getCacheDir(),"portrait-test.mp4");try(InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("portrait.mp4");OutputStream out=new FileOutputStream(file)){byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);}
  try(VideoExport.Prepared p=VideoExport.prepare(context,Uri.fromFile(file),Collections.singletonList(new double[]{0,3}),new VideoExport.Options(240,false),s->{})){MediaMetadataRetriever meta=new MediaMetadataRetriever();meta.setDataSource(p.files.get(0).getAbsolutePath());int w=Integer.parseInt(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)),h=Integer.parseInt(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));String r=meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);if("90".equals(r)||"270".equals(r)){int swap=w;w=h;h=swap;}assertEquals(240,Math.min(w,h));assertTrue(h>w);assertNotNull(meta.getFrameAtTime(1000000));meta.release();}finally{file.delete();}
 }
 @Test public void sharedVideoOpensEditor()throws Exception{
  Intent intent=new Intent(Intent.ACTION_SEND).setClass(context,MainActivity.class).setType("video/mp4").putExtra(Intent.EXTRA_STREAM,source).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION);
  MainActivity activity=(MainActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(intent);InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{assertNotNull(activity.editor);assertEquals(source,activity.editor.input);assertEquals(6,activity.editor.exportQuality.getCount());assertNotNull(activity.editor.calculate);assertNotNull(activity.editor.split32);});
  long deadline=SystemClock.elapsedRealtime()+60000;AtomicBoolean ready=new AtomicBoolean();while(SystemClock.elapsedRealtime()<deadline){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->ready.set(activity.editor.duration>0&&activity.editor.validFields()));if(ready.get())break;Thread.sleep(100);}assertTrue(ready.get());
  InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{activity.editor.removeMode.setChecked(true);activity.prefs.edit().putInt("font",60).apply();activity.appearance();assertTrue(activity.editor.removeMode.isChecked());activity.editor.keepMode.setChecked(true);});
  ready.set(false);deadline=SystemClock.elapsedRealtime()+60000;while(SystemClock.elapsedRealtime()<deadline){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->ready.set(activity.editor.duration>0&&activity.editor.validFields()));if(ready.get())break;Thread.sleep(100);}assertTrue(ready.get());
  InstrumentationRegistry.getInstrumentation().runOnMainSync(()->activity.editor.calculate.performClick());ready.set(false);deadline=SystemClock.elapsedRealtime()+90000;while(SystemClock.elapsedRealtime()<deadline){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->ready.set(!activity.editor.busy&&activity.editor.prepared!=null));if(ready.get())break;Thread.sleep(200);}if(!ready.get()){AtomicReference<String> diagnostic=new AtomicReference<>();InstrumentationRegistry.getInstrumentation().runOnMainSync(()->diagnostic.set("busy="+activity.editor.busy+", size="+activity.editor.sizeText.getText()+", note="+activity.editor.note.getText()+", from="+activity.editor.from.getText()+", to="+activity.editor.to.getText()));fail("editor/foreground calculation: "+diagnostic.get());}
  InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{assertTrue(activity.editor.prepared.bytes>0&&activity.editor.prepared.bytes<=32000000);activity.finish();});
 }
}
