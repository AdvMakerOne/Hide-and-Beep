package com.advmakerone.hideandbeep
import org.junit.Test
import org.junit.Assert.*
import kotlin.random.Random
class SynthesisTest {
    @Test fun defaultBurst(){val c=Config();val a=Synthesis.samples(c,Random(42));val n=c.duration*Synthesis.RATE/1000;val gap=c.gap*Synthesis.RATE/1000;assertEquals(n*c.count+gap*(c.count-1),a.size);assertEquals(0,a.first().toInt());assertEquals(0,a.last().toInt());assertTrue(a.sliceArray(n until n+gap).all{it==0.toShort()});assertTrue(a.any{it!=0.toShort()})}
    @Test fun clamping(){assertEquals(6000,Config(hz=100000).checked().hz);assertEquals(10,Config(interval=1).checked().interval);assertEquals(300,Config(interval=300).checked().interval);assertTrue(Synthesis.samples(Config(volume=0)).all{it==0.toShort()})}
    @Test fun noOverlap(){val c=Config(interval=10,count=5,duration=2000,gap=1000);assertTrue(ClueTiming.nextMs(c,100_000L)>c.burstMs())}
    @Test fun cadence(){
        val c=Config(interval=30)
        assertEquals(30_000L,ClueTiming.nextMs(c,0L))
        assertEquals(20_250L,ClueTiming.nextMs(c,120_000L))
        assertEquals(10_500L,ClueTiming.nextMs(c,240_000L))
        assertEquals(10_500L,ClueTiming.nextMs(c,999_000L))
        assertEquals(30_000L,ClueTiming.nextMs(c.copy(cadence=Cadence.STEADY),999_000L))
        assertEquals(49_500L,ClueTiming.nextMs(c.copy(cadence=Cadence.SLOWER),240_000L))
    }
    @Test fun scalableCadence(){
        for(start in listOf(30,60,300)){
            val c=Config(interval=start)
            val duration=start*8000L
            val initial=ClueTiming.nextMs(c,0L)
            val midpoint=ClueTiming.nextMs(c,duration/2)
            val final=ClueTiming.nextMs(c,duration)
            assertEquals(start*1000L,initial)
            assertTrue(midpoint<initial)
            assertTrue(final<midpoint)
            assertTrue(final>=10_000L)
            assertTrue(ClueTiming.nextMs(c.copy(cadence=Cadence.SLOWER),duration)>initial)
            assertEquals(initial,ClueTiming.nextMs(c.copy(cadence=Cadence.STEADY),duration))
        }
    }
    @Test fun strengthsAndBounds(){
        val c=Config(interval=300)
        val t=2_400_000L
        assertTrue(ClueTiming.nextMs(c.copy(cadenceStrength=CadenceStrength.STRONG),t)<ClueTiming.nextMs(c,t))
        assertTrue(ClueTiming.nextMs(c.copy(cadenceStrength=CadenceStrength.GENTLE),t)>ClueTiming.nextMs(c,t))
        assertEquals(10_000L,ClueTiming.nextMs(Config(interval=10),t))
        assertEquals(300_000L,ClueTiming.nextMs(Config(interval=300,cadence=Cadence.STEADY),t))
        assertEquals(300,Config(interval=999).checked().interval)
        assertEquals(10,Config(interval=-1).checked().interval)
        assertTrue(ClueTiming.nextMs(Config(interval=10,count=5,duration=2000,gap=1000),t)>10_000L)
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
