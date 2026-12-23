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
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
class MainActivity : Activity() {
 private lateinit var statusText: TextView
 private lateinit var startButton: Button
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); window.statusBarColor=Color.rgb(8,9,15); window.navigationBarColor=Color.rgb(8,9,15); buildScreen() }
 override fun onResume() { super.onResume(); refreshPermissionState() }
 private fun buildScreen() {
  val root=LinearLayout(this).apply { orientation=1; setPadding(dp(24),dp(38),dp(24),dp(24)); background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(8,9,15),Color.rgb(20,17,39),Color.rgb(9,18,29))) }
  val scroll=ScrollView(this); val content=LinearLayout(this).apply { orientation=1 }
  val eyebrow=text("ANDROID CONTROL SURFACE",11,0xFFAA9BFF.toInt(),true); eyebrow.letterSpacing=.16f; content.addView(eyebrow,params(18))
  content.addView(text("FERIVERBIT",36,Color.WHITE,true),params(8))
  content.addView(text("A little island. A lot of possibility.",17,0xFFD4D1E8.toInt(),false),params(28))
  val hero=card(); hero.addView(text("Meet your camera island",20,Color.WHITE,true),params(10))
  hero.addView(text("FERIVERBIT detects your display's camera cutout when Android exposes it, then places a sleek island around that area. Tap the island or drag it down to unfold the animated panel. Swipe up to tuck it away.",14,0xFFC4C2D8.toInt(),false)); content.addView(hero,params(16))
  val how=card(); how.addView(text("THE GESTURES",11,0xFFAA9BFF.toInt(),true),params(12))
  how.addView(text("↓  Drag down  •  Expand the island",15,Color.WHITE,true),params(8)); how.addView(text("↑  Swipe up  •  Collapse it",15,Color.WHITE,true),params(8)); how.addView(text("Tap  •  Toggle the animated panel",15,Color.WHITE,true)); content.addView(how,params(16))
  val permission=card(); permission.addView(text("DISPLAY PERMISSION",11,0xFFAA9BFF.toInt(),true),params(8))
  permission.addView(text("Android requires display-over-other-apps permission for an island that stays visible above other apps. FERIVERBIT does not need camera access: it reads display cutout geometry, not your camera feed.",13,0xFFC4C2D8.toInt(),false),params(14))
  val grant=button("Grant overlay permission"); grant.setOnClickListener { openOverlaySettings() }; permission.addView(grant,LinearLayout.LayoutParams(-1,dp(52))); content.addView(permission,params(16))
  statusText=text("Checking permission…",13,0xFFC4C2D8.toInt(),false); content.addView(statusText,params(12))
  startButton=button("Launch camera island"); startButton.setOnClickListener { if(Settings.canDrawOverlays(this)){ val i=Intent(this,FloatingService::class.java); if(Build.VERSION.SDK_INT>=26) startForegroundService(i) else startService(i); statusText.text="Island launched. Try dragging it down." } else openOverlaySettings() }
  content.addView(startButton,params(18)); content.addView(text("FERIVERBIT  •  CAMERA ISLAND EDITION",10,0xFF85829F.toInt(),true).apply{gravity=Gravity.CENTER},params(12))
  scroll.addView(content); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f)); setContentView(root)
 }
 private fun refreshPermissionState(){ if(!::statusText.isInitialized)return; val ok=Settings.canDrawOverlays(this); statusText.text=if(ok)"Overlay permission ready. Your island can launch." else "Overlay permission is not enabled yet."; startButton.isEnabled=ok; startButton.alpha=if(ok)1f else .55f }
 private fun openOverlaySettings(){ if(Build.VERSION.SDK_INT>=23)startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName"))) }
 private fun card()=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(18),dp(18),dp(18));background=rounded(0xE51D2035.toInt(),dp(20),0xFF34304F.toInt())}
 private fun text(v:String,s:Int,c:Int,b:Boolean)=TextView(this).apply{text=v;textSize=s.toFloat();setTextColor(c);if(b)setTypeface(typeface,Typeface.BOLD);setLineSpacing(dp(3).toFloat(),1f)}
 private fun button(v:String)=Button(this).apply{text=v;isAllCaps=false;textSize=14f;setTextColor(Color.WHITE);background=rounded(0xFF7458F5.toInt(),dp(15));minHeight=dp(52);stateListAnimator=null}
 private fun rounded(c:Int,r:Int,stroke:Int=Color.TRANSPARENT)=GradientDrawable().apply{setColor(c);cornerRadius=r.toFloat();if(stroke!=Color.TRANSPARENT)setStroke(dp(1),stroke)}
 private fun params(bottom:Int)=LinearLayout.LayoutParams(-1,-2).apply{if(bottom>0)bottomMargin=dp(bottom)}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}