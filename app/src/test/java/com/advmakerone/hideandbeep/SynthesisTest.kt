package com.advmakerone.hideandbeep
import org.junit.Test
import org.junit.Assert.*
import kotlin.random.Random
class SynthesisTest {
    @Test fun defaultBurst(){val c=Config();val a=Synthesis.samples(c,Random(42));val n=c.duration*Synthesis.RATE/1000;val gap=c.gap*Synthesis.RATE/1000;assertEquals(n*c.count+gap*(c.count-1),a.size);assertEquals(0,a.first().toInt());assertEquals(0,a.last().toInt());assertTrue(a.sliceArray(n until n+gap).all{it==0.toShort()});assertTrue(a.any{it!=0.toShort()})}
    @Test fun clamping(){assertEquals(6000,Config(hz=100000).checked().hz);assertEquals(10,Config(interval=1).checked().interval);assertEquals(120,Config(interval=300).checked().interval);assertTrue(Synthesis.samples(Config(volume=0)).all{it==0.toShort()})}
    @Test fun noOverlap(){val c=Config(interval=10,count=5,duration=2000,gap=1000);assertTrue(ClueTiming.nextMs(c,240000,0.0)>c.burstMs())}
    @Test fun cadence(){val c=Config(interval=30,jitter=false);assertTrue(ClueTiming.nextMs(c,240000,0.5)<ClueTiming.nextMs(c,0,0.5));val d=c.copy(cadence=Cadence.DECREASING);assertTrue(ClueTiming.nextMs(d,240000,0.5)>ClueTiming.nextMs(d,0,0.5));val j=c.copy(jitter=true,cadence=Cadence.CONSTANT);assertEquals(25500L,ClueTiming.nextMs(j,0,0.0));assertEquals(34500L,ClueTiming.nextMs(j,0,1.0))}
    @Test fun practicalTimingBounds(){
        for(mode in Cadence.entries)for(interval in listOf(10,30,60,120))for(elapsed in listOf(0L,120000L,240000L,480000L))for(random in listOf(0.0,0.5,1.0)){
            val ms=ClueTiming.nextMs(Config(interval=interval,cadence=mode),elapsed,random)
            assertTrue(ms in 10000L..120000L)
        }
    }
    @Test fun locatorLoudness(){
        val c=Config();val a=Synthesis.samples(c,Random(42));val n=c.duration*Synthesis.RATE/1000
        val rms=kotlin.math.sqrt(a.take(n).sumOf{val x=it.toDouble()/32767;x*x}/n)
        assertTrue("Default locator RMS: $rms",rms>0.20)
        val low=Synthesis.samples(c.copy(volume=40),Random(42));val high=Synthesis.samples(c.copy(volume=80),Random(42))
        val lowEnergy=low.sumOf{it.toDouble()*it};val highEnergy=high.sumOf{it.toDouble()*it}
        assertEquals(4.0,highEnergy/lowEnergy,0.01)
    }
    @Test fun boundedAudio(){Tone.entries.forEach{t->val a=Synthesis.samples(Config(tone=t,volume=100),Random(1));assertTrue(a.all{kotlin.math.abs(it.toInt())<=30802});assertTrue(a.any{it!=0.toShort()})}}
}
