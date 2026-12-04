package com.olgun.radyo
import android.content.Context
import android.content.ContentValues
import android.provider.MediaStore
import android.os.Build
import java.net.URL
import java.io.File
class RadioRecorder(private val context:Context){
 @Volatile private var active=false
 @Volatile private var stream:java.io.InputStream?=null
 val recording get()=active
 fun stop(){active=false;Thread{try{stream?.close()}catch(_:Exception){}}.start()}
 fun start(url:String,done:(String)->Unit){if(active)return;active=true;Thread{
 var uri:android.net.Uri?=null;var file:File?=null;var bytes=0L
 try{val c=URL(url).openConnection();c.connectTimeout=10000;c.readTimeout=10000;c.setRequestProperty("Icy-MetaData","0");val mime=c.contentType.orEmpty().lowercase();if(!mime.contains("mpeg")&&!mime.contains("mp3"))throw IllegalArgumentException("Bu yayın MP3 değil; AAC/HLS dönüştürme henüz desteklenmiyor.")
 val name="Radyo_"+System.currentTimeMillis()+".mp3"
 val out=if(Build.VERSION.SDK_INT>=29){val v=ContentValues().apply{put(MediaStore.MediaColumns.DISPLAY_NAME,name);put(MediaStore.MediaColumns.MIME_TYPE,"audio/mpeg");put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/Radyo");put(MediaStore.MediaColumns.IS_PENDING,1)};uri=context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v)?:error("Dosya oluşturulamadı");context.contentResolver.openOutputStream(uri!!)?:error("Dosya açılamadı")}else{file=File(context.getExternalFilesDir(null),name);file!!.outputStream()}
 out.use{o->c.getInputStream().use{i->stream=i;val b=ByteArray(16384);while(active){val n=try{i.read(b)}catch(e:Exception){if(!active)break else throw e};if(n<0)break;o.write(b,0,n);bytes+=n}}}
 if(bytes==0L)error("Kayıt boş")
 uri?.let{context.contentResolver.update(it,ContentValues().apply{put(MediaStore.MediaColumns.IS_PENDING,0)},null,null)}
 done("Kaydedildi: "+name)
 }catch(e:Exception){uri?.let{context.contentResolver.delete(it,null,null)};file?.delete();done(e.message?:"Kayıt hatası")}finally{active=false;stream=null}
 }.start()}
}