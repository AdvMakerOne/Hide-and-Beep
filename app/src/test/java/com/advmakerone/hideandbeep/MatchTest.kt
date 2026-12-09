package com.advmakerone.hideandbeep
import org.junit.Test
import org.junit.Assert.*
class MatchTest {
    @Test fun correctWinnerPreservesOpportunityAndTime(){
        var m=Match(players=players,fixedHider="1",roundLimit=1)
        m=m.record(m.token,"2",1234)!!
        assertNull(m.correctWinner(0,"1"));assertNull(m.correctWinner(0,"unknown"));assertNull(m.correctWinner(4,"3"))
        m=m.correctWinner(0,"3")!!
        assertEquals("3",m.results.single().finder);assertEquals(1234L,m.results.single().millis)
        assertEquals(1,m.standings(true).sumOf{it.finds});assertEquals("3",m.standings(true).first().player.id)
        m=m.correctWinner(0,null)!!
        assertEquals(1,m.played.size);assertEquals(1,m.scored.size);assertEquals(0,m.standings(true).sumOf{it.finds})
        assertEquals("4",m.correctWinner(0,"4")!!.results.single().finder)
    }
    @Test fun revokedPointDoesNotUnbalanceRotation(){
        var m=Match(players=players,turns=1)
        repeat(4){m=m.record(m.token,m.finders.first().id,1000)!!.next()}
        m=m.correctWinner(0,null)!!
        assertEquals(4,m.scored.size);assertEquals(3,m.standings(true).sumOf{it.finds})
        val skipped=Match(players=players).let{it.record(it.token,null,0)!!}
        assertNull(skipped.correctWinner(0,"2"))
    }
    @Test fun earlyFinishBalanced(){
        var m=Match(players=players,turns=2)
        repeat(5){m=m.record(m.token,m.finders.first().id,1000L+it)!!.next()}
        m=m.finish();assertTrue(m.complete);assertEquals(5,m.played.size);assertEquals(4,m.scored.size)
        assertEquals(4,m.standings(final=true).sumOf{it.finds});assertNull(m.record(m.token,"2",100))
    }
    @Test fun dedicatedRoundsAndEarlyFinish(){
        var m=Match(players=players,fixedHider="1",roundLimit=3)
        m=m.record(m.token,"2",1000)!!.next().finish()
        assertTrue(m.complete);assertEquals(3,m.total);assertEquals(1,m.scored.size);assertEquals(3,m.standings(true).size)
    }
    @Test fun manualUnbalancedAndSkipped(){
        var m=Match(players=players,manual=true,roundLimit=10)
        listOf("1","1","2","3","4").forEach{h->m=m.chooseHider(h)!!;m=m.record(m.token,m.finders.first().id,1000)!!.next()}
        assertEquals(4,m.scored.size);assertEquals(5,m.played.size)
        m=m.chooseHider("2")!!;m=m.record(m.token,null,0)!!.next()
        assertEquals(4,m.scored.size);assertEquals(5,m.played.size)
    }
    @Test fun noBalancedRotation(){
        var m=Match(players=players,turns=1)
        m=m.record(m.token,"2",100)!!.finish()
        assertFalse(m.competitive);assertEquals(1,m.standings(true).sumOf{it.finds})
    }
    @Test fun manualHiderSelection(){var m=Match(players=players,turns=1,manual=true);assertTrue(m.needsHider);assertNull(m.record(m.token,"2",100));assertNull(m.chooseHider("invalid"));m=m.chooseHider("3")!!;assertFalse(m.needsHider);assertEquals("3",m.hider.id);assertNull(m.record(m.token,"3",100));assertNull(m.chooseHider("1"));m=m.record(m.token,"1",100)!!.next();assertTrue(m.needsHider);m=m.chooseHider("4")!!;assertEquals("4",m.hider.id);assertEquals(1,m.standings().first().finds)}
    val players=(1..4).map{Player(id="$it",name="Player $it")}
    @Test fun rotationAndExactlyOnce(){var m=Match(players=players,turns=2);val hides=mutableListOf<String>();repeat(8){hides+=m.hider.id;assertNull(m.record(m.token,m.hider.id,100));val token=m.token;val next=m.record(token,m.finders.first().id,1000L+it)!!;assertNull(next.record(token,m.finders.first().id,100));m=next.next()};assertEquals(listOf("1","2","3","4","1","2","3","4"),hides);assertTrue(m.complete);assertEquals(8,m.standings().sumOf{it.finds})}
    @Test fun fixedHiderAndSkip(){val m=Match(players=players,turns=2,fixedHider="1");assertEquals(6,m.total);assertEquals(3,m.finders.size);val next=m.record(m.token,null,0)!!.next();assertEquals("1",next.hider.id);assertEquals(0,next.standings().sumOf{it.finds})}
    @Test fun tieBreakAndStaleToken(){var m=Match(players=players,turns=1);assertNull(m.record("stale","2",100));m=m.record(m.token,"2",5000)!!.next();m=m.record(m.token,"3",2000)!!.next();assertEquals("3",m.standings().first().player.id)}
}
