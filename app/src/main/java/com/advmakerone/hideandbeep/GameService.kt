package com.advmakerone.hideandbeep

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.random.Random
import kotlin.math.max

data class GameState(val running:Boolean=false,val paused:Boolean=false,val next:Long=0,val clues:Int=0,val hiding:Boolean=false,val remaining:Long=0,val started:Long=0,val pausedAt:Long=0,val result:Long?=null,val player:String="Player",val error:String?=null)
class GameService:Service(){
    companion object {
        val state=MutableStateFlow(GameState())
        const val FOUND="found"; const val START="start"; const val STOP="stop"; const val PAUSE="pause"; const val NOW="now"
        fun action(c:Context,a:String,player:String="Player"){val i=Intent(c,GameService::class.java).setAction(a).putExtra("player",player); if(a==START)c.startForegroundService(i) else c.startService(i)}
    }
    private val handler=Handler(Looper.getMainLooper())
    private var lock:PowerManager.WakeLock?=null
    private var player:AudioTrack?=null
    private lateinit var config:Config
    private val tick=Runnable{ clue() }
    private val release=Runnable{ releaseAudio() }
    override fun onBind(i:Intent?)=null
    override fun onStartCommand(i:Intent?,flags:Int,startId:Int):Int {
        when(i?.action){
            START -> if(!state.value.running){
                config=Settings(this).load()
                startForeground(1,notification())
                lock=(getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"HideAndBeep:Game").apply{acquire()}
                state.value=GameState(running=true,hiding=true,player=i.getStringExtra("player")?.trim()?.take(40)?.ifBlank{"Player"} ?: "Player")
                schedule(config.delay*1000L)
            }
            STOP -> stopGame()
            FOUND -> {val s=state.value;if(s.running&&!s.hiding&&!s.paused){val elapsed=(SystemClock.elapsedRealtime()-s.started).coerceAtLeast(0);Scores(this).add(RoundResult(s.player,elapsed));stopGame(elapsed)}}
            PAUSE -> if(state.value.running){
                val s=state.value
                if(s.paused){state.value=s.copy(paused=false,started=if(s.started>0)s.started+SystemClock.elapsedRealtime()-s.pausedAt else 0);schedule(s.remaining)}
                else {handler.removeCallbacks(tick);releaseAudio();state.value=s.copy(paused=true,pausedAt=SystemClock.elapsedRealtime(),remaining=max(0,s.next-SystemClock.elapsedRealtime()))}
            }
            NOW -> if(state.value.running&&!state.value.paused&&!state.value.hiding){handler.removeCallbacks(tick);clue()}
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
        player=try{playTone(config)}catch(e:Exception){stopGame(error="Unable to play clue. Check audio output and try again.");return}
        handler.postDelayed(release,config.burstMs()+100L)
        val s=state.value
        val now=SystemClock.elapsedRealtime()
        state.value=s.copy(clues=s.clues+1,hiding=false,started=if(s.hiding)now else s.started)
        val period=ClueTiming.nextMs(config,now-state.value.started,Random.nextDouble())
        schedule(period)
    }
    private fun releaseAudio(){handler.removeCallbacks(release);player?.let{runCatching{it.stop()};it.release()};player=null}
    private fun stopGame(result:Long?=null,error:String?=null){cleanup();state.value=GameState(result=result,error=error);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()}
    private fun cleanup(){handler.removeCallbacks(tick);releaseAudio();lock?.let{if(it.isHeld)it.release()};lock=null}
    override fun onDestroy(){cleanup();if(state.value.running)state.value=GameState();super.onDestroy()}
    private fun notification():Notification{
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("game","Active game",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop=PendingIntent.getService(this,1,Intent(this,GameService::class.java).setAction(STOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,"game").setSmallIcon(R.drawable.ic_app).setContentTitle("Hide & Beep")
            .setContentText("Game in progress").setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Stop",stop).build()).build()
    }
}
fun playTone(c:Config):AudioTrack{
    val data=Synthesis.samples(c)
    val a=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(Synthesis.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(data.size*2).setTransferMode(AudioTrack.MODE_STATIC).build()
    try {check(a.write(data,0,data.size)==data.size);a.play();check(a.playState==AudioTrack.PLAYSTATE_PLAYING);return a}catch(e:Exception){a.release();throw e}
}
