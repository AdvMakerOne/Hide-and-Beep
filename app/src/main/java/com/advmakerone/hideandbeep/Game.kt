package com.advmakerone.hideandbeep

import android.content.Context
import kotlin.math.*
import kotlin.random.Random

enum class Cadence { CONSTANT, INCREASING, DECREASING }
enum class Tone { SINE, CHIRP, PULSE, NOISE }
enum class ScreenMode { SLEEP, AWAKE, DARK }
data class Config(val interval:Int=30, val delay:Int=60, val hz:Int=3000, val count:Int=2,
    val duration:Int=300, val gap:Int=250, val volume:Int=40, val tone:Tone=Tone.SINE,
    val screen:ScreenMode=ScreenMode.DARK, val jitter:Boolean=true, val cadence:Cadence=Cadence.INCREASING) {
    fun checked()=copy(interval=interval.coerceIn(5,300),delay=delay.coerceIn(0,300),
        hz=hz.coerceIn(200,8000),count=count.coerceIn(1,10),duration=duration.coerceIn(100,3000),
        gap=gap.coerceIn(100,2000),volume=volume.coerceIn(0,100))
    fun burstMs()=count*duration+(count-1)*gap
    fun periodMs()=max(interval*1000L,burstMs()+100L)
}
class Settings(context:Context) {
    private val p=context.getSharedPreferences("config",Context.MODE_PRIVATE)
    fun load()=Config(p.getInt("interval",30),p.getInt("delay",60),p.getInt("hz",3000),p.getInt("count",2),
        p.getInt("duration",300),p.getInt("gap",250),p.getInt("volume",40),
        runCatching{Tone.valueOf(p.getString("tone","SINE")!!)}.getOrDefault(Tone.SINE),
        runCatching{ScreenMode.valueOf(p.getString("screen","DARK")!!)}.getOrDefault(ScreenMode.DARK),
        p.getBoolean("jitter",true), runCatching{Cadence.valueOf(p.getString("cadence","INCREASING")!!)}.getOrDefault(Cadence.INCREASING)).checked()
    fun save(c:Config){p.edit().putInt("interval",c.interval).putInt("delay",c.delay).putInt("hz",c.hz)
        .putInt("count",c.count).putInt("duration",c.duration).putInt("gap",c.gap).putInt("volume",c.volume)
        .putString("tone",c.tone.name).putString("screen",c.screen.name).putBoolean("jitter",c.jitter).putString("cadence",c.cadence.name).apply()}
}
object Synthesis {
    const val RATE=44100
    fun samples(raw:Config):ShortArray {
        val c=raw.checked()
        val n=c.duration*RATE/1000; val gap=c.gap*RATE/1000
        val out=ShortArray(c.count*n+(c.count-1)*gap)
        val fade=(RATE*0.012).toInt()
        for(b in 0 until c.count) for(i in 0 until n){
            val t=i.toDouble()/RATE
            val phase=2*PI*c.hz*t
            val wave=when(c.tone){
                Tone.SINE->sin(phase)
                Tone.CHIRP->sin(phase*(0.75+0.25*i.toDouble()/n))
                Tone.PULSE->sin(phase)*(0.55+0.45*sin(2*PI*12*t))
                Tone.NOISE->Random.nextDouble(-1.0,1.0)
            }
            val env=min(1.0,min(i.toDouble()/fade,(n-1-i).toDouble()/fade))
            out[b*(n+gap)+i]=(wave*env*Short.MAX_VALUE*0.65*c.volume/100).toInt().toShort()
        }
        return out
    }
}

object ClueTiming {
    fun nextMs(c:Config, elapsedMs:Long, random:Double):Long {
        val progress=(elapsedMs.coerceAtLeast(0)/240000.0).coerceIn(0.0,1.0)
        val factor=when(c.cadence){Cadence.CONSTANT->1.0;Cadence.INCREASING->1.0-0.67*progress;Cadence.DECREASING->1.0+progress}
        val jitter=if(c.jitter) 0.85+0.30*random.coerceIn(0.0,1.0) else 1.0
        return max(c.burstMs()+100L,(c.interval*1000L*factor*jitter).roundToLong().coerceIn(5000,300000))
    }
}
data class RoundResult(val player:String,val millis:Long)
class Scores(context:Context){
    private val prefs=context.getSharedPreferences("scores",Context.MODE_PRIVATE)
    fun load():List<RoundResult> {
        val a=org.json.JSONArray(prefs.getString("rounds","[]") ?: "[]")
        return (0 until a.length()).map { val o=a.getJSONObject(it);RoundResult(o.getString("player"),o.getLong("millis")) }
    }
    fun add(r:RoundResult){val a=org.json.JSONArray();(load()+r).forEach{a.put(org.json.JSONObject().put("player",it.player).put("millis",it.millis))};prefs.edit().putString("rounds",a.toString()).apply()}
    fun clear(){prefs.edit().remove("rounds").apply()}
}

class Roster(context:Context){
    private val p=context.getSharedPreferences("players",Context.MODE_PRIVATE)
    fun load():List<String> = runCatching{val a=org.json.JSONArray(p.getString("names","[]"));(0 until a.length()).map{a.getString(it)}}.getOrDefault(emptyList())
    fun save(names:List<String>){p.edit().putString("names",org.json.JSONArray(names).toString()).apply()}
}
