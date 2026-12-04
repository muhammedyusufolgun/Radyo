package com.olgun.radyo
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
class RadioService: MediaSessionService() {
 private var session: MediaSession? = null
 private val sleepHandler=android.os.Handler(android.os.Looper.getMainLooper())
 private val sleepEnd=Runnable{getSharedPreferences("radio",0).edit().remove("sleepDeadline").apply();session?.player?.let{it.pause();it.stop();it.clearMediaItems()};stopSelf()}
 override fun onStartCommand(intent:android.content.Intent?,flags:Int,startId:Int):Int {
  if(intent?.action=="com.olgun.radyo.SLEEP"){sleepHandler.removeCallbacks(sleepEnd);val deadline=getSharedPreferences("radio",0).getLong("sleepDeadline",0L);if(deadline>0L)sleepHandler.postDelayed(sleepEnd,(deadline-android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L));return START_NOT_STICKY}
  return super.onStartCommand(intent,flags,startId)
 }
 override fun onCreate() { super.onCreate(); val p=ExoPlayer.Builder(this).build(); p.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true); p.addListener(object:androidx.media3.common.Player.Listener {
 private var retries=0
 private val h=android.os.Handler(android.os.Looper.getMainLooper())
 override fun onIsPlayingChanged(playing:Boolean){if(playing)retries=0}
 override fun onPlayerError(error:androidx.media3.common.PlaybackException){if(p.playWhenReady && retries<5){retries++;h.postDelayed({if(p.playWhenReady && p.playerError!=null){p.prepare();p.play()}},(retries*3000).toLong())}}
 }); session=MediaSession.Builder(this,p).build() }
 override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session
 override fun onDestroy(){ sleepHandler.removeCallbacksAndMessages(null);session?.let { it.player.release(); it.release() }; session=null; super.onDestroy() }
}