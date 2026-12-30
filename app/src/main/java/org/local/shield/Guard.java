package org.local.shield;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.concurrent.*;

import android.service.notification.*;
public class Guard extends NotificationListenerService {
 final ThreadPoolExecutor pool=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,
    new ArrayBlockingQueue<>(24),new ThreadPoolExecutor.DiscardOldestPolicy());
 volatile int generation;
 long next;
 public void onListenerConnected(){
    getSystemService(NotificationManager.class).createNotificationChannel(
      new NotificationChannel("risk","Warnings",NotificationManager.IMPORTANCE_HIGH));
    Engine.connected=true;
 }
 public void onListenerDisconnected(){
    Engine.connected=false; generation++; pool.getQueue().clear();
 }
 public void onDestroy(){
    onListenerDisconnected(); pool.shutdownNow(); super.onDestroy();
 }
 void add(StringBuilder b,CharSequence s){
    if(s!=null && b.length()<4096) b.append(' ').append(s,0,Math.min(s.length(),4096-b.length()));
 }
 public void onNotificationPosted(StatusBarNotification item){
    if(!Engine.connected || getPackageName().equals(item.getPackageName())) return;
    Notification n=item.getNotification();
    if((n.flags & Notification.FLAG_GROUP_SUMMARY)!=0 || n.extras==null) return;
    try {
      Bundle e=n.extras;
      StringBuilder b=new StringBuilder();
      for(String k:new String[]{Notification.EXTRA_TITLE,Notification.EXTRA_TEXT,Notification.EXTRA_BIG_TEXT,Notification.EXTRA_SUB_TEXT})
        add(b,e.getCharSequence(k));
      CharSequence[] lines=e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
      if(lines!=null) for(CharSequence line:lines){ add(b,line); if(b.length()>=4096) break; }
      Parcelable[] msgs=e.getParcelableArray(Notification.EXTRA_MESSAGES);
      if(msgs!=null && msgs.length>0 && msgs[msgs.length-1] instanceof Bundle)
        add(b,((Bundle)msgs[msgs.length-1]).getCharSequence("text"));
      int token=generation;
      if(b.length()>0) pool.execute(()->scan(b.toString(),token));
    } catch(RuntimeException ignored){}
 }
 void scan(String s,int token){
    if(token!=generation) return;
    String title;
    try{
      boolean risk=!Engine.check(this,s).isEmpty();
      if(token!=generation) return;
      SharedPreferences p=getSharedPreferences("counts",0);
      p.edit().putLong("total",p.getLong("total",0)+1)
       .putLong("flags",p.getLong("flags",0)+(risk?1:0)).apply();
      if(!risk) return;
      title="Possible scam";
    } catch(Exception | LinkageError ex){ title="Scan unavailable"; }
    NotificationManager nm=getSystemService(NotificationManager.class);
    long now=SystemClock.elapsedRealtime();
    if(now<next || token!=generation || !Engine.connected || !nm.areNotificationsEnabled()) return;
    next=now+15000;
    try{
      nm.notify(1,new Notification.Builder(this,"risk").setSmallIcon(android.R.drawable.stat_sys_warning)
        .setVisibility(Notification.VISIBILITY_SECRET).setContentTitle(title)
        .setContentText("Verify the sender before opening links or sharing codes.").build());
    } catch(SecurityException ignored){}
 }
}
