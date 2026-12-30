package org.local.shield;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.concurrent.*;

import ai.onnxruntime.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;
final class Engine {
 static volatile boolean connected;
 private static OrtSession session;
 private static final List<Pattern> rules=new ArrayList<>();
 static final String[] names={"Web link","Urgency","Verification","Account or code","Reward","Account threat"};
 static synchronized String check(Context c,String raw) throws Exception {
    OrtEnvironment env=OrtEnvironment.getEnvironment();
    if(session==null){
      rules.clear();
      try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("patterns.txt"),"UTF-8"))){
        String s;
        while((s=r.readLine())!=null) rules.add(Pattern.compile(s));
      }
      try(InputStream in=c.getAssets().open("guard.onnx"); OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] buf=new byte[4096]; int n;
        while((n=in.read(buf))!=-1) bytes.write(buf,0,n);
        session=env.createSession(bytes.toByteArray(),opts);
      }
    }
    String text=raw.toLowerCase(Locale.ROOT);
    float[][] x=new float[1][6];
    List<String> hits=new ArrayList<>();
    for(int i=0;i<rules.size();i++) if(rules.get(i).matcher(text).find()){
      x[0][i]=1; hits.add(names[i]);
    }
    try(OnnxTensor t=OnnxTensor.createTensor(env,x);
        OrtSession.Result out=session.run(Collections.singletonMap("x",t))){
      float score=((float[][])out.get(0).getValue())[0][0];
      if(!Float.isFinite(score)) throw new IOException();
      return score>=.8f ? String.join(", ",hits) : "";
    }
 }
}
