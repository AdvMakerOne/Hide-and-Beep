package com.advmakerone.hideandbeep
import org.junit.Test
import org.junit.Assert.*
import kotlin.random.Random
class SynthesisTest {
    @Test fun defaultBurst(){val c=Config();val a=Synthesis.samples(c,Random(42));val n=c.duration*Synthesis.RATE/1000;val gap=c.gap*Synthesis.RATE/1000;assertEquals(n*c.count+gap*(c.count-1),a.size);assertEquals(0,a.first().toInt());assertEquals(0,a.last().toInt());assertTrue(a.sliceArray(n until n+gap).all{it==0.toShort()});assertTrue(a.any{it!=0.toShort()})}
    @Test fun clamping(){assertEquals(6000,Config(hz=100000).checked().hz);assertEquals(10,Config(interval=1).checked().interval);assertEquals(120,Config(interval=300).checked().interval);assertTrue(Synthesis.samples(Config(volume=0)).all{it==0.toShort()})}
    @Test fun noOverlap(){val c=Config(interval=10,count=5,duration=2000,gap=1000);assertTrue(ClueTiming.nextMs(c,10)>c.burstMs())}
    @Test fun cadence(){
        val c=Config(interval=30)
        assertEquals(listOf(30000L,27000L,24000L,21000L,18000L,15000L,12000L,10000L,10000L),(0..8).map{ClueTiming.nextMs(c,it)})
        assertEquals(6000L,ClueTiming.reductionMs(Config(interval=60)))
        assertEquals(108000L,ClueTiming.nextMs(Config(interval=120),1))
    }
    @Test fun practicalTimingBounds(){
        for(interval in listOf(10,30,60,120))for(count in 0..100)assertTrue(ClueTiming.nextMs(Config(interval=interval),count) in 10000L..120000L)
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
