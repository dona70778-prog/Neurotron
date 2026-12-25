package it.dona70778.neurotron;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Non accettare URL arbitrari o tag senza versionCode; Android verifica la firma durante l'aggiornamento.
public final class UpdateRelease {
 public static final String BASE="https://github.com/dona70778-prog/Neurotron";
 public static final String API="https://api.github.com/repos/dona70778-prog/Neurotron/releases/latest";
 private static final Pattern TAG=Pattern.compile("v[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}\\+([1-9][0-9]{0,9})");
 public static int code(String tag){
  if(tag==null)return -1;
  Matcher m=TAG.matcher(tag);if(!m.matches())return -1;
  try {long n=Long.parseLong(m.group(1));return n>2100000000L?-1:(int)n;}catch(NumberFormatException e){return -1;}
 }
 public static String asset(String tag){
  if(code(tag)<0)throw new IllegalArgumentException("Invalid release tag");
  return BASE+"/releases/download/"+tag.replace("+","%2B")+"/Neurotron-Android.apk";
 }
 public static void main(String[] args){
  if(code("v0.4.9+13")!=13||code("v0.4.8+12")!=12||code("v1.0.0+100")!=100)throw new AssertionError("version");
  for(String tag:new String[]{"v0.4.9","v0.4.9+0","v0.4.9+00013","v0.4.9+2147483648","../v0.4.9+13","https://evil/v0.4.9+13","v0.4.9+13/../","v0.4.9+13\n"})if(code(tag)!=-1)throw new AssertionError("invalid tag");
  if(!asset("v0.4.9+13").equals(BASE+"/releases/download/v0.4.9%2B13/Neurotron-Android.apk"))throw new AssertionError("asset");
  System.out.println("UpdateRelease: tag, versionCode and fixed HTTPS asset checks passed.");
 }
}
