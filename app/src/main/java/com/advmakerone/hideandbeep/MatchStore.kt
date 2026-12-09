package com.advmakerone.hideandbeep

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

private fun JSONArray.objects()=(0 until length()).map{getJSONObject(it)}
private fun Player.json()=JSONObject().put("id",id).put("name",name).put("avatar",avatar).put("photo",photo?:JSONObject.NULL)
private fun JSONObject.player()=Player(getString("id"),getString("name"),optInt("avatar"),if(isNull("photo"))null else getString("photo"))
private fun HuntResult.json()=JSONObject().put("hider",hider).put("finder",finder?:JSONObject.NULL).put("millis",millis).put("completed",completed)
private fun Match.json()=JSONObject().put("id",id).put("players",JSONArray(players.map{it.json()})).put("turns",turns)
    .put("fixed",fixedHider?:JSONObject.NULL).put("first",first).put("results",JSONArray(results.map{it.json()})).put("pending",awaitingNext).put("manual",manual).put("chosen",chosenHider?:JSONObject.NULL).put("roundLimit",roundLimit?:JSONObject.NULL).put("finished",finished)
private fun JSONObject.match()=Match(getString("id"),getJSONArray("players").objects().map{it.player()},getInt("turns"),
    if(isNull("fixed"))null else getString("fixed"),optInt("first"),getJSONArray("results").objects().map{
        HuntResult(it.getString("hider"),if(it.isNull("finder"))null else it.getString("finder"),it.getLong("millis"),it.optBoolean("completed",!it.isNull("finder")))
    },optBoolean("pending"),optBoolean("manual"),if(isNull("chosen"))null else getString("chosen"),if(isNull("roundLimit"))null else getInt("roundLimit"),optBoolean("finished"))
class MatchStore(context:Context){
    private val p=context.getSharedPreferences("matches_v2",Context.MODE_PRIVATE)
    private val legacy=Roster(context)
    fun players():List<Player>{
        if(p.contains("players"))return runCatching{JSONArray(p.getString("players","[]")!!).objects().map{it.player()}}.getOrDefault(emptyList())
        val names=legacy.load().filter{it.isNotBlank()&&it!="Player"}.distinct().take(12)
        return names.mapIndexed{i,n->Player(name=n,avatar=i)}.also{savePlayers(it)}
    }
    fun savePlayers(list:List<Player>){check(p.edit().putString("players",JSONArray(list.map{it.json()}).toString()).commit())}
    fun active():Match?=runCatching{p.getString("active",null)?.let{JSONObject(it).match()}}.getOrNull()
    fun history():List<Match> = runCatching{JSONArray(p.getString("history","[]")!!).objects().map{it.match()}}.getOrDefault(emptyList())
    fun save(m:Match){
        val edit=p.edit().putString("active",m.json().toString())
        if(m.complete){val all=(listOf(m)+history().filter{it.id!=m.id}).take(100);edit.putString("history",JSONArray(all.map{it.json()}).toString())}
        check(edit.commit())
    }
    fun record(token:String,finder:String?,ms:Long):Match? {val m=active()?.record(token,finder,ms)?:return null;save(m);return m}
    fun correctWinner(matchId:String,index:Int,finder:String?):Match? {
        val current=active()
        if(current?.id==matchId){
            val corrected=current.correctWinner(index,finder)?:return null
            save(corrected);return corrected
        }
        val all=history()
        val corrected=all.firstOrNull{it.id==matchId}?.correctWinner(index,finder)?:return null
        check(p.edit().putString("history",JSONArray(all.map{if(it.id==matchId)corrected.json() else it.json()}).toString()).commit())
        return corrected
    }
    fun clearActive(){check(p.edit().remove("active").commit())}
    fun turns()=p.getInt("turns",1).coerceIn(1,20)
    fun rounds()=p.getInt("rounds",3).coerceIn(1,100)
    fun saveRounds(rounds:Int){p.edit().putInt("rounds",rounds).apply()}
    fun fixed()=p.getString("fixed",null)
    fun manual()=p.getBoolean("manualHider",false)
    fun excluded():Set<String> = p.getStringSet("excluded",emptySet())?.toSet() ?: emptySet()
    fun saveExcluded(ids:Set<String>){p.edit().putStringSet("excluded",ids).apply()}
    fun saveSetup(turns:Int,fixed:String?,manual:Boolean=false){p.edit().putInt("turns",turns).putString("fixed",fixed).putBoolean("manualHider",manual).apply()}
}
