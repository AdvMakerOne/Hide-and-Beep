package com.advmakerone.hideandbeep

import android.content.Context
import kotlin.math.*
import kotlin.random.Random

enum class Tone { SINE, CHIRP, PULSE, NOISE, LOCATOR }
enum class Cadence { FASTER, STEADY, SLOWER }
enum class CadenceStrength { GENTLE, NORMAL, STRONG }
data class Config(val interval:Int=20,val delay:Int=15,val hz:Int=1700,val count:Int=3,val duration:Int=350,val gap:Int=200,
    val volume:Int=80,val tone:Tone=Tone.LOCATOR,val difficulty:Int=0,val stealthBrightness:Int=10,
    val cadence:Cadence=Cadence.FASTER,val cadenceStrength:CadenceStrength=CadenceStrength.NORMAL){
    fun checked()=copy(interval=interval.coerceIn(10,300),delay=delay.coerceIn(0,120),hz=hz.coerceIn(500,6000),
        count=count.coerceIn(1,5),duration=duration.coerceIn(100,2000),gap=gap.coerceIn(100,1000),volume=volume.coerceIn(0,100),difficulty=difficulty.coerceIn(0,100),stealthBrightness=stealthBrightness.coerceIn(5,30))
    fun burstMs()=count*duration+(count-1)*gap
    fun periodMs()=max(interval*1000L,burstMs()+100L)
}
class Settings(context:Context){
    private val p=context.getSharedPreferences("config",Context.MODE_PRIVATE)
    fun load():Config{
        val old=!p.getBoolean("v2",false)
        val c=Config(p.getInt("interval",20),p.getInt("delay",15),p.getInt("hz",1700),
            if(old)3 else p.getInt("count",3),if(old)350 else p.getInt("duration",350),if(old)200 else p.getInt("gap",200),
            p.getInt("volume",80),if(old)Tone.LOCATOR else runCatching{Tone.valueOf(p.getString("tone","LOCATOR")!!)}.getOrDefault(Tone.LOCATOR),
            p.getInt("difficulty",0),p.getInt("stealthBrightness",10),
            runCatching{Cadence.valueOf(p.getString("cadenceMode","FASTER")!!)}.getOrDefault(Cadence.FASTER),
            runCatching{CadenceStrength.valueOf(p.getString("cadenceStrength","NORMAL")!!)}.getOrDefault(CadenceStrength.NORMAL)).checked()
        if(old)save(c)
        return c
    }
    fun save(c:Config){p.edit().putBoolean("v2",true).putInt("interval",c.interval).putInt("delay",c.delay).putInt("hz",c.hz)
        .putInt("count",c.count).putInt("duration",c.duration).putInt("gap",c.gap).putInt("volume",c.volume)
        .putString("tone",c.tone.name).remove("screen").remove("jitter").remove("cadence").putString("cadenceMode",c.cadence.name).putString("cadenceStrength",c.cadenceStrength.name).putInt("difficulty",c.difficulty).putInt("stealthBrightness",c.stealthBrightness).apply()}
}
object Synthesis{
    const val RATE=44100
    // Butterworth biquads; cascaded high/low pass create a useful speech-range broadband transient.
    private class Filter(hz:Double,high:Boolean){
        private val w=2*PI*hz/RATE;private val cosw=cos(w);private val alpha=sin(w)/(2*sqrt(0.5));private val a0=1+alpha
        private val b0=(if(high)(1+cosw)/2 else (1-cosw)/2)/a0
        private val b1=(if(high)-1-cosw else 1-cosw)/a0
        private val b2=b0;private val a1=-2*cosw/a0;private val a2=(1-alpha)/a0
        private var z1=0.0;private var z2=0.0
        fun step(x:Double):Double{val y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y}
    }
    fun samples(raw:Config,random:Random=Random.Default):ShortArray{
        val c=raw.checked();val n=c.duration*RATE/1000;val gap=c.gap*RATE/1000
        val out=ShortArray(c.count*n+(c.count-1)*gap)
        val attack=(RATE*0.005).toInt();val release=(RATE*0.020).toInt()
        val width=1-c.difficulty/100.0
        val low=1700.0*(700.0/1700).pow(width);val high=1700.0*(6000.0/1700).pow(width)
        for(b in 0 until c.count){
            val hp=Filter(low.coerceAtMost(1650.0),true);val lp=Filter(high.coerceAtLeast(1750.0),false)
            val rawPulse=DoubleArray(n)
            for(i in 0 until n){
                val t=i.toDouble()/RATE;val phase=2*PI*c.hz*t
                val wave=when(c.tone){
                    Tone.SINE->sin(phase)
                    Tone.CHIRP->sin(2*PI*(700*t+0.5*(5300.0/(n.toDouble()/RATE))*t*t))
                    Tone.PULSE->sin(phase)*(0.55+0.45*sin(2*PI*12*t))
                    Tone.NOISE->random.nextDouble(-1.0,1.0)
                    Tone.LOCATOR->{
                        val noise=lp.step(hp.step(random.nextDouble(-1.0,1.0)))
                        val tonal=sin(2*PI*1700*t)
                        if(c.difficulty>=90)tonal else noise*(1-c.difficulty/120.0)+tonal*(c.difficulty/120.0)
                    }
                }
                val env=min(1.0,min(i.toDouble()/attack,(n-1-i).toDouble()/release))
                rawPulse[i]=wave*env
            }
            val rms=sqrt(rawPulse.sumOf{it*it}/n).coerceAtLeast(0.0001)
            // Aim for consistent audible pulse RMS while soft-limiting peaks. The system media
            // stream remains under the user's control. App volume 100% never clips PCM.
            val gain=0.36/rms
            val level=c.volume/100.0
            for(i in 0 until n){
                val x=rawPulse[i]*gain
                val magnitude=abs(x)
                val limited=if(magnitude<=0.70)magnitude else 0.70+0.24*tanh((magnitude-0.70)/0.24)
                out[b*(n+gap)+i]=(sign(x)*limited*level*Short.MAX_VALUE).roundToInt().toShort()
            }
        }
        return out
    }
}
object ClueTiming{
    const val MIN_INTERVAL_MS=10_000L
    private const val PROGRESSION_INTERVALS=8.0
    fun nextMs(raw:Config,elapsedMs:Long):Long{
        val c=raw.checked()
        val start=c.interval*1000L
        val strength=when(c.cadenceStrength){
            CadenceStrength.GENTLE->0.40
            CadenceStrength.NORMAL->0.65
            CadenceStrength.STRONG->0.85
        }
        // Scale progression against the selected starting interval, not the number of clues.
        // After eight starting intervals the target is reached; stopping or pausing the
        // hunt does not artificially advance the cadence.
        val progress=(elapsedMs.coerceAtLeast(0).toDouble()/(start*PROGRESSION_INTERVALS)).coerceIn(0.0,1.0)
        val factor=when(c.cadence){
            Cadence.FASTER->1.0-strength*progress
            Cadence.STEADY->1.0
            Cadence.SLOWER->1.0+strength*progress
        }
        val nominal=(start*factor).toLong().coerceAtLeast(MIN_INTERVAL_MS)
        return max(c.burstMs()+100L,nominal)
    }
}

class Roster(context:Context){
    private val p=context.getSharedPreferences("players",Context.MODE_PRIVATE)
    fun load():List<String> = runCatching{val a=org.json.JSONArray(p.getString("names","[]")!!);(0 until a.length()).map{a.getString(it)}}.getOrDefault(emptyList())
}
