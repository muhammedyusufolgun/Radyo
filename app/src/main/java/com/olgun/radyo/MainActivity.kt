package com.olgun.radyo
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.ComponentName
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.*
import android.view.View
import android.view.Gravity
import android.text.TextWatcher
import android.text.Editable
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import org.json.JSONArray
import java.net.URL
import java.net.URLEncoder
class MainActivity: Activity(){
 data class Station(val id:String,val name:String,val url:String,val icon:String,val country:String,val tags:String,val state:String="")
 private val stations=mutableListOf<Station>()
 private val favorites=mutableSetOf<String>()
 private val prefs by lazy { getSharedPreferences("radio",0) }
 private var controller:MediaController?=null
 private var future:com.google.common.util.concurrent.ListenableFuture<MediaController>?=null
 private lateinit var grid:GridLayout
 private lateinit var search:EditText
 private lateinit var now:TextView
 private lateinit var play:Button
 private lateinit var status:TextView
 private var mode="Tümü"
 private var filter=""
 private var selected:Station?=null
 private var visible= listOf<Station>()
 private val handler=Handler(Looper.getMainLooper())
 private val provinces="Adana,Adıyaman,Afyonkarahisar,Ağrı,Amasya,Ankara,Antalya,Artvin,Aydın,Balıkesir,Bilecik,Bingöl,Bitlis,Bolu,Burdur,Bursa,Çanakkale,Çankırı,Çorum,Denizli,Diyarbakır,Edirne,Elazığ,Erzincan,Erzurum,Eskişehir,Gaziantep,Giresun,Gümüşhane,Hakkari,Hatay,Isparta,Mersin,İstanbul,İzmir,Kars,Kastamonu,Kayseri,Kırklareli,Kırşehir,Kocaeli,Konya,Kütahya,Malatya,Manisa,Kahramanmaraş,Mardin,Muğla,Muş,Nevşehir,Niğde,Ordu,Rize,Sakarya,Samsun,Siirt,Sinop,Sivas,Tekirdağ,Tokat,Trabzon,Tunceli,Şanlıurfa,Uşak,Van,Yozgat,Zonguldak,Aksaray,Bayburt,Karaman,Kırıkkale,Batman,Şırnak,Bartın,Ardahan,Iğdır,Yalova,Karabük,Kilis,Osmaniye,Düzce".split(",")
 private val tr=java.util.Locale.forLanguageTag("tr-TR")
 private val collator=java.text.Collator.getInstance(tr)
 private val genres=linkedMapOf("Pop" to listOf("pop"),"Türk Halk Müziği" to listOf("folk","halk","türkü"),"Türk Sanat Müziği" to listOf("sanat","tsm"),"Arabesk" to listOf("arabesk","arabesque"),"Rock" to listOf("rock"),"Haber" to listOf("news","haber"),"Spor" to listOf("sport","spor"),"Dini" to listOf("religious","islam","dini","kur an"),"Klasik" to listOf("classical","klasik"),"Caz" to listOf("jazz","caz"),"Yabancı Müzik" to listOf("foreign","international","yabancı"),"Karma Müzik" to listOf("variety","mixed","karma"))
 private fun categories(s:Station)=genres.filterValues{keys->keys.any{k->s.tags.lowercase(tr).contains(k)}}.keys.ifEmpty{setOf("Diğer")}
 private fun nameKey(s:Station)=s.name.lowercase(tr).replace(Regex("\\b(mp3|aac|flac|hls|hd)\\b"),"").filter{it.isLetterOrDigit()}
 private var sortMode=1
 private fun province(raw:String):String { val n=raw.trim().lowercase(tr); return provinces.firstOrNull{it.lowercase(tr)==n} ?: "" }
 private val recorder by lazy { RadioRecorder(applicationContext) }
 private lateinit var recordButton:Button
 private var recordStarted=0L
 private val blocked=listOf("sarhoş","meyhane","meyhanesi","rakı","alkol","birahane","şarap","viski","kumar","erotik")
 private fun allowed(name:String,tags:String)=blocked.none{word->Regex("(^|[^\\p{L}])"+Regex.escape(word)+"([^\\p{L}]|$)").containsMatchIn((name+" "+tags).lowercase(tr))}
 private val logoDir by lazy { java.io.File(filesDir,"logos").apply{mkdirs()} }
 private fun logoFile(s:Station)=java.io.File(logoDir,java.security.MessageDigest.getInstance("SHA-256").digest(s.icon.toByteArray()).joinToString(""){"%02x".format(it)}+".png")
 private val pendingLogos=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
 private val logoViews=java.util.concurrent.ConcurrentHashMap<String,java.lang.ref.WeakReference<ImageView>>()
 private fun showLogo(s:Station,v:ImageView){val file=logoFile(s);if(file.exists()){v.setImageURI(android.net.Uri.fromFile(file));return};if(!s.icon.startsWith("https://")&&!s.icon.startsWith("http://"))return;logoViews[s.icon]=java.lang.ref.WeakReference(v);if(!pendingLogos.add(s.icon))return;icons.execute{try{val c=URL(s.icon).openConnection();c.connectTimeout=4000;c.readTimeout=4000;val bmp=c.getInputStream().use{android.graphics.BitmapFactory.decodeStream(it)};if(bmp!=null){val scaled=android.graphics.Bitmap.createScaledBitmap(bmp,192,192,true);val tmp=java.io.File(file.path+".tmp");tmp.outputStream().use{scaled.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};tmp.renameTo(file);runOnUiThread{logoViews[s.icon]?.get()?.setImageURI(android.net.Uri.fromFile(file))}}}catch(_:Exception){}finally{pendingLogos.remove(s.icon);logoViews.remove(s.icon)}}}
 private fun parseStations(a:JSONArray):List<Station>{val result=mutableListOf<Station>();for(i in 0 until a.length()){val o=a.getJSONObject(i);val u=o.optString("url_resolved");val name=o.optString("name").trim();val tags=o.optString("tags");if(u.startsWith("http")&&allowed(name,tags))result.add(Station(o.optString("stationuuid"),name,u,o.optString("favicon"),o.optString("country"),tags,province(o.optString("state"))))};return result}
 private val catalog by lazy {java.io.File(filesDir,"stations.json")}
 private fun displayStations(items:List<Station>){stations.clear();stations.addAll(items.sortedByDescending{it.icon.startsWith("http")}.distinctBy{nameKey(it)});render()}
 private var dark=false
 private val navy=Color.rgb(12,34,72)
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun bg(c:Int,r:Int=12)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat()}
 private fun label(s:String,size:Float=16f,color:Int=navy)=TextView(this).apply{text=s;textSize=size;setTextColor(color);gravity=Gravity.CENTER}
 private fun button(s:String,action:()->Unit)=Button(this).apply{text=s;isAllCaps=false;setTextColor(navy);textSize=13f;background=bg(0xffe8eef5.toInt(),8);setOnClickListener{action()}}
 override fun onCreate(b:Bundle?){super.onCreate(b); favorites.addAll(prefs.getStringSet("favorites",emptySet())?:emptySet());dark=false;sortMode=1;build();connect();try{if(catalog.exists())displayStations(parseStations(JSONArray(catalog.readText())))}catch(_:Exception){};load()}
 private fun connect(){val f=MediaController.Builder(this,SessionToken(this,ComponentName(this,RadioService::class.java))).buildAsync();future=f;f.addListener({try{controller=f.get();controller?.addListener(object:Player.Listener{override fun onEvents(player:Player,events:Player.Events){refresh()}});refresh();if(intent.action=="com.olgun.radyo.TOGGLE"){intent.action=null;val p=controller;if(p?.isPlaying==true)p.pause() else if(p?.currentMediaItem!=null){p.prepare();p.play()} else {val u=prefs.getString("lastUrl",null);if(u!=null)start(Station(u,prefs.getString("lastName","Radyo")?:"Radyo",u,"","",""))}}}catch(e:Exception){status.text="Oynatıcı bağlantısı kurulamadı"}},mainExecutor)}
 private fun build(){
 val fg=if(dark) Color.WHITE else navy
 val root=LinearLayout(this).apply{orientation=1;setPadding(dp(10),dp(12),dp(10),dp(8));setBackgroundColor(if(dark) 0xff101827.toInt() else 0xfff8fafc.toInt());fitsSystemWindows=true}
 setContentView(root)
 val head=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
 head.setBackgroundColor(0xfff1f5f9.toInt());head.addView(button("☰"){options()});head.addView(label("◉ RADYO",28f,fg),LinearLayout.LayoutParams(0,dp(54),1f));head.addView(button("⚙"){options()});root.addView(head)
 search=EditText(this).apply{hint="Radyo istasyonu ara...";setSingleLine();setTextColor(fg);setHintTextColor(Color.GRAY);setPadding(dp(12),0,dp(12),0);background=bg(if(dark) 0xff25334a.toInt() else 0xffe2e8f0.toInt())};root.addView(search,LinearLayout.LayoutParams(-1,dp(48)))
 search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){render()};override fun afterTextChanged(s:Editable?){} })
 val tabs=LinearLayout(this);for(t in listOf("Tümü","Favoriler","İller","Türler"))tabs.addView(button(t){mode=t;filter="";if(t=="İller"||t=="Türler")choose(t) else render()},LinearLayout.LayoutParams(0,dp(52),1f));root.addView(tabs)
 status=label("İstasyonlar yükleniyor…",12f,fg);root.addView(status)
 val scroll=ScrollView(this);grid=GridLayout(this).apply{columnCount=3};scroll.addView(grid);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
 val panel=LinearLayout(this).apply{orientation=1;background=bg(navy);setPadding(dp(8),dp(8),dp(8),dp(8))}
 now=label("Radyo seçiniz",18f,Color.WHITE);panel.addView(now)
 val controls=LinearLayout(this).apply{gravity=Gravity.CENTER};controls.addView(button("⏮"){step(-1)});play=button("▶"){controller?.let{if(it.isPlaying)it.pause() else {if(it.playerError!=null)it.prepare();it.play()}}};play.background=bg(0xff0284c7.toInt(),24);play.setTextColor(Color.WHITE);controls.addView(play,LinearLayout.LayoutParams(dp(56),dp(48)).apply{setMargins(dp(8),0,dp(8),0)});controls.addView(button("⏭"){step(1)});panel.addView(controls);recordButton=button("● MP3 Kaydet"){if(recorder.recording){recorder.stop();recordButton.text="Kayıt tamamlanıyor…";recordButton.isEnabled=false} else {val u=selected?.url?:prefs.getString("lastUrl",null);if(u==null)Toast.makeText(this,"Önce radyo seçiniz",Toast.LENGTH_SHORT).show() else {recordStarted=android.os.SystemClock.elapsedRealtime();recorder.start(u){msg->runOnUiThread{recordButton.isEnabled=true;recordButton.text="● MP3 Kaydet";recordButton.background=bg(0xffdbeafe.toInt());recordButton.setTextColor(navy);Toast.makeText(this,msg,Toast.LENGTH_LONG).show()}};recordButton.background=bg(0xffdc2626.toInt());recordButton.setTextColor(Color.WHITE);tickRecord()}}};panel.addView(recordButton)
 val volume=SeekBar(this).apply{max=100;progress=((controller?.volume?:1f)*100).toInt();progressTintList=android.content.res.ColorStateList.valueOf(0xff38bdf8.toInt());thumbTintList=android.content.res.ColorStateList.valueOf(Color.WHITE);setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,p:Int,u:Boolean){if(u)controller?.volume=p/100f};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} })};val sound=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL};sound.addView(label("Ses",14f,Color.WHITE));sound.addView(volume,LinearLayout.LayoutParams(0,dp(42),1f));panel.addView(sound);root.addView(panel);root.addView(label("Muhammed Yusuf OLGUN",12f,fg));render();refresh()
 }
 private fun tickRecord(){if(!recorder.recording)return;val sec=(android.os.SystemClock.elapsedRealtime()-recordStarted)/1000;recordButton.text=String.format("■ Kaydı durdur  %02d:%02d",sec/60,sec%60);handler.postDelayed({tickRecord()},1000)}
 private fun load(){Thread{var data:JSONArray?=null;for(host in listOf("de1.api.radio-browser.info","nl1.api.radio-browser.info","at1.api.radio-browser.info")){try{val conn=URL("https://"+host+"/json/stations/bycountrycodeexact/TR?hidebroken=true&order=votes&reverse=true&limit=1000").openConnection();conn.connectTimeout=8000;conn.readTimeout=12000;conn.setRequestProperty("User-Agent","OlgunRadyo/1.0");data=JSONArray(conn.getInputStream().bufferedReader().use{it.readText()});break}catch(e:Exception){}}
 val incoming=data; if(incoming!=null){try{val old=if(catalog.exists())JSONArray(catalog.readText()) else JSONArray();val ids=mutableSetOf<String>();for(i in 0 until incoming.length())ids.add(incoming.getJSONObject(i).optString("stationuuid"));for(i in 0 until old.length()){val o=old.getJSONObject(i);if(ids.add(o.optString("stationuuid")))incoming.put(o)};val tmp=java.io.File(filesDir,"stations.tmp");tmp.writeText(incoming.toString());tmp.renameTo(catalog)}catch(_:Exception){};val result=parseStations(incoming);runOnUiThread{displayStations(result)}}else runOnUiThread{if(stations.isEmpty())status.text="Bağlantı kurulamadı. Menüden tekrar deneyin."}
 }.start()}
 private fun choose(t:String){val a=if(t=="İller")stations.map{it.state} else stations.flatMap{categories(it)};val choices=a.filter{it.isNotBlank()}.distinct().sortedWith(collator).toTypedArray();AlertDialog.Builder(this).setTitle(t).setItems(choices){_,i->filter=choices[i];render()}.show()}
 private fun render(){if(!::grid.isInitialized||!::status.isInitialized)return;val q=search.text.toString();visible=stations.filter{it.name.contains(q,true)&&(q.isNotBlank()||((mode!="Favoriler"||it.id in favorites)&&(filter.isEmpty()||if(mode=="İller")it.state==filter else categories(it).contains(filter))))};visible=when(sortMode){1->visible.sortedWith(compareBy(collator){it.name});2->visible.sortedWith(compareByDescending(collator){it.name});else->visible};grid.removeAllViews();status.text=visible.size.toString()+" istasyon";val w=(resources.displayMetrics.widthPixels-dp(40))/3
 for(s in visible){val card=LinearLayout(this).apply{orientation=1;setPadding(dp(4),dp(4),dp(4),dp(4));background=bg(Color.WHITE,10).apply{setStroke(dp(1),0xffdbe2ea.toInt())};setOnClickListener{start(s)}}
 val image=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(Color.TRANSPARENT);setImageResource(R.drawable.ic_radio)};card.addView(image,LinearLayout.LayoutParams(-1,dp(65)));showLogo(s,image)
 val name=label(s.name,13f,if(dark)Color.WHITE else navy);name.maxLines=2;card.addView(name,LinearLayout.LayoutParams(-1,dp(36)));card.addView(label(if(s.id in favorites)"♥" else "♡",22f,0xffdc2626.toInt()).apply{setOnClickListener{if(!favorites.add(s.id))favorites.remove(s.id);prefs.edit().putStringSet("favorites",favorites.toSet()).apply();render()}},LinearLayout.LayoutParams(-1,dp(30)));grid.addView(card,GridLayout.LayoutParams().apply{width=w;height=dp(140);setMargins(dp(3),dp(3),dp(3),dp(3))})}}
 private val icons=java.util.concurrent.Executors.newFixedThreadPool(4)
 private fun start(s:Station){selected=s;prefs.edit().putString("lastUrl",s.url).putString("lastName",s.name).apply();sendBroadcast(android.content.Intent(this,RadioWidget::class.java).setAction("com.olgun.radyo.REFRESH"));controller?.let{it.setMediaItem(MediaItem.Builder().setUri(s.url).setMediaMetadata(MediaMetadata.Builder().setTitle(s.name).build()).build());it.prepare();it.play()};refresh()}
 private fun refresh(){if(!::now.isInitialized)return;val p=controller;now.text=(p?.mediaMetadata?.title?:selected?.name?:"Radyo seçiniz").toString()+when{p?.isPlaying==true->" • Canlı yayın";p?.playbackState==Player.STATE_BUFFERING->" • Bağlanıyor";p?.playerError!=null->" • Yayın hatası";else->""};play.text=if(p?.isPlaying==true)"Ⅱ" else "▶"}
 private fun step(d:Int){if(visible.isNotEmpty()){val i=visible.indexOf(selected);start(visible[(i+d+visible.size)%visible.size])}}
 private fun options(){AlertDialog.Builder(this).setTitle("Radyo").setItems(arrayOf("Sıralama","Uyku zamanlayıcısı","Listeyi yenile","Yayın adresi ekle")){_,i->when(i){0->{AlertDialog.Builder(this).setTitle("Sıralama").setSingleChoiceItems(arrayOf("Popülerlik","A–Z","Z–A"),sortMode){d,j->sortMode=j;prefs.edit().putInt("sort",j).apply();render();d.dismiss()}.show()};1->{val mins=intArrayOf(15,30,60,90);AlertDialog.Builder(this).setTitle("Dakika").setItems(mins.map{it.toString()}.toTypedArray()){_,j->handler.postDelayed({controller?.pause()},mins[j]*60000L)}.show()};2->load();3->{val input=EditText(this);input.hint="https://...";AlertDialog.Builder(this).setTitle("Yayın adresi").setView(input).setPositiveButton("Dinle"){_,_->val u=input.text.toString();if(u.startsWith("https://")||u.startsWith("http://"))start(Station(u,"Özel radyo",u,"","",""))}.setNegativeButton("İptal",null).show()}}}.show()}
 override fun onDestroy(){if(recorder.recording)recorder.stop();future?.let{MediaController.releaseFuture(it)};icons.shutdownNow();super.onDestroy()}
}
