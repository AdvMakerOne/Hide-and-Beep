package com.advmakerone.hideandbeep

import android.Manifest
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import android.media.AudioTrack
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val Mint=Color(0xFF65E3C0)
private val Bg=Color(0xFF101318)
private val Panel=Color(0xFF1C222B)
class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        volumeControlStream=android.media.AudioManager.STREAM_MUSIC
        val prefs=Settings(this)
        setContent {
            MaterialTheme(colorScheme=darkColorScheme(primary=Mint,background=Bg,surface=Panel,onPrimary=Color(0xFF10241E))){
                var c by remember{mutableStateOf(prefs.load())}
                val s by GameService.state.collectAsState()
                var roster by remember{mutableStateOf(Roster(this).load())}
                var player by rememberSaveable{mutableStateOf(roster.firstOrNull() ?: "Player")}
                var rosterOpen by remember{mutableStateOf(false)}
                var newName by remember{mutableStateOf("")}
                var previewError by remember{mutableStateOf(false)}
                var scores by remember{mutableStateOf(Scores(this).load())}
                var board by remember{mutableStateOf(false)}
                var confirmEnd by remember{mutableStateOf(false)}
                var confirmClear by remember{mutableStateOf(false)}
                var lab by remember{mutableStateOf(false)}
                var dark by rememberSaveable{mutableStateOf(false)}
                var now by remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
                var preview by remember{mutableStateOf<AudioTrack?>(null)}
                fun update(v:Config){c=v.checked();prefs.save(c)}
                fun stopPreview(){preview?.let{runCatching{it.stop()};it.release()};preview=null}
                fun previewTone(){stopPreview();preview=runCatching{playTone(c)}.getOrNull();previewError=preview==null}
                DisposableEffect(Unit){onDispose{stopPreview()}}
                LaunchedEffect(preview){if(preview!=null){delay(c.burstMs().toLong()+150);stopPreview()}}
                LaunchedEffect(s.running){if(!s.running){dark=false;scores=Scores(this@MainActivity).load()} else{stopPreview();dark=c.screen==ScreenMode.DARK}}
                SideEffect{
                    if(s.running&&c.screen!=ScreenMode.SLEEP)window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val p=window.attributes;p.screenBrightness=if(dark)0.03f else -1f;window.attributes=p
                }
                LaunchedEffect(s.running){while(s.running){now=SystemClock.elapsedRealtime();delay(100)}}
                BackHandler(lab||dark||board){lab=false;dark=false;board=false}
                Surface(Modifier.fillMaxSize(),color=if(dark)Color.Black else Bg){
                    if(dark){Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        val elapsed=if(s.paused)s.pausedAt-s.started else now-s.started
                        Text(if(s.paused)"PAUSED" else if(s.hiding)"GET READY" else s.player,color=Color(0xFF829E94),fontSize=20.sp)
                        Text(if(s.hiding)formatTime((if(s.paused)s.remaining else s.next-now).coerceAtLeast(0)) else formatTime(elapsed.coerceAtLeast(0)),color=Color(0xFF829E94),fontSize=44.sp)
                        Spacer(Modifier.height(32.dp))
                        OutlinedButton(onClick={GameService.action(this@MainActivity,GameService.FOUND)},enabled=!s.hiding&&!s.paused,modifier=Modifier.size(180.dp),shape=RoundedCornerShape(90.dp),colors=ButtonDefaults.outlinedButtonColors(contentColor=Color(0xFF83B5A4))){Text("FOUND IT!",fontSize=22.sp)}
                        TextButton(onClick={dark=false}){Text("Game controls",color=Color(0xFF829E94))}
                    }}
                    else Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal=22.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                            Text(if(board)"Scoreboard" else if(lab)"Sound Lab" else "Hide & Beep",fontSize=26.sp,fontWeight=FontWeight.Bold)
                            TextButton(onClick={stopPreview();if(board)board=false else lab=!lab},enabled=!s.running){Text(if(lab||board)"Done" else "Settings")}
                        }
                        if(board){
                            if(scores.isEmpty())Text("No completed hunts yet.")
                            scores.groupBy{it.player}.entries.sortedBy{it.value.minOf{r->r.millis}}.forEachIndexed{i,e->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text("${i+1}. ${e.key}",fontWeight=FontWeight.Bold);Text("Best: ${formatTime(e.value.minOf{it.millis})} · Hunts: ${e.value.size}");Text("Total: ${formatTime(e.value.sumOf{it.millis})}");Text("Average: ${formatTime(e.value.sumOf{it.millis}/e.value.size)}")}}}
                            TextButton(onClick={confirmClear=true}){Text("Clear scores")}
                            if(confirmClear)AlertDialog(onDismissRequest={confirmClear=false},title={Text("Clear scores?")},text={Text("This removes all saved hunt times.")},confirmButton={TextButton(onClick={Scores(this@MainActivity).clear();scores=emptyList();confirmClear=false}){Text("Clear")}},dismissButton={TextButton(onClick={confirmClear=false}){Text("Cancel")}})
                        }else if(lab){
                            Text("Tune your clues",color=Mint)
                            if(previewError)Text("Unable to preview sound. Check audio output.",color=Color(0xFFFFBA85))
                            Card(colors=CardDefaults.cardColors(containerColor=Panel)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                                Choice("Sound",Tone.entries.map{it.name.lowercase().replaceFirstChar(Char::uppercase)},c.tone.ordinal){update(c.copy(tone=Tone.entries[it]))}
                                Range("Pitch",c.hz,200,8000,100,"Hz"){update(c.copy(hz=it))}
                                Range("Beeps",c.count,1,10,1,""){update(c.copy(count=it))}
                                Range("Beep length",c.duration,100,3000,100,"ms"){update(c.copy(duration=it))}
                                Range("Gap",c.gap,100,2000,50,"ms"){update(c.copy(gap=it))}
                                Range("Volume",c.volume,0,100,5,"%"){update(c.copy(volume=it))}
                                Choice("Cadence",listOf("Constant","More frequent","Less frequent"),c.cadence.ordinal){update(c.copy(cadence=Cadence.entries[it]))}
                                Row(verticalAlignment=Alignment.CenterVertically){Text("Randomize timing ±15%",Modifier.weight(1f));Switch(c.jitter,{update(c.copy(jitter=it))})}
                            }}
                            Button(onClick={if(preview==null)previewTone() else stopPreview()},modifier=Modifier.fillMaxWidth().height(54.dp)){Text(if(preview==null)"Test sound" else "Stop preview")}
                            TextButton(onClick={stopPreview();update(Config(interval=c.interval,delay=c.delay,screen=c.screen))}){Text("Reset sound defaults")}
                        }else{
                            val remain=if(!s.running)c.interval*1000L else if(s.paused)s.remaining else (s.next-now).coerceAtLeast(0)
                            val secs=(remain+999)/1000
                            val maxTime=if(s.hiding)c.delay else c.interval
                            Box(Modifier.fillMaxWidth().height(228.dp),contentAlignment=Alignment.Center){
                                CircularProgressIndicator(progress={if(!s.running||!s.hiding)1f else (remain/(maxTime.coerceAtLeast(1)*1000f)).coerceIn(0f,1f)},modifier=Modifier.size(215.dp),color=Mint,trackColor=Panel,strokeWidth=5.dp)
                                Column(horizontalAlignment=Alignment.CenterHorizontally){
                                    Text(if(s.hiding)"HIDING TIME" else if(s.running)"SEARCH TIME" else "CLUE INTERVAL",color=Color(0xFF9AA8B5),fontSize=12.sp,letterSpacing=2.sp)
                                    Text(if(s.running&&!s.hiding)formatTime((if(s.paused)s.pausedAt-s.started else now-s.started).coerceAtLeast(0)) else "%02d:%02d".format(secs/60,secs%60),fontSize=48.sp,fontWeight=FontWeight.Light)
                                    Text(if(s.paused)"Paused" else if(s.running)"Clues: ${s.clues}" else "Ready to play",color=Mint)
                                }
                            }
                            if(!s.running){
                                s.result?.let{Text("Found in ${formatTime(it)}",color=Mint,fontSize=24.sp,fontWeight=FontWeight.Bold)}
                                s.error?.let{Text(it,color=Color(0xFFFFBA85))}
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    OutlinedTextField(value=player,onValueChange={player=it.take(40)},label={Text("Player or team")},singleLine=true,modifier=Modifier.weight(1f))
                                    TextButton(onClick={rosterOpen=true}){Text("Players")}
                                }
                                if(rosterOpen)AlertDialog(onDismissRequest={rosterOpen=false},title={Text("Players & teams")},text={
                                    Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){
                                        roster.forEach{name->Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={player=name;rosterOpen=false},modifier=Modifier.weight(1f)){Text(name)};TextButton(onClick={roster=roster-name;Roster(this@MainActivity).save(roster)}){Text("Remove")}}}
                                        OutlinedTextField(value=newName,onValueChange={newName=it.take(40)},label={Text("New name")},singleLine=true)
                                        TextButton(onClick={val name=newName.trim();if(name.isNotEmpty()&&name !in roster){roster=roster+name;Roster(this@MainActivity).save(roster);player=name;newName=""}}){Text("Add")}
                                    }
                                },confirmButton={TextButton(onClick={rosterOpen=false}){Text("Done")}})
                                TextButton(onClick={scores=Scores(this@MainActivity).load();board=true}){Text("Scoreboard")}
                                Card(colors=CardDefaults.cardColors(containerColor=Panel)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                    Range("Time between clues",c.interval,5,300,5,"sec"){update(c.copy(interval=it))}
                                    Range("Hiding delay",c.delay,0,300,5,"sec"){update(c.copy(delay=it))}
                                    Choice("Screen",listOf("Allow screen off","Awake","Dim & awake"),c.screen.ordinal){update(c.copy(screen=ScreenMode.entries[it]))}
                                }}
                                if(previewError)Text("Unable to preview sound. Check audio output.",color=Color(0xFFFFBA85))
                                if(c.volume==0)Text("Sound volume is zero.",color=Color(0xFFFFBA85))
                                if(c.burstMs()>=c.interval*1000)Text("Long sound pattern extends the clue interval.",color=Color(0xFFFFBA85))
                                OutlinedButton(onClick={if(preview==null)previewTone() else stopPreview()},modifier=Modifier.fillMaxWidth()){Text(if(preview==null)"Test sound" else "Stop preview")}
                                Button(onClick={
                                    stopPreview()
                                    if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),1)
                                    val name=player.trim().ifBlank{"Player"}
                                    if(name !in roster){roster=roster+name;Roster(this@MainActivity).save(roster)}
                                    GameService.action(this@MainActivity,GameService.START,name)
                                },enabled=c.volume>0,modifier=Modifier.fillMaxWidth().height(60.dp),shape=RoundedCornerShape(20.dp)){Text("Start game",fontSize=18.sp)}
                            }else{
                                Button(onClick={GameService.action(this@MainActivity,GameService.FOUND)},enabled=!s.hiding&&!s.paused,modifier=Modifier.fillMaxWidth().height(72.dp)){Text("FOUND IT!",fontSize=22.sp)}
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                    OutlinedButton(onClick={GameService.action(this@MainActivity,GameService.PAUSE)},modifier=Modifier.weight(1f)){Text(if(s.paused)"Resume" else "Pause")}
                                    OutlinedButton(onClick={GameService.action(this@MainActivity,GameService.NOW)},enabled=!s.paused&&!s.hiding,modifier=Modifier.weight(1f)){Text("Beep now")}
                                }
                                if(c.screen!=ScreenMode.SLEEP)TextButton(onClick={dark=true},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Dark screen")}
                                Button(onClick={confirmEnd=true},modifier=Modifier.fillMaxWidth().height(60.dp)){Text("End game")}
                                if(confirmEnd)AlertDialog(onDismissRequest={confirmEnd=false},title={Text("End this hunt?")},text={Text("This hunt will not be scored.")},confirmButton={TextButton(onClick={confirmEnd=false;GameService.action(this@MainActivity,GameService.STOP)}){Text("End hunt")}},dismissButton={TextButton(onClick={confirmEnd=false}){Text("Keep playing")}})
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun Range(label:String,value:Int,min:Int,max:Int,step:Int,unit:String,onChange:(Int)->Unit){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label);Text("$value $unit",color=Mint)}
    Slider(value=value.toFloat(),onValueChange={onChange((min+((it-min)/step).roundToInt()*step).coerceIn(min,max))},valueRange=min.toFloat()..max.toFloat())
}
@Composable private fun Choice(label:String,options:List<String>,selected:Int,onChange:(Int)->Unit){
    var expanded by remember{mutableStateOf(false)}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
        Text(label)
        Box{TextButton(onClick={expanded=true}){Text(options[selected]+"  ▾")}
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){options.forEachIndexed{i,v->DropdownMenuItem(text={Text(v)},onClick={expanded=false;onChange(i)})}}
        }
    }
}

private fun formatTime(ms:Long):String {val seconds=ms/1000;return "%02d:%02d.%01d".format(seconds/60,seconds%60,(ms%1000)/100)}
