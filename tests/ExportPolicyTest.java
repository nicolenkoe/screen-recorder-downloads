package ru.screenrecorder.app;
import java.util.*;
public class ExportPolicyTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  List<double[]> keep=Arrays.asList(new double[]{1,3},new double[]{8,12});check(ExportPolicy.duration(keep)==6);
  List<double[]> sliced=ExportPolicy.slice(keep,1,4);check(sliced.size()==2);check(sliced.get(0)[0]==2&&sliced.get(0)[1]==3&&sliced.get(1)[0]==8&&sliced.get(1)[1]==10);
  check(ExportPolicy.initialRate(10,720,ExportPolicy.LIMIT)==ExportPolicy.highRate(720));
  check(ExportPolicy.initialRate(300,720,ExportPolicy.LIMIT)<ExportPolicy.highRate(720));
  check(!ExportPolicy.key(keep,720,false).equals(ExportPolicy.key(keep,480,false)));check(!ExportPolicy.key(keep,720,false).equals(ExportPolicy.key(keep,720,true)));
  check(ExportPolicy.LIMIT==32000000);check(ExportPolicy.highRate(240)<ExportPolicy.highRate(360)&&ExportPolicy.highRate(360)<ExportPolicy.highRate(720));
  boolean rejected=false;try{ExportPolicy.initialRate(100000,720,ExportPolicy.LIMIT);}catch(IllegalArgumentException e){rejected=true;}check(rejected);
  System.out.println("PASS: Android size budget, resolution rates, selected-timeline slicing and cache keys");
 }
}
