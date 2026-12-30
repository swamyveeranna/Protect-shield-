package org.local.shield;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.concurrent.*;

import android.widget.*;
import android.view.*;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
public class Home extends Activity {
 LinearLayout box;
 TextView state,result;
 ExecutorService worker=Executors.newSingleThreadExecutor();
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView label(String s,int size){
   TextView v=new TextView(this); v.setText(s); v.setTextSize(size);
   v.setTextColor(0xff14334a); v.setPadding(dp(8),dp(12),dp(8),dp(12)); box.addView(v); return v;
 }
 void button(String name,View.OnClickListener f){
   Button b=new Button(this); b.setText(name); b.setAllCaps(false);
   b.setOnClickListener(f); b.setTextColor(0xffffffff);
   b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff00675e)); box.addView(b);
 }
 public void onCreate(Bundle saved){
   super.onCreate(saved);
   getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
   ScrollView sc=new ScrollView(this); sc.setBackgroundColor(0xfff1f6fa);
   box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
   box.setPadding(dp(20),dp(52),dp(20),dp(54)); sc.addView(box); setContentView(sc);
   label("Protect Shield",30);
   state=label("",17);
   GradientDrawable card=new GradientDrawable(); card.setColor(0xff14334a); card.setCornerRadius(dp(18));
   state.setBackground(card); state.setTextColor(0xffffffff); state.setPadding(dp(18),dp(20),dp(18),dp(20));
   label("Offline demo • English only\nWarnings can be wrong or missed. Notification access lets this app read private messages across apps. Only event counts are saved.",15);
   label("Check a message",21);
   EditText input=new EditText(this); input.setHint("Paste English text or a link"); input.setTextColor(0xff14334a); input.setHintTextColor(0xff445867);
   input.setSaveEnabled(false); input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
   input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
   input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4096)});
   box.addView(input); result=label("Links are never opened. A URL alone cannot establish safety.",15);
   button("Check offline",v->{
     String s=input.getText().toString().trim();
     if(s.isEmpty()){result.setText("Enter a message first.");return;}
     if(!s.matches("(?s).*[a-zA-Z].*")){result.setText("Unable to assess. English demo only.");return;}
     v.setEnabled(false); input.setEnabled(false); result.setText("Checking…");
     worker.execute(()->{
       String answer;
       try{
         String hits=Engine.check(this,s);
         answer=hits.isEmpty()?"Below warning threshold. Safety is unknown.":"Possible scam\nSignals: "+hits+"\nVerify independently.";
       } catch(Exception | LinkageError e){answer="Unable to scan.";}
       String msg=answer;
       runOnUiThread(()->{if(!isDestroyed()){result.setText(msg);input.setText("");input.setEnabled(true);v.setEnabled(true);}});
     });
   });
   label("Notification monitoring",21);
   button("Allow or manage warnings",v->{
     if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)
       requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1);
     else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
   });
   button("Grant or revoke access",v->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
   button("Refresh status",v->refresh());
   button("Reset counts",v->{getSharedPreferences("counts",0).edit().clear().apply();refresh();});
 }
 public void onResume(){super.onResume();refresh();}
 void refresh(){
   NotificationManager nm=getSystemService(NotificationManager.class);
   NotificationChannel ch=nm.getNotificationChannel("risk");
   boolean access=nm.isNotificationListenerAccessGranted(new ComponentName(this,Guard.class));
   boolean alerts=nm.areNotificationsEnabled() && (ch==null || ch.getImportance()!=0);
   SharedPreferences p=getSharedPreferences("counts",0);
   state.setText("Listener  •  "+(!access?"Access off":Engine.connected?"Connected":"Waiting")
    +"\nWarnings  •  "+(alerts?"Allowed":"Off")+"\n\nEvents checked  "+p.getLong("total",0)+"     Flagged  "+p.getLong("flags",0));
 }
 public void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
