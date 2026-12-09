package com.advmakerone.hideandbeep

import java.util.UUID

data class Player(val id:String=UUID.randomUUID().toString(),val name:String,val avatar:Int=0,val photo:String?=null)
data class HuntResult(val hider:String,val finder:String?,val millis:Long,val completed:Boolean=finder!=null)
data class Standing(val player:Player,val finds:Int,val best:Long?)
data class Match(val id:String=UUID.randomUUID().toString(),val players:List<Player>,val turns:Int=2,
    val fixedHider:String?=null,val first:Int=0,val results:List<HuntResult> = emptyList(),val awaitingNext:Boolean=false,
    val manual:Boolean=false,val chosenHider:String?=null,val roundLimit:Int?=null,val finished:Boolean=false){
    init { require(players.size in 2..12 && players.map{it.id}.distinct().size==players.size); require(turns in 1..20);require(roundLimit==null||roundLimit in 1..240);require(first in players.indices);require(fixedHider==null||players.any{it.id==fixedHider}) }
    val total:Int get()=roundLimit?:if(fixedHider==null)players.size*turns else turns*(players.size-1)
    val complete:Boolean get()=finished||results.size>=total
    val number:Int get()=if(awaitingNext)results.size else results.size+1
    val needsHider:Boolean get()=manual&&chosenHider==null&&!complete&&!awaitingNext
    val hider:Player get()=players.firstOrNull{it.id==(if(manual)chosenHider else fixedHider)}?:players[(first+results.size)%players.size]
    fun chooseHider(id:String):Match?=if(needsHider&&players.any{it.id==id})copy(chosenHider=id) else null
    val finders:List<Player> get()=players.filter{it.id!=hider.id}
    val token:String get()="$id:${results.size}"
    fun record(roundToken:String,finder:String?,millis:Long):Match? {
        if(complete||awaitingNext||needsHider||token!=roundToken||millis<0||finder!=null&&finders.none{it.id==finder})return null
        return copy(results=results+HuntResult(hider.id,finder,millis),awaitingNext=true)
    }
    fun next()=if(complete)this else copy(awaitingNext=false,chosenHider=null)
    fun finish()=copy(finished=true)
    fun correctWinner(index:Int,finder:String?):Match? {
        val round=results.getOrNull(index)?:return null
        if(!round.completed||finder!=null&&players.none{it.id==finder&&it.id!=round.hider})return null
        return copy(results=results.mapIndexed{i,r->if(i==index)r.copy(finder=finder) else r})
    }
    // A skipped hunt is recorded but is not a completed search opportunity.
    val played:List<HuntResult> get()=results.filter{it.completed}
    val scored:List<HuntResult> get(){
        if(fixedHider!=null)return played
        val quota=players.minOf{p->played.count{it.hider==p.id}}
        val counts=mutableMapOf<String,Int>()
        return played.filter{round->
            val n=counts.getOrDefault(round.hider,0)
            counts[round.hider]=n+1
            n<quota
        }
    }
    val competitive:Boolean get()=scored.isNotEmpty()
    fun standings(final:Boolean=false):List<Standing> {
        val rounds=if(final&&competitive)scored else played
        return players.filter{it.id!=fixedHider}.map{p->
            val wins=rounds.filter{it.finder==p.id};Standing(p,wins.size,wins.minOfOrNull{it.millis})
        }.sortedWith(compareByDescending<Standing>{it.finds}.thenBy{it.best?:Long.MAX_VALUE}.thenBy{it.player.name.lowercase()})
    }
    fun place(rank:List<Standing>,index:Int):Int {
        val row=rank[index]
        return rank.indexOfFirst{it.finds==row.finds&&it.best==row.best}+1
    }
}
