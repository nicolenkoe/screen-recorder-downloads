package ru.screenrecorder.app;
import java.util.*;
final class ExportPolicy {
 static final long LIMIT=32_000_000L;
 static final int AUDIO_RATE=96000,MIN_RATE=64000;
 static double duration(List<double[]> keep){double total=0;for(double[] r:keep){if(!Double.isFinite(r[0])||!Double.isFinite(r[1])||r[0]<0||r[1]<=r[0])throw new IllegalArgumentException("Проверьте границы");total+=r[1]-r[0];}if(total<=0)throw new IllegalArgumentException("Не остаётся видео");return total;}
 static int highRate(int height){return height==0?24000000:height>=1080?20000000:height>=720?12000000:height>=480?6000000:height>=360?3000000:1500000;}
 static int initialRate(double seconds,int height,long limit){long budget=(long)(limit*8*.88/seconds)-AUDIO_RATE;if(budget<MIN_RATE)throw new IllegalArgumentException("Для одного файла до 32 МБ видео слишком длинное. Укоротите его или включите разбиение.");return (int)Math.min(highRate(height),budget);}
 static ArrayList<double[]> slice(List<double[]> keep,double from,double to){ArrayList<double[]> out=new ArrayList<>();double cursor=0;for(double[] r:keep){double length=r[1]-r[0],a=Math.max(from,cursor),b=Math.min(to,cursor+length);if(b>a+.000001)out.add(new double[]{r[0]+a-cursor,r[0]+b-cursor});cursor+=length;}return out;}
 static String key(List<double[]> keep,int height,boolean split){StringBuilder b=new StringBuilder(height+":"+split);for(double[] r:keep)b.append(':').append(r[0]).append('-').append(r[1]);return b.toString();}
}
