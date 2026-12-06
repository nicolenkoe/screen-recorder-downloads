package ru.screenrecorder.app;
import android.app.*;import android.content.*;import android.content.pm.ServiceInfo;import android.os.*;
public final class ExportService extends Service {
 static volatile Thread worker;private Thread owned;
 static synchronized void begin(Context c,Thread thread){if(worker!=null&&worker.isAlive())throw new IllegalStateException("Другое видео ещё обрабатывается");worker=thread;try{c.startForegroundService(new Intent(c,ExportService.class));}catch(RuntimeException e){if(worker==thread)worker=null;throw e;}}
 static synchronized void end(Context c,Thread thread){if(worker==thread){worker=null;c.stopService(new Intent(c,ExportService.class));}}
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){
  if(i!=null&&"cancel".equals(i.getAction())){if(worker!=null)worker.interrupt();return START_NOT_STICKY;}
  NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);manager.createNotificationChannel(new NotificationChannel("video-export","Обработка видео",NotificationManager.IMPORTANCE_LOW));
  PendingIntent cancel=PendingIntent.getService(this,18,new Intent(this,ExportService.class).setAction("cancel"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification n=new Notification.Builder(this,"video-export").setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("Подготовка видео").setContentText("Исходный файл сохраняется. Можно отменить обработку.").setOngoing(true).setContentIntent(PendingIntent.getActivity(this,18,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).addAction(new Notification.Action.Builder(null,"Отменить",cancel).build()).build();
  owned=worker;startForeground(18,n,Build.VERSION.SDK_INT>=35?ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING:ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);if(worker==null)stopSelf();return START_NOT_STICKY;
 }
 public void onTimeout(int startId,int type){if(worker!=null)worker.interrupt();stopSelf();}
 public void onDestroy(){if(owned!=null&&worker==owned)owned.interrupt();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
