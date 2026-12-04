package com.olgun.radyo
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.ComponentName
import android.widget.RemoteViews
class RadioWidget: AppWidgetProvider(){
 override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){for(id in ids){val v=RemoteViews(c.packageName,R.layout.radio_widget);v.setTextViewText(R.id.widget_title,c.getSharedPreferences("radio",0).getString("lastName","Radyo"));val i=Intent(c,MainActivity::class.java).setAction("com.olgun.radyo.TOGGLE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);v.setOnClickPendingIntent(R.id.widget_play,PendingIntent.getActivity(c,1,i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE));m.updateAppWidget(id,v)}}
 override fun onReceive(c:Context,i:Intent){super.onReceive(c,i);if(i.action=="com.olgun.radyo.REFRESH"){val m=AppWidgetManager.getInstance(c);onUpdate(c,m,m.getAppWidgetIds(ComponentName(c,RadioWidget::class.java)))}}
}