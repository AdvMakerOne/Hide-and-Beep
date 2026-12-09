package com.advmakerone.hideandbeep

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.random.Random

data class GameState(val running:Boolean=false,val paused:Boolean=false,val next:Long=0,val clues:Int=0,val hiding:Boolean=false,
    val remaining:Long=0,val started:Long=0,val pausedAt:Long=0,val roundToken:String="",val error:String?=null){
    fun elapsed(now:Long)=if(hiding||!running)0L else ((if(paused)pausedAt else now)-started).coerceAtLeast(0)
}
class GameService:Service(){
    companion object {
        val state=MutableStateFlow(GameState())
        const val FOUND="found";const val START="start";const val STOP="stop";const val PAUSE="pause";const val NOW="now"
        fun action(c:Context,a:String,token:String="",finder:String?=null){
            val i=Intent(c,GameService::class.java).setAction(a).putExtra("token",token).putExtra("finder",finder)
            if(a==START)c.startForegroundService(i) else if(state.value.running)c.startService(i)
        }
    }
    private val handler=Handler(Looper.getMainLooper())
    private var lock:PowerManager.WakeLock?=null
    private var player:AudioTrack?=null
    private lateinit var config:Config
    private lateinit var pcm:ShortArray
    private val tick=Runnable{clue()}
    private val release=Runnable{releaseAudio()}
    override fun onBind(i:Intent?)=null
    override fun onStartCommand(i:Intent?,flags:Int,startId:Int):Int {
        val s=state.value
        when(i?.action){
            START -> if(!s.running){
                startForeground(1,notification())
                val m=MatchStore(this).active()
                if(m==null||m.complete||m.awaitingNext||m.needsHider||m.token!=i.getStringExtra("token")){stopGame();return START_NOT_STICKY}
                config=Settings(this).load()
                if(config.volume==0){stopGame("Clue volume is zero.");return START_NOT_STICKY}
                try{
                    pcm=Synthesis.samples(config)
                    lock=(getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"HideAndBeep:Game").apply{acquire()}
                    state.value=GameState(running=true,hiding=true,roundToken=m.token)
                    schedule(config.delay*1000L)
                }catch(e:Exception){stopGame("Could not start the hunt. Try again.")}
            }
            STOP -> if(s.running&&(i.getStringExtra("token").isNullOrEmpty()||i.getStringExtra("token")==s.roundToken))stopGame()
            FOUND -> if(s.running&&!s.hiding&&!s.paused&&i.getStringExtra("token")==s.roundToken){
                val finder=i.getStringExtra("finder")
                if(finder!=null){
                    try{if(MatchStore(this).record(s.roundToken,finder,s.elapsed(SystemClock.elapsedRealtime()))!=null)stopGame()}
                    catch(e:Exception){stopGame("Could not save this round. Please try again.")}
                }
            }
            PAUSE -> if(s.running&&i.getStringExtra("token")==s.roundToken){
                val now=SystemClock.elapsedRealtime()
                if(s.paused){state.value=s.copy(paused=false,started=if(s.hiding)0L else s.started+now-s.pausedAt);schedule(s.remaining)}
                else{handler.removeCallbacks(tick);releaseAudio();state.value=s.copy(paused=true,pausedAt=now,remaining=(s.next-now).coerceAtLeast(0))}
            }
            NOW -> if(s.running&&!s.paused&&!s.hiding&&i.getStringExtra("token")==s.roundToken){handler.removeCallbacks(tick);clue()}
            else -> if(!s.running)stopSelf()
        }
        return START_NOT_STICKY
    }
    private fun schedule(ms:Long){state.value=state.value.copy(next=SystemClock.elapsedRealtime()+ms);handler.removeCallbacks(tick);handler.postDelayed(tick,ms)}
    private fun clue(){
        val s=state.value;if(!s.running||s.paused)return
        releaseAudio()
        val now=SystemClock.elapsedRealtime()
        player=try{playPcm(pcm)}catch(e:Exception){stopGame("Unable to play clue. Check audio output.");return}
        handler.postDelayed(release,config.burstMs()+100L)
        state.value=s.copy(clues=s.clues+1,hiding=false,started=if(s.hiding)now else s.started)
        schedule(ClueTiming.nextMs(config,now-state.value.started,Random.nextDouble()))
    }
    private fun releaseAudio(){handler.removeCallbacks(release);player?.let{runCatching{it.stop()};it.release()};player=null}
    private fun stopGame(error:String?=null){cleanup();state.value=GameState(error=error);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()}
    private fun cleanup(){handler.removeCallbacks(tick);releaseAudio();lock?.let{if(it.isHeld)it.release()};lock=null}
    override fun onDestroy(){cleanup();if(state.value.running)state.value=GameState();super.onDestroy()}
    private fun notification():Notification{
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("game","Active game",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop=PendingIntent.getService(this,1,Intent(this,GameService::class.java).setAction(STOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,"game").setSmallIcon(R.drawable.ic_app).setContentTitle("Hide & Beep")
            .setContentText("Hunt in progress").setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Stop",stop).build()).build()
    }
}
fun playTone(c:Config)=playPcm(Synthesis.samples(c))
private fun playPcm(data:ShortArray):AudioTrack{
    val a=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(Synthesis.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(data.size*2).setTransferMode(AudioTrack.MODE_STATIC).build()
    try{check(a.write(data,0,data.size)==data.size);a.play();check(a.playState==AudioTrack.PLAYSTATE_PLAYING);return a}catch(e:Exception){a.release();throw e}
}
