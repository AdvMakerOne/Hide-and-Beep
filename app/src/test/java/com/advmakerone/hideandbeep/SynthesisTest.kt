package com.advmakerone.hideandbeep
import org.junit.Test
import org.junit.Assert.*
class SynthesisTest {
    @Test fun defaultBurst(){val c=Config(); val a=Synthesis.samples(c); assertEquals(37485,a.size);assertEquals(0,a.first().toInt());assertEquals(0,a.last().toInt());assertTrue(a.sliceArray(13230 until 24255).all{it==0.toShort()});assertTrue(a.any{it!=0.toShort()})}
    @Test fun clamping(){assertEquals(8000,Config(hz=100000).checked().hz);assertTrue(Synthesis.samples(Config(volume=0)).all{it==0.toShort()})}
    @Test fun noOverlap(){val c=Config(interval=5,count=10,duration=3000);assertTrue(c.periodMs()>c.burstMs())}
}
