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
 private lateinit var dial:TextView
 private lateinit var tuner:SeekBar
 private lateinit var live:TextView
 private lateinit var heart:View
 private fun toggleFavorite(){val s=selected?:return;if(!favorites.add(s.id))favorites.remove(s.id);prefs.edit().putStringSet("favorites",favorites.toSet()).apply();heart.invalidate();render()}
 private fun favoriteIcon():View=object:View(this){val paint=android.graphics.Paint(3);override fun onDraw(c:android.graphics.Canvas){super.onDraw(c);c.save();c.translate(width/2f,height/2f);val z=dp(22)/24f;c.scale(z,z);val path=android.graphics.Path().apply{moveTo(0f,9f);cubicTo(-4f,5f,-12f,0f,-11f,-5f);cubicTo(-10f,-11f,-3f,-12f,0f,-6f);cubicTo(3f,-12f,10f,-11f,11f,-5f);cubicTo(12f,0f,4f,5f,0f,9f);close()};if(selected?.id in favorites){paint.style=android.graphics.Paint.Style.FILL;paint.color=0xffff3030.toInt();c.drawPath(path,paint)};paint.style=android.graphics.Paint.Style.STROKE;paint.strokeWidth=1.8f;paint.color=Color.WHITE;c.drawPath(path,paint);c.restore()}}.apply{contentDescription="Favoriye ekle veya çıkar";setOnClickListener{toggleFavorite()}}
 private fun showFavorites(){val items=stations.filter{it.id in favorites};if(items.isEmpty()){Toast.makeText(this,"Favori radyo yok",Toast.LENGTH_SHORT).show();return};AlertDialog.Builder(this).setTitle("Favoriler").setItems(items.map{it.name}.toTypedArray()){_,i->start(items[i])}.show()}
 private fun flashSkip(v:View,d:Int){v.background=bg(0xff99f6e4.toInt(),24);step(d);v.postDelayed({v.background=skipBackground()},1000)}
 private fun centerPlay(){play.gravity=Gravity.CENTER;play.includeFontPadding=false;play.setPadding(0,0,0,0);play.minHeight=0;play.minimumHeight=0}
 private var pendingStation:Station?=null
 private var tuning=false
 private fun frequency(s:Station?):String {if(s==null)return "ONLINE";val m=Regex("(?<![0-9])(?:8[7-9]|9[0-9]|10[0-8])[.,][0-9](?![0-9])").find(s.name);return m?.value?.replace(',','.')?:"ONLINE"}
 private fun stationPicker(){if(visible.isEmpty()){Toast.makeText(this,"Kanal bulunamadı; listeyi yenileyin",Toast.LENGTH_SHORT).show();return};AlertDialog.Builder(this).setTitle("Radyo kanalları").setItems(visible.map{it.name}.toTypedArray()){_,i->start(visible[i])}.show()}
 private fun updateDial(){if(!::dial.isInitialized)return;val s=selected;dial.text=frequency(s);now.text=s?.name?: "Radyo seçiniz";tuning=true;tuner.max=(visible.size-1).coerceAtLeast(0);tuner.progress=visible.indexOf(s).coerceAtLeast(0);tuning=false;if(::heart.isInitialized)heart.invalidate();}
 private fun swipe(v:View){var x=0f;v.setOnTouchListener{_,e->when(e.action){android.view.MotionEvent.ACTION_DOWN->{x=e.x;true};android.view.MotionEvent.ACTION_UP->{val d=e.x-x;if(kotlin.math.abs(d)>dp(35))step(if(d<0)1 else -1) else v.performClick();true};else->true}}}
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
 private var sortMode=0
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
 private fun parseStations(a:JSONArray):List<Station>{val result=mutableListOf<Station>();for(i in 0 until a.length()){val o=a.getJSONObject(i);val u=o.optString("url_resolved").ifBlank{o.optString("url")};val name=o.optString("name").trim();val tags=o.optString("tags");if(u.startsWith("http")&&allowed(name,tags))result.add(Station(o.optString("stationuuid"),name,u,o.optString("favicon"),o.optString("country"),tags,province(o.optString("state"))))};return result}
 private val catalog by lazy {java.io.File(filesDir,"stations.json")}
 private fun displayStations(items:List<Station>){stations.clear();stations.addAll(items.sortedWith(compareByDescending<Station>{it.url.startsWith("https://")}.thenByDescending{it.icon.startsWith("http")}).distinctBy{nameKey(it)});render()}
 private var dark=false
 private val navy=Color.rgb(12,34,72)
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun bg(c:Int,r:Int=12)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat()}
 private fun label(s:String,size:Float=16f,color:Int=navy)=TextView(this).apply{text=s;textSize=size;setTextColor(color);gravity=Gravity.CENTER}
 private fun button(s:String,action:()->Unit)=Button(this).apply{text=s;isAllCaps=false;setTextColor(navy);textSize=13f;background=bg(0xffe8eef5.toInt(),8);setOnClickListener{action()}}
 override fun onCreate(b:Bundle?){super.onCreate(b); favorites.addAll(prefs.getStringSet("favorites",emptySet())?:emptySet());dark=false;sortMode=0;build();connect();try{if(catalog.exists())displayStations(parseStations(JSONArray(catalog.readText())))}catch(_:Exception){};load()}
 private fun connect(){val f=MediaController.Builder(this,SessionToken(this,ComponentName(this,RadioService::class.java))).buildAsync();future=f;f.addListener({try{controller=f.get();pendingStation?.let{pendingStation=null;start(it)};controller?.addListener(object:Player.Listener{override fun onEvents(player:Player,events:Player.Events){refresh()}});refresh();if(intent.action=="com.olgun.radyo.TOGGLE"){intent.action=null;val p=controller;if(p?.isPlaying==true)p.pause() else if(p?.currentMediaItem!=null){p.prepare();p.play()} else {val u=prefs.getString("lastUrl",null);if(u!=null)start(Station(u,prefs.getString("lastName","Radyo")?:"Radyo",u,"","",""))}}}catch(e:Exception){status.text="Oynatıcı bağlantısı kurulamadı"}},mainExecutor)}
 private fun build(){
 val fg=if(dark) Color.WHITE else navy
 val root=LinearLayout(this).apply{orientation=1;setPadding(dp(10),dp(12),dp(10),dp(8));setBackgroundColor(if(dark) 0xff101827.toInt() else 0xffe9edf2.toInt());fitsSystemWindows=true}
 setContentView(root)
 val head=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
 head.setBackgroundColor(0xffe9edf2.toInt());head.addView(label("DİJİTAL RADYO",24f,fg),LinearLayout.LayoutParams(0,dp(54),1f));root.addView(head)
 search=EditText(this).apply{hint="Radyo istasyonu ara...";setSingleLine();setTextColor(fg);setHintTextColor(Color.GRAY);setPadding(dp(12),0,dp(12),0);background=bg(if(dark) 0xff25334a.toInt() else 0xffe2e8f0.toInt())};
 search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){render()};override fun afterTextChanged(s:Editable?){} })
 val tabs=LinearLayout(this);for(t in listOf("Tümü","Favoriler","İller","Türler"))tabs.addView(button(t){mode=t;filter="";if(t=="İller"||t=="Türler")choose(t) else render()},LinearLayout.LayoutParams(0,dp(52),1f));
 status=label("İstasyonlar yükleniyor…",12f,fg);
 grid=GridLayout(this);val scroll=ScrollView(this);val body=LinearLayout(this).apply{orientation=1};scroll.addView(body);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
 val panel=LinearLayout(this).apply{orientation=1;background=bg(0xff101d29.toInt(),20);setPadding(dp(16),dp(16),dp(16),dp(16))}
 panel.addView(label("FM / INTERNET                         ▂▄▆ ONLINE",12f,0xff7dd3fc.toInt()))
 dial=label("ONLINE",60f,0xff67e8f9.toInt()).apply{typeface=android.graphics.Typeface.MONOSPACE};panel.addView(dial,LinearLayout.LayoutParams(-1,dp(82)))
 now=label("Radyo seçiniz",28f,0xffff3030.toInt());panel.addView(now)
 live=label("● Hazır",14f,0xff94a3b8.toInt());val liveRow=android.widget.FrameLayout(this);liveRow.addView(live,android.widget.FrameLayout.LayoutParams(-1,-1));heart=favoriteIcon();liveRow.addView(heart,android.widget.FrameLayout.LayoutParams(dp(44),-1,Gravity.RIGHT));panel.addView(liveRow,LinearLayout.LayoutParams(-1,dp(44)))
 val scale=object:View(this){val p=android.graphics.Paint(3);override fun onDraw(c:android.graphics.Canvas){super.onDraw(c);for(j in 0..40){val x=width*j/40f;p.color=0xff94a3b8.toInt();p.strokeWidth=dp(1).toFloat();c.drawLine(x,dp(4).toFloat(),x,dp(if(j%5==0)25 else 14).toFloat(),p)};p.color=0xffff3030.toInt();p.strokeWidth=dp(3).toFloat();c.drawLine(width/2f,0f,width/2f,height.toFloat(),p)}};panel.addView(scale,LinearLayout.LayoutParams(-1,dp(32)));swipe(scale);swipe(dial);swipe(now)
 tuner=SeekBar(this).apply{max=0;progressTintList=android.content.res.ColorStateList.valueOf(0xffff3030.toInt());thumbTintList=android.content.res.ColorStateList.valueOf(0xffff3030.toInt());setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(b:SeekBar?,p:Int,u:Boolean){if(u&&!tuning){visible.getOrNull(p)?.let{dial.text=frequency(it);now.text=it.name}}};override fun onStartTrackingTouch(b:SeekBar?){};override fun onStopTrackingTouch(b:SeekBar?){visible.getOrNull(b?.progress?:0)?.let{start(it)}}})};panel.addView(tuner)
 panel.addView(label("← Kanal seçmek için kaydır →",12f,0xff94a3b8.toInt()))
 val quick=LinearLayout(this);quick.addView(button("Kanallar"){stationPicker()},LinearLayout.LayoutParams(0,dp(44),1f));quick.addView(button("♡ Favori"){selected?.let{if(!favorites.add(it.id))favorites.remove(it.id);prefs.edit().putStringSet("favorites",favorites.toSet()).apply();render();Toast.makeText(this,if(it.id in favorites)"Favoriye eklendi" else "Favoriden çıkarıldı",Toast.LENGTH_SHORT).show()}},LinearLayout.LayoutParams(0,dp(44),1f));
 val controls=LinearLayout(this).apply{gravity=Gravity.CENTER};controls.addView(button("⏮"){step(-1)});play=button("▶"){controller?.let{if(it.isPlaying)it.pause() else {if(it.currentMediaItem==null||it.currentMediaItem?.localConfiguration?.uri?.toString()!=selected?.url){selected?.let{station->start(station)}}else{if(it.playerError!=null)it.prepare();it.play()}}}};play.background=bg(0xff14b8a6.toInt(),24);play.setTextColor(Color.BLACK);play.typeface=android.graphics.Typeface.DEFAULT_BOLD;play.textSize=26f;centerPlay();controls.addView(play,LinearLayout.LayoutParams(dp(56),dp(48)).apply{setMargins(dp(8),0,dp(8),0)});controls.addView(button("⏭"){step(1)});body.addView(panel);body.addView(View(this),LinearLayout.LayoutParams(-1,dp(16)));body.addView(controls);controls.getChildAt(0).background=skipBackground();controls.getChildAt(2).background=skipBackground();buttonGaps(controls);controls.getChildAt(0).setOnClickListener{flashSkip(it,-1)};controls.getChildAt(2).setOnClickListener{flashSkip(it,1)};recordButton=button("Mp3 Kaydet"){if(recorder.recording){recorder.stop();recordButton.text="Kayıt tamamlanıyor…";recordButton.isEnabled=false} else {val u=selected?.url?:prefs.getString("lastUrl",null);if(u==null)Toast.makeText(this,"Önce radyo seçiniz",Toast.LENGTH_SHORT).show() else {recordStarted=android.os.SystemClock.elapsedRealtime();recorder.start(u){msg->runOnUiThread{recordButton.isEnabled=true;recordButton.text="Mp3 Kaydet";recordButton.background=bg(0xffd1d5db.toInt());recordButton.setTextColor(Color.BLACK);Toast.makeText(this,msg,Toast.LENGTH_LONG).show()}};recordButton.background=bg(0xffd1d5db.toInt());recordButton.setTextColor(0xffdc2626.toInt());tickRecord()}}};
 val volume=SeekBar(this).apply{max=100;progress=((controller?.volume?:1f)*100).toInt();progressTintList=android.content.res.ColorStateList.valueOf(0xff38bdf8.toInt());thumbTintList=android.content.res.ColorStateList.valueOf(Color.WHITE);setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,p:Int,u:Boolean){if(u)controller?.volume=p/100f};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} })};val sound=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL};sound.addView(label("Ses",14f,navy));sound.addView(volume,LinearLayout.LayoutParams(0,dp(42),1f));body.addView(sound);val cards=LinearLayout(this);cards.addView(button("◉\nKanallar"){mode="Tümü";filter="";render();stationPicker()}.apply{background=bg(0xffbae6fd.toInt());setTextColor(Color.BLACK);gravity=Gravity.CENTER;setPadding(0,0,0,0)},LinearLayout.LayoutParams(0,dp(64),1f));cards.addView(button("⚙\nAyarlar"){options()}.apply{background=bg(0xffd1d5db.toInt());setTextColor(Color.BLACK);gravity=Gravity.CENTER;setPadding(0,0,0,0)},LinearLayout.LayoutParams(0,dp(64),1f));cards.addView(button("♡\nFavoriler"){showFavorites()}.apply{background=bg(0xffffb3b3.toInt());setTextColor(Color.BLACK);gravity=Gravity.CENTER;setPadding(0,0,0,0)},LinearLayout.LayoutParams(0,dp(64),1f));buttonGaps(cards);body.addView(cards);body.addView(View(this),LinearLayout.LayoutParams(-1,dp(32)));val records=LinearLayout(this);recordButton.background=bg(0xffd1d5db.toInt());recordButton.setTextColor(Color.BLACK);records.addView(recordButton,LinearLayout.LayoutParams(0,dp(52),1f));records.addView(button("Kayda Git"){openRecordings()}.apply{background=bg(0xffd1d5db.toInt());setTextColor(Color.BLACK)},LinearLayout.LayoutParams(0,dp(52),1f));buttonGaps(records);val centered=LinearLayout(this).apply{gravity=Gravity.CENTER};centered.addView(View(this),LinearLayout.LayoutParams(0,1,1f));centered.addView(records,LinearLayout.LayoutParams(0,dp(52),1f));centered.addView(View(this),LinearLayout.LayoutParams(0,1,1f));body.addView(centered);body.addView(label("Muhammed Yusuf OLGUN",12f,0xffa3aab4.toInt()),LinearLayout.LayoutParams(-1,dp(38)));render();refresh()
 }
 private fun openRecordings(){try{val uri=android.net.Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload%2FRadyo");val intent=android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply{type="audio/*";addCategory(android.content.Intent.CATEGORY_OPENABLE);putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,uri)};startActivityForResult(intent,42)}catch(e:Exception){try{startActivity(android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))}catch(_:Exception){Toast.makeText(this,"Download/Radyo klasörünü açın",Toast.LENGTH_LONG).show()}}}
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:android.content.Intent?){super.onActivityResult(requestCode,resultCode,data);if(requestCode==42&&resultCode==RESULT_OK){data?.data?.let{uri->try{startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri,"audio/*").addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))}catch(_:Exception){Toast.makeText(this,"Ses oynatıcı bulunamadı",Toast.LENGTH_SHORT).show()}}}}
 private fun buttonGaps(row:LinearLayout){val gap=(resources.displayMetrics.xdpi*2f/25.4f).toInt().coerceAtLeast(dp(4));for(i in 0 until row.childCount){val v=row.getChildAt(i);val p=v.layoutParams as LinearLayout.LayoutParams;p.leftMargin=if(i==0)0 else gap; p.rightMargin=0;v.layoutParams=p}}
 private fun skipBackground()=android.graphics.drawable.StateListDrawable().apply{addState(intArrayOf(android.R.attr.state_pressed),bg(0xff99f6e4.toInt(),24));addState(intArrayOf(),bg(0xffd1d5db.toInt(),24))}
 private fun tickRecord(){if(!recorder.recording)return;val sec=(android.os.SystemClock.elapsedRealtime()-recordStarted)/1000;recordButton.text=String.format("■ Kaydı durdur  %02d:%02d",sec/60,sec%60);handler.postDelayed({tickRecord()},1000)}
 private fun load(){Thread{var data:JSONArray?=null;for(host in listOf("de1.api.radio-browser.info","nl1.api.radio-browser.info","at1.api.radio-browser.info")){try{val conn=URL("https://"+host+"/json/stations/bycountrycodeexact/TR?hidebroken=true&order=votes&reverse=true&limit=1000").openConnection();conn.connectTimeout=8000;conn.readTimeout=12000;conn.setRequestProperty("User-Agent","OlgunRadyo/1.0");data=JSONArray(conn.getInputStream().bufferedReader().use{it.readText()});break}catch(e:Exception){}}
 val incoming=data; if(incoming!=null){try{val old=if(catalog.exists())JSONArray(catalog.readText()) else JSONArray();val ids=mutableSetOf<String>();for(i in 0 until incoming.length())ids.add(incoming.getJSONObject(i).optString("stationuuid"));for(i in 0 until old.length()){val o=old.getJSONObject(i);if(ids.add(o.optString("stationuuid")))incoming.put(o)};val tmp=java.io.File(filesDir,"stations.tmp");tmp.writeText(incoming.toString());tmp.renameTo(catalog)}catch(_:Exception){};val result=parseStations(incoming);runOnUiThread{displayStations(result)}}else runOnUiThread{if(stations.isEmpty())status.text="Bağlantı kurulamadı. Menüden tekrar deneyin."}
 }.start()}
 private fun choose(t:String){val a=if(t=="İller")stations.map{it.state} else stations.flatMap{categories(it)};val choices=a.filter{it.isNotBlank()}.distinct().sortedWith(collator).toTypedArray();AlertDialog.Builder(this).setTitle(t).setItems(choices){_,i->filter=choices[i];render()}.show()}
 private fun render(){if(!::grid.isInitialized||!::status.isInitialized)return;val q=search.text.toString();visible=stations.filter{it.name.contains(q,true)&&(q.isNotBlank()||((mode!="Favoriler"||it.id in favorites)&&(filter.isEmpty()||if(mode=="İller")it.state==filter else categories(it).contains(filter))))};visible=when(sortMode){1->visible.sortedWith(compareBy(collator){it.name});2->visible.sortedWith(compareByDescending(collator){it.name});else->visible};status.text=visible.size.toString()+" istasyon";if(selected==null)selected=visible.firstOrNull();updateDial()}
 private val icons=java.util.concurrent.Executors.newFixedThreadPool(4)
 private fun start(s:Station){selected=s;updateDial();if(controller==null)pendingStation=s;prefs.edit().putString("lastUrl",s.url).putString("lastName",s.name).apply();sendBroadcast(android.content.Intent(this,RadioWidget::class.java).setAction("com.olgun.radyo.REFRESH"));controller?.let{it.setMediaItem(MediaItem.Builder().setUri(s.url).setMediaMetadata(MediaMetadata.Builder().setTitle(s.name).build()).build());it.prepare();it.play()};refresh()}
 private fun refresh(){if(!::now.isInitialized)return;val p=controller;now.text=selected?.name?:p?.mediaMetadata?.title?.toString()?:"Radyo seçiniz";live.text=when{p?.isPlaying==true->" • Canlı yayın";p?.playbackState==Player.STATE_BUFFERING->" • Bağlanıyor";p?.playerError!=null->" • Yayın hatası";else->" • Hazır"};play.text=if(p?.isPlaying==true)"■" else "▶"}
 private fun step(d:Int){if(visible.isNotEmpty()){val i=visible.indexOf(selected);start(visible[(i+d+visible.size)%visible.size])}}
 private fun options(){AlertDialog.Builder(this).setTitle("Radyo").setItems(arrayOf("Sıralama","Uyku zamanlayıcısı","Listeyi yenile","Yayın adresi ekle")){_,i->when(i){0->{AlertDialog.Builder(this).setTitle("Sıralama").setSingleChoiceItems(arrayOf("Popülerlik","A–Z","Z–A"),sortMode){d,j->sortMode=j;prefs.edit().putInt("sort",j).apply();render();d.dismiss()}.show()};1->{val mins=intArrayOf(15,30,60,90);AlertDialog.Builder(this).setTitle("Dakika").setItems(mins.map{it.toString()}.toTypedArray()){_,j->handler.postDelayed({controller?.pause()},mins[j]*60000L)}.show()};2->load();3->{val input=EditText(this);input.hint="https://...";AlertDialog.Builder(this).setTitle("Yayın adresi").setView(input).setPositiveButton("Dinle"){_,_->val u=input.text.toString();if(u.startsWith("https://")||u.startsWith("http://"))start(Station(u,"Özel radyo",u,"","",""))}.setNegativeButton("İptal",null).show()}}}.show()}
 override fun onDestroy(){if(recorder.recording)recorder.stop();future?.let{MediaController.releaseFuture(it)};icons.shutdownNow();super.onDestroy()}
}
