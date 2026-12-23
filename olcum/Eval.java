package com.frekans.notu;
import java.io.*; import java.nio.file.*; import java.util.*;
/** girdi: kim \t kayit \t ms \t metin   cikti: puan(baglamli) \t puan(tek) \t sade \t duzeltilmis */
public class Eval { public static void main(String[] a) throws Exception {
  Telsiz z=new Telsiz(); String son=""; PrintStream o=new PrintStream(a[1],"UTF-8");
  for(String l:Files.readAllLines(Paths.get(a[0]))){ String[] x=l.split("\t",-1); if(!x[1].equals(son)){ z=new Telsiz(); son=x[1]; }
    Telsiz.Sonuc r=z.isle(x[3],Long.parseLong(x[2])), t=new Telsiz().isle(x[3],0);
    o.println(r.puan+"\t"+t.puan+"\t"+t.sade+"\t"+r.metin.replace("*","")+"\t"+r.metin); } o.close(); } }
