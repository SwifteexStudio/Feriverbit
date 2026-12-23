package com.bloxywave.feriverbit
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
class MainActivity : Activity() {
 private lateinit var statusText:TextView
 private lateinit var startButton:Button
 private val prefs by lazy { getSharedPreferences("feriverbit_settings", MODE_PRIVATE) }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=Color.BLACK;window.navigationBarColor=Color.BLACK;buildScreen()}
 override fun onResume(){super.onResume();if(::statusText.isInitialized)refreshPermissionState()}
 private fun buildScreen(){
  val root=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(34),dp(22),dp(24));setBackgroundColor(Color.BLACK)}
  val scroll=ScrollView(this);val content=LinearLayout(this).apply{orientation=1}
  content.addView(label("ANDROID CONTROL SURFACE",11,true),params(16))
  content.addView(label("FERIVERBIT",34,true),params(7))
  content.addView(label("A little island. A lot of possibility.",16,false),params(25))
  val intro=card();intro.addView(label("Your camera island",19,true),params(9))
  intro.addView(body("Double-tap the island to pop it open or close it. Swipe upward to hide it. The curved island fits around your camera cutout."))
  content.addView(intro,params(16))
  val gestures=card();gestures.addView(label("GESTURES",11,true),params(12))
  gestures.addView(body("Double tap  •  Expand / collapse"),params(8));gestures.addView(body("Swipe up  •  Hide the island"))
  content.addView(gestures,params(16))
  val custom=card();custom.addView(label("YOUR ISLAND CONTENT",11,true),params(7))
  custom.addView(body("Choose what information appears when it pops open."),params(8))
  option(custom,"Clock","show_clock",true);option(custom,"Weather","show_weather",false)
  option(custom,"Brand title","show_brand",true);option(custom,"Live indicator","show_live",false)
  option(custom,"Animated visual","show_visual",false);option(custom,"Status message","show_status",false)
  option(custom,"Open app shortcut","show_open_app",true)
  custom.addView(label("WEATHER LOCATION",10,true),params(8))
  val city=EditText(this).apply{setSingleLine(true);textSize=14f;setTextColor(Color.WHITE);setHintTextColor(0xFF888888.toInt());hint="Enter city, e.g. Dhaka";setPadding(dp(12),dp(8),dp(12),dp(8));background=rounded(Color.BLACK,dp(10),0xFF777777.toInt());setText(prefs.getString("weather_city","Dhaka"))}
  custom.addView(city,LinearLayout.LayoutParams(-1,dp(48)))
  val save=button("Save weather location");save.setOnClickListener{val v=city.text.toString().trim();if(v.isNotEmpty()){prefs.edit().putString("weather_city",v).apply();statusText.text="Weather location saved: "+v}}
  custom.addView(save,LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
  content.addView(custom,params(16))
  val lock=card();lock.addView(label("LOCK SCREEN",11,true),params(8))
  lock.addView(body("Android blocks ordinary overlay windows from appearing above the secure lock screen. FERIVERBIT can show its ongoing notification there if lock-screen notifications are enabled in Android settings."))
  content.addView(lock,params(16))
  val perm=card();perm.addView(label("DISPLAY PERMISSION",11,true),params(8))
  perm.addView(body("Android requires display-over-other-apps permission. Weather needs an internet connection."),params(14))
  val grant=button("Grant overlay permission");grant.setOnClickListener{openOverlaySettings()};perm.addView(grant,LinearLayout.LayoutParams(-1,dp(50)))
  content.addView(perm,params(16))
  statusText=body("Checking permission…");content.addView(statusText,params(12))
  startButton=button("Launch camera island");startButton.setOnClickListener{if(Settings.canDrawOverlays(this)){val i=Intent(this,FloatingService::class.java);if(Build.VERSION.SDK_INT>=26)startForegroundService(i)else startService(i);statusText.text="Island launched. Double-tap to pop."}else openOverlaySettings()}
  content.addView(startButton,params(18))
  content.addView(label("FERIVERBIT  •  CAMERA ISLAND",10,true).apply{gravity=Gravity.CENTER},params(12))
  scroll.addView(content);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
 }
 private fun option(parent:LinearLayout,title:String,key:String,default:Boolean){val c=CheckBox(this).apply{text=title;textSize=14f;setTextColor(Color.WHITE);buttonTintList=android.content.res.ColorStateList.valueOf(Color.WHITE);isChecked=prefs.getBoolean(key,default);setPadding(0,dp(3),0,dp(3));setOnCheckedChangeListener{_,v->prefs.edit().putBoolean(key,v).apply()}};parent.addView(c,LinearLayout.LayoutParams(-1,dp(42)))}
 private fun refreshPermissionState(){if(!::statusText.isInitialized)return;val ok=Settings.canDrawOverlays(this);statusText.text=if(ok)"Overlay permission ready. Your island can launch." else "Overlay permission is not enabled yet.";startButton.isEnabled=ok;startButton.alpha=if(ok)1f else .55f}
 private fun openOverlaySettings(){if(Build.VERSION.SDK_INT>=23)startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+packageName)))}
 private fun card()=LinearLayout(this).apply{orientation=1;setPadding(dp(16),dp(15),dp(16),dp(15));background=rounded(Color.BLACK,dp(16),0xFF777777.toInt())}
 private fun label(v:String,s:Int,b:Boolean)=TextView(this).apply{text=v;textSize=s.toFloat();setTextColor(Color.WHITE);if(b)setTypeface(typeface,Typeface.BOLD)}
 private fun body(v:String)=TextView(this).apply{text=v;textSize=13f;setTextColor(0xFFCCCCCC.toInt());setLineSpacing(dp(3).toFloat(),1f)}
 private fun button(v:String)=Button(this).apply{text=v;isAllCaps=false;textSize=14f;setTextColor(Color.BLACK);background=rounded(Color.WHITE,dp(13));minHeight=dp(48);stateListAnimator=null}
 private fun rounded(c:Int,r:Int,stroke:Int=Color.TRANSPARENT)=GradientDrawable().apply{setColor(c);cornerRadius=r.toFloat();if(stroke!=Color.TRANSPARENT)setStroke(dp(1),stroke)}
 private fun params(bottom:Int)=LinearLayout.LayoutParams(-1,-2).apply{if(bottom>0)bottomMargin=dp(bottom)}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}
