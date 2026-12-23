package com.bloxywave.feriverbit
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max
class FloatingService:Service(){
 private lateinit var wm:WindowManager
 private var island:FrameLayout?=null
 private var lp:WindowManager.LayoutParams?=null
 private var expanded=false
 private var animating=false
 private var downX=0f
 private var downY=0f
 private var slop=8
 private var collapsedWidth=0
 private var collapsedHeight=0
 private var collapsedX=0
 private var collapsedY=0
 override fun onCreate(){super.onCreate();wm=getSystemService(WINDOW_SERVICE) as WindowManager;slop=ViewConfiguration.get(this).scaledTouchSlop;createChannel();startForeground(4101,notification());showIsland()}
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{if(island==null)showIsland();return START_STICKY}
 override fun onBind(intent:Intent?):IBinder?=null
 private fun showIsland(){
  if(!Settings.canDrawOverlays(this)||island!=null)return
  val root=FrameLayout(this).apply{background=pill();elevation=dp(12).toFloat()}
  // The collapsed island is intentionally text-free. Its black shape wraps the camera cutout.
  root.addView(View(this),FrameLayout.LayoutParams(-1,-1))
  val panel=expandedPanel();panel.alpha=0f;panel.visibility=View.GONE;root.addView(panel,FrameLayout.LayoutParams(-1,-1))
  val geometry=cameraGeometry()
  collapsedWidth=geometry[0];collapsedHeight=geometry[1];collapsedX=geometry[2];collapsedY=geometry[3]
  val params=WindowManager.LayoutParams(collapsedWidth,collapsedHeight,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,android.graphics.PixelFormat.TRANSLUCENT).apply{
   gravity=Gravity.TOP or Gravity.START;x=collapsedX;y=collapsedY
   if(Build.VERSION.SDK_INT>=30)layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else if(Build.VERSION.SDK_INT>=28)layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
  }
  root.setOnTouchListener{_,e->when(e.actionMasked){
   MotionEvent.ACTION_DOWN->{downX=e.rawX;downY=e.rawY;true}
   MotionEvent.ACTION_UP->{val dy=e.rawY-downY;val dx=e.rawX-downX
    if(dy>dp(28)&&abs(dy)>abs(dx)){if(!expanded)expand()}
    else if(dy < -dp(28)&&abs(dy)>abs(dx)){if(expanded)collapse()}
    else if(abs(dx)<slop&&abs(dy)<slop){if(expanded)collapse()else expand()};true}
   MotionEvent.ACTION_CANCEL->true
   else->true
  }}
  try{wm.addView(root,params);island=root;lp=params}catch(_:Exception){stopSelf()}
 }
 // Returns width, height, x and y for an island fitted around the actual display cutout.
 private fun cameraGeometry():IntArray{
  val screenWidth=resources.displayMetrics.widthPixels
  if(Build.VERSION.SDK_INT>=30)try{
   val cutout=wm.currentWindowMetrics.windowInsets.displayCutout
   val rect=cutout?.boundingRects?.maxByOrNull{it.width()*it.height()}
   if(rect!=null&&rect.width()>0&&rect.height()>0){
    val width=max(dp(72),rect.width()+dp(28))
    val height=max(dp(34),rect.height()+dp(12))
    val x=max(0,rect.centerX()-width/2)
    val y=max(0,rect.top-dp(6))
    return intArrayOf(width,height,x,y)
   }
  }catch(_:Exception){}
  val width=dp(154);val height=dp(44)
  return intArrayOf(width,height,max(0,(screenWidth-width)/2),dp(8))
 }
 private fun expandedPanel():View{
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(20),dp(17),dp(20),dp(16))}
  val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  val heading=TextView(this).apply{text="FERIVERBIT";textSize=16f;letterSpacing=.08f;setTextColor(Color.WHITE);typeface=Typeface.create("sans-serif",Typeface.BOLD)}
  row.addView(heading,LinearLayout.LayoutParams(0,-2,1f))
  row.addView(TextView(this).apply{text="● LIVE";textSize=9f;letterSpacing=.08f;setTextColor(0xFF8AF0C2.toInt())})
  box.addView(row)
  box.addView(TextView(this).apply{text="YOUR SPACE, ONE GESTURE AWAY";textSize=9f;letterSpacing=.12f;setTextColor(0xFFAAA5C8.toInt());setPadding(0,dp(5),0,dp(13))})
  val visual=FrameLayout(this).apply{background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(0xFF282344.toInt(),0xFF172A3C.toInt())).apply{cornerRadius=dp(17).toFloat()}}
  val star=TextView(this).apply{text="✦";textSize=34f;setTextColor(0xFFB7A8FF.toInt());gravity=Gravity.CENTER}
  visual.addView(star,FrameLayout.LayoutParams(-1,dp(76)));box.addView(visual,LinearLayout.LayoutParams(-1,dp(76)))
  star.animate().translationY(-dp(5).toFloat()).alpha(.72f).setDuration(1100).withEndAction{star.animate().translationY(0f).alpha(1f).setDuration(1100).start()}.start()
  box.addView(TextView(this).apply{text="The island is listening for gestures.";textSize=12f;setTextColor(0xFFC9C5DD.toInt());setPadding(0,dp(12),0,dp(13))})
  val actions=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  val open=chip("OPEN APP");open.setOnClickListener{val i=packageManager.getLaunchIntentForPackage(packageName);i?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);if(i!=null)startActivity(i)}
  actions.addView(open,LinearLayout.LayoutParams(0,dp(42),1f))
  val close=chip("DISMISS");close.setOnClickListener{collapse()}
  actions.addView(close,LinearLayout.LayoutParams(0,dp(42),1f).apply{marginStart=dp(9)});box.addView(actions)
  box.addView(TextView(this).apply{text="SWIPE UP TO CLOSE";textSize=9f;letterSpacing=.14f;gravity=Gravity.CENTER;setTextColor(0xFF8985A6.toInt());setPadding(0,dp(12),0,0)})
  return box
 }
 private fun chip(v:String)=TextView(this).apply{text=v;gravity=Gravity.CENTER;textSize=10f;letterSpacing=.08f;typeface=Typeface.create("sans-serif-medium",0);setTextColor(Color.WHITE);background=GradientDrawable().apply{setColor(0xFF51418D.toInt());cornerRadius=dp(12).toFloat()}}
 private fun pill()=GradientDrawable().apply{setColor(Color.BLACK);cornerRadius=dp(30).toFloat();setStroke(dp(1),0xFF373244.toInt())}
 private fun expand(){
  val v=island?:return;val p=lp?:return;if(expanded||animating)return
  expanded=true;animating=true;val content=v.getChildAt(1);content.visibility=View.VISIBLE
  val sw=p.width;val sh=p.height;val sx=p.x;val sy=p.y
  val ew=resources.displayMetrics.widthPixels-dp(28);val eh=dp(276);val ex=max(0,(resources.displayMetrics.widthPixels-ew)/2)
  ValueAnimator.ofFloat(0f,1f).apply{duration=360;interpolator=DecelerateInterpolator()
   addUpdateListener{a->val t=a.animatedValue as Float;p.width=(sw+(ew-sw)*t).toInt();p.height=(sh+(eh-sh)*t).toInt();p.x=(sx+(ex-sx)*t).toInt();p.y=(sy+(dp(8)-sy)*t).toInt();try{wm.updateViewLayout(v,p)}catch(_:Exception){};content.alpha=t}
   addListener(object:AnimatorListenerAdapter(){override fun onAnimationEnd(a:Animator){animating=false;v.getChildAt(0).visibility=View.GONE}});start()}
 }
 private fun collapse(){
  val v=island?:return;val p=lp?:return;if(!expanded||animating)return
  animating=true;val content=v.getChildAt(1);val sw=p.width;val sh=p.height;val sx=p.x;val sy=p.y;v.getChildAt(0).visibility=View.VISIBLE
  ValueAnimator.ofFloat(1f,0f).apply{duration=280;interpolator=DecelerateInterpolator()
   addUpdateListener{a->val t=a.animatedValue as Float;p.width=(collapsedWidth+(sw-collapsedWidth)*t).toInt();p.height=(collapsedHeight+(sh-collapsedHeight)*t).toInt();p.x=(collapsedX+(sx-collapsedX)*t).toInt();p.y=(collapsedY+(sy-collapsedY)*t).toInt();try{wm.updateViewLayout(v,p)}catch(_:Exception){};content.alpha=t}
   addListener(object:AnimatorListenerAdapter(){override fun onAnimationEnd(a:Animator){content.visibility=View.GONE;expanded=false;animating=false}});start()}
 }
 private fun notification():Notification{
  val i=packageManager.getLaunchIntentForPackage(packageName)
  val pi=i?.let{it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);PendingIntent.getActivity(this,0,it,PendingIntent.FLAG_UPDATE_CURRENT or (if(Build.VERSION.SDK_INT>=23)PendingIntent.FLAG_IMMUTABLE else 0))}
  val b=if(Build.VERSION.SDK_INT>=26)Notification.Builder(this,"feriverbit_island")else{
   @Suppress("DEPRECATION") Notification.Builder(this)
  }
  b.setContentTitle("FERIVERBIT island is active").setContentText("Tap the camera island or drag it down.").setSmallIcon(android.R.drawable.ic_dialog_info).setOngoing(true)
  if(pi!=null)b.setContentIntent(pi);return b.build()
 }
 private fun createChannel(){if(Build.VERSION.SDK_INT>=26){val c=NotificationChannel("feriverbit_island","FERIVERBIT camera island",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager::class.java).createNotificationChannel(c)}}
 override fun onDestroy(){island?.let{try{wm.removeView(it)}catch(_:Exception){}};island=null;lp=null;super.onDestroy()}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}
