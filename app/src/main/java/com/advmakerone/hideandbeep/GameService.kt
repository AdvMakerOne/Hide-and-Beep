package com.advmakerone.hideandbeep

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.random.Random
import kotlin.math.max

data class GameState(val running:Boolean=false,val paused:Boolean=false,val next:Long=0,val clues:Int=0,val hiding:Boolean=false,val remaining:Long=0)
class GameService:Service(){
    companion object {
        val state=MutableStateFlow(GameState())
        const val START="start"; const val STOP="stop"; const val PAUSE="pause"; const val NOW="now"
        fun action(c:Context,a:String){val i=Intent(c,GameService::class.java).setAction(a); if(a==START)c.startForegroundService(i) else c.startService(i)}
    }
    private val handler=Handler(Looper.getMainLooper())
    private var lock:PowerManager.WakeLock?=null
    private var player:AudioTrack?=null
    private lateinit var config:Config
    private val tick=Runnable{ clue() }
    override fun onBind(i:Intent?)=null
    override fun onStartCommand(i:Intent?,flags:Int,startId:Int):Int {
        when(i?.action){
            START -> if(!state.value.running){
                config=Settings(this).load()
                startForeground(1,notification())
                lock=(getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"HideAndBeep:Game").apply{acquire()}
                state.value=GameState(running=true,hiding=config.delay>0)
                schedule(config.delay*1000L)
            }
            STOP -> stopGame()
            PAUSE -> if(state.value.running){
                val s=state.value
                if(s.paused){state.value=s.copy(paused=false);schedule(s.remaining)}
                else {handler.removeCallbacks(tick);releaseAudio();state.value=s.copy(paused=true,remaining=max(0,s.next-SystemClock.elapsedRealtime()))}
            }
            NOW -> if(state.value.running&&!state.value.paused){handler.removeCallbacks(tick);clue()}
        }
        return START_NOT_STICKY
    }
    private fun schedule(ms:Long){
        state.value=state.value.copy(next=SystemClock.elapsedRealtime()+ms)
        handler.removeCallbacks(tick);handler.postDelayed(tick,ms)
    }
    private fun clue(){
        if(!state.value.running||state.value.paused)return
        releaseAudio()
        player=runCatching{playTone(config)}.getOrNull()
        state.value=state.value.copy(clues=state.value.clues+1,hiding=false)
        val base=config.periodMs()
        val period=if(config.jitter)max(config.burstMs()+100L,(base*Random.nextDouble(.8,1.2)).toLong()) else base
        schedule(period)
    }
    private fun releaseAudio(){player?.let{runCatching{it.stop()};it.release()};player=null}
    private fun stopGame(){cleanup();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()}
    private fun cleanup(){handler.removeCallbacks(tick);releaseAudio();lock?.let{if(it.isHeld)it.release()};lock=null;state.value=GameState()}
    override fun onDestroy(){cleanup();super.onDestroy()}
    private fun notification():Notification{
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("game","Active game",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop=PendingIntent.getService(this,1,Intent(this,GameService::class.java).setAction(STOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,"game").setSmallIcon(R.drawable.ic_app).setContentTitle("Hide & Beep")
            .setContentText("Game in progress").setContentIntent(open).setOngoing(true).setSilent(true)
            .addAction(Notification.Action.Builder(null,"Stop",stop).build()).build()
    }
}
fun playTone(c:Config):AudioTrack{
    val data=Synthesis.samples(c)
    val a=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(Synthesis.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(data.size*2).setTransferMode(AudioTrack.MODE_STATIC).build()
    try {check(a.write(data,0,data.size)==data.size);a.play();return a}catch(e:Exception){a.release();throw e}
}
