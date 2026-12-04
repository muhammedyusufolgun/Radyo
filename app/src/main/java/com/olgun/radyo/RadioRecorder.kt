package com.olgun.radyo
import android.content.Context
import android.content.ContentValues
import android.provider.MediaStore
import android.os.Build
import java.io.File
class RadioRecorder(private val context:Context){
 @Volatile private var active=false
 @Volatile private var stopping=false
 @Volatile private var process:Process?=null
 val recording get()=active
 fun stop(){stopping=true;Thread{try{process?.outputStream?.apply{write("q\n".toByteArray());flush()}}catch(_:Exception){}}.start()}
 @Synchronized fun start(url:String,done:(String)->Unit){if(active)return;active=true;stopping=false;Thread{
 var uri:android.net.Uri?=null
 val name="Radyo_"+System.currentTimeMillis()+".mp3"
 val temp=File(context.cacheDir,name)
 var message=""
 try{
 val exe=File(context.applicationInfo.nativeLibraryDir,"libffmpeg_exec.so")
 val p=ProcessBuilder(exe.absolutePath,"-hide_banner","-loglevel","error","-rw_timeout","15000000","-i",url,"-vn","-c:a","libmp3lame","-b:a","128k","-y",temp.absolutePath).redirectErrorStream(true).start()
 process=p
 if(stopping)stop()
 val log=p.inputStream.bufferedReader().use{it.readText()}
 val code=p.waitFor()
 if(temp.length()<1024 || (code!=0&&!stopping))error("Kayıt başarısız: "+log.takeLast(200))
 if(Build.VERSION.SDK_INT>=29){val v=ContentValues().apply{put(MediaStore.MediaColumns.DISPLAY_NAME,name);put(MediaStore.MediaColumns.MIME_TYPE,"audio/mpeg");put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/Radyo");put(MediaStore.MediaColumns.IS_PENDING,1)};uri=context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v)?:error("Dosya oluşturulamadı");context.contentResolver.openOutputStream(uri!!)?.use{o->temp.inputStream().use{it.copyTo(o)}}?:error("Dosya açılamadı");context.contentResolver.update(uri!!,ContentValues().apply{put(MediaStore.MediaColumns.IS_PENDING,0)},null,null)}else{temp.copyTo(File(context.getExternalFilesDir(null),name),true)}
 message="Kaydedildi: "+name
 }catch(e:Exception){uri?.let{context.contentResolver.delete(it,null,null)};message=e.message?:"Kayıt hatası"}finally{process=null;temp.delete();active=false;done(message)}
 }.start()}
}