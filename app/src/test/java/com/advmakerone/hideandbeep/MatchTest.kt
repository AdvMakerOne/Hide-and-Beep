package com.advmakerone.hideandbeep
import org.junit.Test
import org.junit.Assert.*
class MatchTest {
    @Test fun manualHiderSelection(){var m=Match(players=players,turns=1,manual=true);assertTrue(m.needsHider);assertNull(m.record(m.token,"2",100));assertNull(m.chooseHider("invalid"));m=m.chooseHider("3")!!;assertFalse(m.needsHider);assertEquals("3",m.hider.id);assertNull(m.record(m.token,"3",100));assertNull(m.chooseHider("1"));m=m.record(m.token,"1",100)!!.next();assertTrue(m.needsHider);m=m.chooseHider("4")!!;assertEquals("4",m.hider.id);assertEquals(1,m.standings().first().finds)}
    val players=(1..4).map{Player(id="$it",name="Player $it")}
    @Test fun rotationAndExactlyOnce(){var m=Match(players=players,turns=2);val hides=mutableListOf<String>();repeat(8){hides+=m.hider.id;assertNull(m.record(m.token,m.hider.id,100));val token=m.token;val next=m.record(token,m.finders.first().id,1000L+it)!!;assertNull(next.record(token,m.finders.first().id,100));m=next.next()};assertEquals(listOf("1","2","3","4","1","2","3","4"),hides);assertTrue(m.complete);assertEquals(8,m.standings().sumOf{it.finds})}
    @Test fun fixedHiderAndSkip(){val m=Match(players=players,turns=2,fixedHider="1");assertEquals(6,m.total);assertEquals(3,m.finders.size);val next=m.record(m.token,null,0)!!.next();assertEquals("1",next.hider.id);assertEquals(0,next.standings().sumOf{it.finds})}
    @Test fun tieBreakAndStaleToken(){var m=Match(players=players,turns=1);assertNull(m.record("stale","2",100));m=m.record(m.token,"2",5000)!!.next();m=m.record(m.token,"3",2000)!!.next();assertEquals("3",m.standings().first().player.id)}
}
