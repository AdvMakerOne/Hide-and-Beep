package com.advmakerone.hideandbeep

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.util.UUID
import kotlin.math.*

private val Mint=Color(0xFF72E8BB)
private val Ink=Color(0xFF101722)
private val Panel=Color(0xFF202B3C)
private val Muted=Color(0xFFB6C4D5)
private val Gold=Color(0xFFFFD16A)
private val StealthText=Color(0xFFD2D2D2)
private val StealthSecondary=Color(0xFFAAAAAA)
private val StealthOutline=Color(0xFF555555)
private val Palette=listOf(Color(0xFF395A8A),Color(0xFF67538E),Color(0xFF2A695D),Color(0xFF945348),Color(0xFF856331),Color(0xFF405E79))
private val Animals=listOf("🦖","🦊","🐯","🐻","🐼","🐸","🦁","🐙","🐱","🐶","🦉","🚀")
private val Shape=RoundedCornerShape(20.dp)

class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        volumeControlStream=AudioManager.STREAM_MUSIC
        setContent{
            MaterialTheme(colorScheme=darkColorScheme(primary=Mint,onPrimary=Color(0xFF102B22),background=Ink,surface=Panel,
                onSurface=Color.White,onSurfaceVariant=Muted,secondary=Gold)){
                CompositionLocalProvider(LocalContentColor provides Color.White){App()}
            }
        }
    }
    @Composable private fun App(){
        val store=remember{MatchStore(this)}
        val prefs=remember{Settings(this)}
        var players by remember{mutableStateOf(store.players())}
        var match by remember{mutableStateOf(store.active())}
        var config by remember{mutableStateOf(prefs.load())}
        var turns by remember{mutableIntStateOf(store.turns())}
        var rounds by remember{mutableIntStateOf(store.rounds())}
        var fixed by remember{mutableStateOf(store.fixed()?.takeIf{id->players.any{it.id==id}})}
        var manual by remember{mutableStateOf(store.manual())}
        var excluded by remember{mutableStateOf(store.excluded())}
        val participants=players.filter{it.id !in excluded || it.id==fixed}
        val hiderModes=listOf("Take turns","Choose each round","Same hider")
        var screen by rememberSaveable{mutableStateOf(if(match!=null)"match" else "home")}
        val state by GameService.state.collectAsState()
        var now by remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
        var preview by remember{mutableStateOf<AudioTrack?>(null)}
        var previewError by remember{mutableStateOf(false)}
        var editing by rememberSaveable{mutableStateOf<String?>(null)}
        var newId by rememberSaveable{mutableStateOf(UUID.randomUUID().toString())}
        var confirm by remember{mutableStateOf<String?>(null)}
        var menu by remember{mutableStateOf(false)}
        var selectedHistory by remember{mutableStateOf<Match?>(null)}
        var correctionIndex by rememberSaveable{mutableIntStateOf(0)}
        var correctionFromHistory by rememberSaveable{mutableStateOf(false)}
        var notice by remember{mutableStateOf<String?>(null)}
        val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
        fun update(c:Config){config=c.checked();prefs.save(config)}
        fun stopPreview(){preview?.let{runCatching{it.stop()};it.release()};preview=null}
        fun testSound(){if(preview!=null){stopPreview();return};preview=runCatching{playTone(config)}.getOrNull();previewError=preview==null}
        fun go(page:String){stopPreview();screen=page;notice=null}
        fun setRoster(list:List<Player>){players=list;store.savePlayers(list);if(fixed!=null&&list.none{it.id==fixed})fixed=null;excluded=excluded.intersect(list.map{it.id}.toSet());store.saveExcluded(excluded);store.saveSetup(turns,fixed,manual)}
        fun startMatch(){
            if(participants.size<2)return
            stopPreview()
            val m=Match(players=participants.toList(),turns=turns,fixedHider=fixed,first=0,manual=manual,roundLimit=if(manual||fixed!=null)rounds else null)
            store.save(m);match=m;screen="match";notice=null
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        fun endMatch(){if(state.running)GameService.action(this,GameService.STOP,state.roundToken);store.clearActive();match=null;screen="home";menu=false;confirm=null}
        fun finishMatch(){
            val current=store.active()?:match?:return
            val final=current.finish()
            store.save(final);match=final;screen="match";menu=false;confirm=null
            if(state.running)GameService.action(this,GameService.STOP,state.roundToken)
        }
        fun openCorrection(m:Match,fromHistory:Boolean=false){
            if(m.played.isEmpty()||state.running)return
            correctionIndex=m.results.indexOfLast{it.completed};correctionFromHistory=fromHistory
            go("correctWinner")
        }
        fun applyCorrection(m:Match,finder:String?){
            val updated=store.correctWinner(m.id,correctionIndex,finder)?:return
            if(match?.id==updated.id)match=updated
            if(correctionFromHistory){selectedHistory=updated;go("historyDetail")}else go("match")
        }
        fun act(a:String,finder:String?=null){match?.let{GameService.action(this,a,it.token,finder)}}
        DisposableEffect(Unit){onDispose{stopPreview()}}
        LaunchedEffect(preview){if(preview!=null){delay(config.burstMs()+200L);stopPreview()}}
        LaunchedEffect(state.running,state.error){
            match=store.active()
            if(state.running)screen="match"
            if(state.error!=null)notice=state.error
        }
        LaunchedEffect(state.running){while(state.running){now=SystemClock.elapsedRealtime();delay(100)}}
        val hunting=screen=="match"&&state.running
        val dim=hunting||screen=="stealthPreview"
        // Immersive mode is intentionally limited to active stealth hunts; ordinary pages remain edge-to-edge.
        DisposableEffect(dim){
            val controller=WindowCompat.getInsetsController(window,window.decorView)
            val previous=controller.systemBarsBehavior
            if(dim){
                controller.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
            onDispose{if(dim){controller.show(WindowInsetsCompat.Type.systemBars());controller.systemBarsBehavior=previous}}
        }
        SideEffect{
            if(hunting||screen=="stealthPreview")window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val w=window.attributes
            val brightness=if(dim)config.stealthBrightness/100f else -1f
            if(w.screenBrightness!=brightness){w.screenBrightness=brightness;window.attributes=w}
        }
        BackHandler(screen!="home"){
            when(screen){
                "match"->if(match?.complete==true)endMatch() else confirm="end"
                "edit"->go("players")
                "stealthPreview"->go("settings")
                "participation","fixedHider"->go("home")
                "advanced"->go("sound")
                "sound","timing"->go("settings")
                "historyDetail"->go("history")
                "correctWinner"->go(if(correctionFromHistory)"historyDetail" else "match")
                else->go("home")
            }
        }
        val background=if(dim)Brush.verticalGradient(listOf(Color.Black,Color.Black)) else Brush.verticalGradient(listOf(Color(0xFF182437),Ink))
        Box(Modifier.fillMaxSize().background(background)){
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=18.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                when(screen){
                    "home"->{
                        Header("Hide & Beep","Settings",{go("settings")})
                        Column(Modifier.fillMaxWidth().padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
                            RadarMark(Modifier.size(56.dp))
                            Text("Ready to hunt?",fontSize=27.sp,fontWeight=FontWeight.ExtraBold,color=Color.White,textAlign=TextAlign.Center)
                        }
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text("Players",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp,modifier=Modifier.weight(1f))
                            TextButton(onClick={go("participation")},enabled=players.isNotEmpty()){Text("Who plays?")}
                            TextButton(onClick={go("players")}){Text(if(players.isEmpty())"Add players" else "Edit players")}
                        }
                        if(participants.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth().clip(Shape).background(Panel),contentAlignment=Alignment.Center){Text("Add at least two players",color=Muted)}
                        else PlayerGrid(participants,Modifier.weight(1f),compact=true,onTap={p->editing=p.id;go("edit")})
                        Surface(shape=Shape,color=Panel){Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp)){
                            val hiderOptions=if(fixed!=null)hiderModes.dropLast(1)+("Same hider: "+players.firstOrNull{it.id==fixed}?.name.orEmpty()) else hiderModes
                            CompactChoice("Hider",hiderOptions,if(manual)1 else if(fixed!=null)2 else 0){mode->
                                if(mode==2){go("fixedHider")}else{manual=mode==1;fixed=null;store.saveSetup(turns,fixed,manual)}
                            }
                            val rotating=!manual&&fixed==null
                            NumberChoice(if(rotating)"Turns per player" else "Rounds",if(rotating)turns else rounds,if(rotating)20 else 100){n->
                                if(rotating){turns=n;store.saveSetup(turns,fixed,manual)}else{rounds=n;store.saveRounds(rounds)}
                            }
                            Text(if(participants.size>=2)"${if(rotating)participants.size*turns else rounds} total rounds" else "Select at least two players",fontSize=12.sp,color=Muted,maxLines=1,overflow=TextOverflow.Ellipsis)

                        }}
                        Primary("Start game",enabled=participants.size>=2,onClick={startMatch()})
                        TextButton(onClick={go("history")},modifier=Modifier.fillMaxWidth()){Text("Game history")}
                    }
                    "participation"->{
                        Header("Who's playing?","Done",{go("home")})
                        Text("Tap to include or sit out this game.",color=Muted,fontSize=13.sp)
                        PlayerGrid(players,Modifier.weight(1f),selectedIds=participants.map{it.id}.toSet(),onTap={p->
                            if(p.id!=fixed){excluded=if(p.id in excluded)excluded-p.id else excluded+p.id;store.saveExcluded(excluded)}
                        })
                        if(fixed!=null)Text("The dedicated hider is included automatically.",color=Muted,fontSize=12.sp)
                        Primary("Done"){go("home")}
                    }
                    "fixedHider"->{
                        Header("Who's hiding?","Cancel",{go("home")})
                        Text("This person hides every round and does not score.",color=Muted,fontSize=13.sp)
                        PlayerGrid(players,Modifier.weight(1f),onTap={p->fixed=p.id;manual=false;store.saveSetup(turns,fixed,manual);go("home")})
                    }
                    "players"->{
                        Header("Players","Done",{go("home")})
                        Text("Tap a player to edit",color=Muted,fontSize=13.sp)
                        if(players.isEmpty())Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("Who's playing?",fontSize=24.sp,color=Muted)}
                        else PlayerGrid(players,Modifier.weight(1f),onTap={p->editing=p.id;go("edit")})
                        Primary("Add player",enabled=players.size<12){newId=UUID.randomUUID().toString();editing=null;go("edit")}
                        if(players.size>=12)Text("12 players maximum",color=Muted,fontSize=12.sp)
                    }
                    "edit"->{
                        val original=players.firstOrNull{it.id==editing}
                        PlayerEditor(original,newId,onCancel={go("players")},onSave={p->
                            val list=if(original==null)players+p else players.map{if(it.id==p.id)p else it}
                            setRoster(list);go("players")
                        },onRemove=if(original==null)null else { {confirm="remove"} })
                    }
                    "settings"->{
                        Header("Settings","Done",{go("home")})
                        Surface(shape=Shape,color=Panel){Column(Modifier.padding(12.dp)){
                            SettingLink("Clue timing", "${config.interval}s start"){go("timing")}
                            HorizontalDivider(color=Color.White.copy(alpha=.08f))
                            SettingLink("Clue sound",if(config.tone==Tone.LOCATOR)"Locator pulse" else toneName(config.tone)){go("sound")}
                            HorizontalDivider(color=Color.White.copy(alpha=.08f))
                            PresetChoice("Hunt brightness",config.stealthBrightness,listOf(5,10,15,20,25,30),"%"){update(config.copy(stealthBrightness=it))}
                            SettingLink("Preview hunt screen","Try it"){go("stealthPreview")}
                        }}
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick={confirm="reset"},modifier=Modifier.fillMaxWidth()){Text("Restore defaults")}
                    }
                    "stealthPreview"->{
                        Text("Stealth preview",color=StealthText,fontSize=22.sp,fontWeight=FontWeight.Bold)
                        Text("Adjust brightness to read faces in a dark room.",color=StealthSecondary,fontSize=13.sp)
                        PlayerGrid(players.take(6).ifEmpty{listOf(Player(name="Example",avatar=0))},Modifier.weight(1f),dim=true)
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text("${config.stealthBrightness}%",color=StealthText)
                            Slider(config.stealthBrightness.toFloat(),{update(config.copy(stealthBrightness=it.roundToInt()))},modifier=Modifier.weight(1f),valueRange=5f..30f,steps=4,
                                colors=SliderDefaults.colors(thumbColor=StealthText,activeTrackColor=StealthSecondary,inactiveTrackColor=StealthOutline))
                        }
                        OutlinedButton(onClick={go("settings")},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.outlinedButtonColors(contentColor=StealthText),border=BorderStroke(1.dp,StealthOutline)){Text("Done")}
                    }
                    "timing"->{
                        Header("Clue timing","Done",{go("settings")})
                        Surface(shape=Shape,color=Panel){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                            PresetGrid("Starting interval",config.interval,listOf(10,15,20,30,45,60,90,120,180,300),"s"){update(config.copy(interval=it))}
                            HorizontalDivider(color=Color.White.copy(alpha=.08f))
                            PresetGrid("Start countdown",config.delay,listOf(0,10,15,20,30,45,60,120),"s"){update(config.copy(delay=it))}
                            HorizontalDivider(color=Color.White.copy(alpha=.08f))
                            CompactChoice("Beeps over time",listOf("Get faster","Stay the same","Get slower"),config.cadence.ordinal){
                                update(config.copy(cadence=Cadence.entries[it]))
                            }
                            if(config.cadence!=Cadence.STEADY){
                                CompactChoice("Change intensity",listOf("Gentle","Normal","Strong"),config.cadenceStrength.ordinal){
                                    update(config.copy(cadenceStrength=CadenceStrength.entries[it]))
                                }
                            }
                            Text("Cadence changes gradually as the hunt continues, scaled to the starting interval.",color=Muted,fontSize=12.sp)
                            Text("Starts at ${config.interval}s; about ${ClueTiming.nextMs(config,config.interval*8000L)/1000}s at full progression.",color=Mint,fontSize=13.sp)
                            if(config.cadence==Cadence.FASTER)Text("Minimum interval: 10s",color=Muted,fontSize=12.sp)
                            if(config.burstMs()+100L>ClueTiming.MIN_INTERVAL_MS)Text("Long clue patterns may extend the minimum interval.",color=Gold,fontSize=12.sp)
                        }}
                        Spacer(Modifier.weight(1f))
                    }
                    "sound"->{
                        Header("Clue sound","Done",{go("settings")})
                        Surface(shape=Shape,color=Panel){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                            CompactChoice("Sound",Tone.entries.map{toneName(it)},config.tone.ordinal){stopPreview();update(config.copy(tone=Tone.entries[it]))}
                            if(config.tone==Tone.LOCATOR){
                                Text("Easy to locate",fontSize=14.sp,color=Muted)
                                Slider(config.difficulty.toFloat(),{stopPreview();update(config.copy(difficulty=it.roundToInt()))},valueRange=0f..100f,steps=3)
                                Text("Hard to locate",fontSize=14.sp,color=Muted,modifier=Modifier.align(Alignment.End))
                            }
                            PresetGrid("Clue volume",config.volume,listOf(0,25,50,60,70,80,90,100),"%"){stopPreview();update(config.copy(volume=it))}
                            Text("Clue volume also depends on your phone’s media volume.",fontSize=12.sp,color=Muted)
                        }}
                        if(previewError)Text("Sound could not play. Check audio output.",color=Gold)
                        Primary(if(preview==null)"Test sound" else "Stop sound",enabled=config.volume>0){testSound()}
                        TextButton(onClick={go("advanced")},modifier=Modifier.fillMaxWidth()){Text("Advanced sound tuning")}
                        Spacer(Modifier.weight(1f))
                        Text("Test at a comfortable distance before hiding.",fontSize=12.sp,color=Muted)
                    }
                    "advanced"->{
                        Header("Sound Lab","Done",{go("sound")})
                        Surface(shape=Shape,color=Panel){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
                            if(config.tone==Tone.SINE||config.tone==Tone.PULSE)PresetChoice("Pitch",config.hz,listOf(500,700,1000,1500,1700,2000,2500,3000,4000,6000)," Hz"){stopPreview();update(config.copy(hz=it))}
                            PresetChoice("Pulses",config.count,listOf(1,2,3,4,5),""){stopPreview();update(config.copy(count=it))}
                            PresetChoice("Length",config.duration,listOf(100,200,300,350,500,750,1000,1500,2000)," ms"){stopPreview();update(config.copy(duration=it))}
                            PresetChoice("Gap",config.gap,listOf(100,150,200,250,300,500,750,1000)," ms"){stopPreview();update(config.copy(gap=it))}
                            Text("Clue length: ${config.burstMs()/1000.0}s",fontSize=13.sp,color=Muted)
                        }}
                        if(config.burstMs()>=config.interval*1000)Text("Long clues extend the interval.",color=Gold,fontSize=13.sp)
                        Primary(if(preview==null)"Test sound" else "Stop sound",enabled=config.volume>0){testSound()}
                        Spacer(Modifier.weight(1f))
                    }
                    "match"->{
                        val m=match
                        if(m==null){Header("Hide & Beep","Home",{go("home")});Spacer(Modifier.weight(1f))}
                        else if(m.complete){
                            Header("Game complete!","Home",{endMatch()})
                            FinalResults(m,Modifier.weight(1f))
                            Primary("Play again"){store.clearActive();match=null;screen="home"}
                            TextButton(onClick={openCorrection(m)},enabled=m.played.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text("Change winner")}
                        }else if(m.awaitingNext){
                            val last=m.results.last();val winner=m.players.firstOrNull{it.id==last.finder}
                            Header("Round ${m.results.size} of ${m.total}","",{})
                            RoundProgress(m.results.size,m.total)
                            Column(Modifier.fillMaxWidth().weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                                if(winner!=null){Avatar(winner,70.dp);Text("${winner.name} found it!",fontSize=26.sp,fontWeight=FontWeight.ExtraBold,color=Mint,maxLines=1,overflow=TextOverflow.Ellipsis);Text("${clock(last.millis)}  •  +1 point",color=Gold,fontSize=18.sp)}
                                else Text(if(last.completed)"No winner" else "Round skipped",fontSize=25.sp,fontWeight=FontWeight.Bold)
                            }
                            Leaderboard(m.standings(),Modifier.weight(1.5f))
                            Primary("Next round"){val next=m.next();store.save(next);match=next;notice=null}
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                                TextButton(onClick={openCorrection(m)},enabled=m.played.isNotEmpty()){Text("Change winner")}
                                TextButton(onClick={confirm="end"}){Text("Finish game")}
                            }
                        }else if(m.needsHider){
                            Header("Round ${m.number} of ${m.total}","Finish",{confirm="end"})
                            RoundProgress(m.results.size,m.total)
                            Text("Who's hiding?",color=Color.White,fontSize=28.sp,fontWeight=FontWeight.ExtraBold,modifier=Modifier.align(Alignment.CenterHorizontally))
                            Text("Tap the hider's face.",color=Muted,modifier=Modifier.align(Alignment.CenterHorizontally))
                            PlayerGrid(m.players,Modifier.weight(1f),onTap={p->m.chooseHider(p.id)?.let{chosen->store.save(chosen);match=chosen;notice=null}})
                        }else if(state.running&&state.roundToken==m.token){
                            Row(Modifier.fillMaxWidth().heightIn(min=42.dp),verticalAlignment=Alignment.CenterVertically){
                                Text("Round ${m.number} of ${m.total}",fontWeight=FontWeight.Bold,color=if(dim)StealthSecondary else Color.White,modifier=Modifier.weight(1f))
                                Box{
                                    TextButton(onClick={menu=true},colors=ButtonDefaults.textButtonColors(contentColor=if(dim)StealthText else Mint)){Text("⋯",fontSize=22.sp)}
                                    DropdownMenu(menu,{menu=false},containerColor=if(dim)Color(0xFF101010) else Panel){
                                        DropdownMenuItem(text={Text(if(state.paused)"Resume" else "Pause",color=if(dim)StealthText else Color.White)},onClick={menu=false;act(GameService.PAUSE)})
                                        DropdownMenuItem(text={Text("Play clue now",color=if(dim)StealthText else Color.White)},enabled=!state.hiding&&!state.paused,onClick={menu=false;act(GameService.NOW)})
                                        DropdownMenuItem(text={Text("Restart round",color=if(dim)StealthText else Color.White)},onClick={menu=false;confirm="restart"})
                                        DropdownMenuItem(text={Text("Finish game",color=if(dim)StealthText else Color.White)},onClick={menu=false;confirm="end"})
                                    }
                                }
                            }
                            if(!dim)RoundProgress(m.results.size,m.total)
                            if(state.hiding){
                                Column(Modifier.weight(1f).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                                    Avatar(m.hider,if(dim)48.dp else 90.dp,dim)
                                    Text(if(state.paused)"Paused" else "Get ready!",fontSize=if(dim)20.sp else 27.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,color=if(dim)StealthText else Color.White)
                                    val ms=if(state.paused)state.remaining else (state.next-now).coerceAtLeast(0)
                                    Text(((ms+999)/1000).toString(),fontSize=if(dim)44.sp else 72.sp,fontWeight=FontWeight.ExtraBold,color=if(dim)StealthText else Mint)
                                    if(!dim)Text("The hunt is about to begin.",color=Muted)
                                }
                            }else{
                                Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
                                    if(!dim||state.paused)Text(if(state.paused)"Paused" else "Who found it?",fontSize=if(dim)18.sp else 26.sp,fontWeight=FontWeight.Bold,color=if(dim)StealthText else Color.White)
                                    Text(clock(state.elapsed(now)),fontSize=if(dim)28.sp else 35.sp,fontWeight=FontWeight.Medium,color=if(dim)StealthText else Mint)
                                    Text("Tap your face when found",color=if(dim)StealthSecondary else Muted,fontSize=14.sp)
                                }
                                PlayerGrid(m.finders,Modifier.weight(1f),dim=dim,enabled=!state.paused,onTap={p->act(GameService.FOUND,p.id)})
                                if(state.paused){
                                    if(dim)OutlinedButton(onClick={act(GameService.PAUSE)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),colors=ButtonDefaults.outlinedButtonColors(contentColor=StealthText),border=BorderStroke(1.dp,StealthOutline)){Text("Resume")}
                                    else Primary("Resume"){act(GameService.PAUSE)}
                                }else if(!dim)Text("Hiding: ${m.hider.name}",fontSize=12.sp,color=Muted,modifier=Modifier.align(Alignment.CenterHorizontally))
                            }
                        }else{
                            Header("Round ${m.number} of ${m.total}","Finish",{confirm="end"})
                            RoundProgress(m.results.size,m.total)
                            Column(Modifier.fillMaxWidth().weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                                Avatar(m.hider,104.dp)
                                Text("${m.hider.name} hides!",fontSize=30.sp,fontWeight=FontWeight.ExtraBold,color=Gold,textAlign=TextAlign.Center,maxLines=2,overflow=TextOverflow.Ellipsis)
                                Text("Everyone else searches.",color=Muted)
                            }
                            Text("Searchers",fontSize=16.sp,fontWeight=FontWeight.Bold,color=Color.White)
                            PlayerGrid(m.finders,Modifier.weight(1f),compact=true)
                            notice?.let{Text(it,color=Gold,fontSize=13.sp)}
                            val audio=getSystemService(AUDIO_SERVICE) as AudioManager
                            if(config.volume==0||audio.getStreamVolume(AudioManager.STREAM_MUSIC)==0)Text("Check media volume before hiding.",color=Gold,fontSize=13.sp)
                            Primary("I\u0027m Done Hiding!",enabled=config.volume>0){notice=null;act(GameService.START)}
                            TextButton(onClick={confirm="skip"},modifier=Modifier.fillMaxWidth()){Text("Skip round")}
                        }
                    }
                    "history"->{
                        Header("Game history","Done",{go("home")})
                        val history=remember(screen){store.history()}
                        var page by rememberSaveable{mutableIntStateOf(0)}
                        if(history.isEmpty())Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("Your completed games will appear here.",color=Muted,textAlign=TextAlign.Center)}
                        else{
                            history.drop(page*5).take(5).forEach{m->
                                val first=m.standings(final=true).first()
                                Surface(shape=Shape,color=Panel,modifier=Modifier.fillMaxWidth().weight(1f).clickable(role=Role.Button){selectedHistory=m;go("historyDetail")}){
                                    Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically){Avatar(first.player,42.dp);Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(if(!m.competitive)"Casual game" else if(first.finds==0)"Game complete" else "${first.player.name} • ${first.finds} finds",fontWeight=FontWeight.Bold);Text("${m.played.size} played · ${m.players.size} players",color=Muted,fontSize=12.sp)};Text("›",color=Mint)}
                                }
                            }
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){TextButton(onClick={page--},enabled=page>0){Text("Previous")};TextButton(onClick={page++},enabled=(page+1)*5<history.size){Text("Next")}}
                        }
                    }
                    "correctWinner"->{
                        val m=if(correctionFromHistory)selectedHistory else match
                        Header("Change winner","Cancel",{go(if(correctionFromHistory)"historyDetail" else "match")})
                        val indexes=m?.results?.indices?.filter{m.results[it].completed}.orEmpty()
                        if(m!=null&&indexes.isNotEmpty()){
                            val index=correctionIndex.takeIf{it in indexes}?:indexes.last()
                            val round=m.results[index]
                            CompactChoice("Round",indexes.map{"Round ${it+1}"},indexes.indexOf(index)){correctionIndex=indexes[it]}
                            Text("Who really found it?",fontSize=22.sp,fontWeight=FontWeight.Bold)
                            Text("Hider: ${m.players.firstOrNull{it.id==round.hider}?.name.orEmpty()}",color=Muted,fontSize=13.sp)
                            Text("Original time: ${clock(round.millis)} · one point will be reassigned.",color=Muted,fontSize=13.sp)
                            PlayerGrid(m.players.filter{it.id!=round.hider},Modifier.weight(1f),selectedIds=round.finder?.let{setOf(it)}?:emptySet(),onTap={player->correctionIndex=index;applyCorrection(m,player.id)},selectionLabels=false)
                            OutlinedButton(onClick={correctionIndex=index;applyCorrection(m,null)},modifier=Modifier.fillMaxWidth()){Text("No winner")}
                        }else{
                            Spacer(Modifier.weight(1f))
                            Text("No completed rounds to correct.",color=Muted)
                        }
                    }
                    "historyDetail"->{
                        Header("Game results","Back",{go("history")})
                        val m=selectedHistory
                        if(m!=null){FinalResults(m,Modifier.weight(1f));TextButton(onClick={openCorrection(m,true)},enabled=m.played.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text("Change winner")}}
                        else Primary("Back to history"){go("history")}
                    }
                }
            }
        }
        val request=confirm
        if(request!=null){
            val title=when(request){"remove"->"Remove player?";"skip"->"Skip this round?";"restart"->"Restart round?";"reset"->"Restore settings?";"discard"->"Discard game?";else->"Finish this game?"}
            AlertDialog(onDismissRequest={confirm=null},containerColor=if(dim)Color(0xFF101010) else Panel,titleContentColor=if(dim)StealthText else Color.White,textContentColor=if(dim)StealthSecondary else Muted,title={Text(title)},text={Text(when(request){"remove"->"Past games will keep this player's results.";"skip"->"No one gets a point.";"restart"->"This hunt will start over.";"reset"->"Sound and timing return to defaults.";"discard"->"This removes the current game without saving it.";else->"Completed rounds will be saved. An unfinished hunt will not count."})},
                confirmButton={TextButton(colors=ButtonDefaults.textButtonColors(contentColor=if(dim)StealthText else Mint),onClick={
                    confirm=null
                    when(request){
                        "remove"->{setRoster(players.filter{it.id!=editing});go("players")}
                        "reset"->{update(Config());go("settings")}
                        "restart"->act(GameService.STOP)
                        "skip"->{val m=match;if(m!=null&&!state.running){match=store.record(m.token,null,0)}}
                        "discard"->endMatch()
                        else->finishMatch()
                    }
                }){Text(if(request=="end")"Finish game" else "Confirm")}},dismissButton={Row{if(request=="end")TextButton(onClick={confirm="discard"},colors=ButtonDefaults.textButtonColors(contentColor=if(dim)StealthSecondary else Muted)){Text("Discard")};TextButton(onClick={confirm=null},colors=ButtonDefaults.textButtonColors(contentColor=if(dim)StealthText else Mint)){Text("Cancel")}}})
        }
    }
}
@Composable private fun Header(title:String,action:String,onAction:()->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
        Text(title,color=Color.White,fontSize=24.sp,fontWeight=FontWeight.ExtraBold,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
        if(action.isNotEmpty())TextButton(onClick=onAction){Text(action)}
    }
}
@Composable private fun Primary(label:String,enabled:Boolean=true,onClick:()->Unit){
    Button(onClick=onClick,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),shape=Shape){
        Text(label,fontSize=17.sp,fontWeight=FontWeight.Bold)
    }
}
@Composable private fun SettingLink(label:String,value:String,onClick:()->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=54.dp).clickable(role=Role.Button,onClick=onClick),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f));Text(value,color=Mint,fontSize=13.sp);Text("  ›",color=Muted,fontSize=20.sp)
    }
}
@Composable private fun CompactChoice(label:String,options:List<String>,selected:Int,onChange:(Int)->Unit){
    var open by remember{mutableStateOf(false)}
    Row(Modifier.fillMaxWidth().heightIn(min=44.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),fontSize=14.sp)
        Box{TextButton(onClick={open=true}){Text((options.getOrNull(selected)?:"Choose")+" ▾",fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)}
            DropdownMenu(open,{open=false}){options.forEachIndexed{i,x->DropdownMenuItem(text={Text(x)},onClick={open=false;onChange(i)})}}
        }
    }
}
@Composable private fun PresetChoice(label:String,value:Int,options:List<Int>,unit:String,onChange:(Int)->Unit){
    val values=(options+value).distinct().sorted()
    CompactChoice(label,values.map{"$it$unit"},values.indexOf(value)){onChange(values[it])}
}
@Composable private fun PresetGrid(label:String,value:Int,options:List<Int>,unit:String,onChange:(Int)->Unit){
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(2.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(label,Modifier.weight(1f),fontSize=14.sp,fontWeight=FontWeight.Medium)
            Text(if(value==0&&unit=="s")"Off" else "$value$unit",color=Mint,fontWeight=FontWeight.Bold,fontSize=14.sp)
        }
        options.chunked(4).forEach{group->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                group.forEach{n->
                    val selected=n==value
                    val tile=Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                        .background(if(selected)Mint else Ink).clickable(role=Role.Button){onChange(n)}
                    Box(tile,contentAlignment=Alignment.Center){
                        Text(if(n==0&&unit=="s")"Off" else "$n$unit",fontWeight=FontWeight.Bold,fontSize=13.sp,
                            color=if(selected)Color(0xFF102B22) else Color.White,maxLines=1)
                    }
                }
                repeat(4-group.size){Spacer(Modifier.weight(1f))}
            }
        }
    }
}
@Composable private fun RadarMark(modifier:Modifier){
    Canvas(modifier){val r=size.minDimension/2;val c=center
        for(f in listOf(.33f,.64f,.94f))drawCircle(Mint.copy(alpha=.35f),r*f,c,style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        drawArc(Mint.copy(alpha=.15f),-90f,72f,true,Offset(c.x-r*.94f,c.y-r*.94f),androidx.compose.ui.geometry.Size(r*1.88f,r*1.88f))
        drawLine(Mint,c,Offset(c.x+r*.67f,c.y-r*.67f),3.dp.toPx())
        drawCircle(Mint,r*.075f,c);drawCircle(Gold,r*.07f,Offset(c.x+r*.45f,c.y+r*.30f))
    }
}
@Composable private fun Avatar(p:Player,diameter:Dp,dim:Boolean=false){
    val context=LocalContext.current
    val photo=remember(p.photo){p.photo?.let{BitmapFactory.decodeFile(File(context.filesDir,it).path)}}
    val base=Modifier.size(diameter).clip(CircleShape)
    val frame=if(dim)base.background(Color.Black).border(1.dp,StealthOutline,CircleShape) else base.background(Palette[Math.floorMod(p.avatar,Palette.size)])
    Box(frame,contentAlignment=Alignment.Center){
        if(photo!=null)Image(photo.asImageBitmap(),contentDescription=null,modifier=Modifier.fillMaxSize().alpha(if(dim).85f else 1f),contentScale=ContentScale.Crop)
        else Text(Animals[Math.floorMod(p.avatar,Animals.size)],fontSize=(diameter.value*.53f).sp,modifier=Modifier.alpha(if(dim).85f else 1f))
    }
}
@Composable private fun PlayerGrid(players:List<Player>,modifier:Modifier=Modifier,compact:Boolean=false,dim:Boolean=false,enabled:Boolean=true,selectedIds:Set<String>?=null,selectionLabels:Boolean=true,onTap:((Player)->Unit)?=null){
    BoxWithConstraints(modifier.fillMaxWidth()){
        val cols=when{players.size<=1->1;players.size<=4->2;players.size<=9->3;else->4}
        val rows=((players.size+cols-1)/cols).coerceAtLeast(1)
        val diameter=min(if(dim)66f else if(compact)54f else 88f,min((maxWidth.value/cols-18f),(maxHeight.value/rows-33f))).coerceAtLeast(28f).dp
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(6.dp)){
            players.chunked(cols).forEach{group->
                Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    group.forEach{p->
                        val selected=selectedIds==null||p.id in selectedIds
                        val tile=Modifier.weight(1f).fillMaxHeight().clip(Shape).background(if(dim)Color(0xFF080808) else Panel)
                            .then(if(dim)Modifier.border(1.dp,StealthOutline,Shape) else if(selectedIds!=null&&selected)Modifier.border(1.dp,Mint,Shape) else Modifier)
                        val interaction=remember{MutableInteractionSource()}
                        val target=if(onTap==null)tile else if(dim)tile.clickable(interactionSource=interaction,indication=null,enabled=enabled,role=Role.Button){onTap(p)} else tile.clickable(enabled=enabled,role=Role.Button){onTap(p)}
                        Column(target,horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                            Box(Modifier.alpha(if(selected)1f else .38f)){Avatar(p,diameter,dim)}
                            Text(p.name,color=if(dim)StealthText else if(selected)Color.White else Muted,fontSize=if(compact||players.size>6)12.sp else 16.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(horizontal=4.dp,vertical=2.dp))
                            if(selectedIds!=null&&selectionLabels)Text(if(selected)"Playing" else "Sitting out",color=if(selected)Mint else Muted,fontSize=11.sp)
                        }
                    }
                    repeat(cols-group.size){Spacer(Modifier.weight(1f))}
                }
            }
        }
    }
}
@Composable private fun RoundProgress(done:Int,total:Int){
    LinearProgressIndicator(progress={done.toFloat()/total.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),color=Mint,trackColor=Panel)
}
@Composable private fun NumberChoice(label:String,value:Int,max:Int,onChange:(Int)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),fontSize=14.sp)
        OutlinedButton(onClick={onChange(value-1)},enabled=value>1,modifier=Modifier.size(44.dp),contentPadding=PaddingValues(0.dp)){Text("−",fontSize=20.sp)}
        Text(value.toString(),color=Mint,fontSize=20.sp,fontWeight=FontWeight.Bold,modifier=Modifier.width(42.dp),textAlign=TextAlign.Center)
        OutlinedButton(onClick={onChange(value+1)},enabled=value<max,modifier=Modifier.size(44.dp),contentPadding=PaddingValues(0.dp)){Text("+",fontSize=20.sp)}
    }
}
@Composable private fun FinalResults(m:Match,modifier:Modifier){
    val rank=m.standings(final=true)
    val top=rank.first()
    val tied=rank.count{it.finds==top.finds&&it.best==top.best}>1
    val showPodium=m.competitive&&top.finds>0
    Column(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(when{!showPodium->"Good game!";tied->"It's a tie!";else->"${top.player.name} wins!"},color=Gold,fontSize=26.sp,fontWeight=FontWeight.ExtraBold,modifier=Modifier.align(Alignment.CenterHorizontally),maxLines=1,overflow=TextOverflow.Ellipsis)
        Text("${m.played.size} rounds played"+if(m.competitive&&m.scored.size<m.played.size)" • ${m.scored.size} scored" else "",color=Muted,fontSize=13.sp,modifier=Modifier.align(Alignment.CenterHorizontally))
        if(!m.competitive)Text(if(m.played.isEmpty())"No completed rounds" else "Casual results · no balanced hiding rotation",color=Muted,fontSize=12.sp,modifier=Modifier.align(Alignment.CenterHorizontally))
        if(showPodium){
            Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.Bottom){
                val order=if(rank.size>=3)listOf(1,0,2) else rank.indices.toList()
                order.forEach{i->
                    val x=rank[i];val place=m.place(rank,i);val color=when(place){1->Gold;2->Color(0xFFB5C4D9);else->Color(0xFFCC9874)}
                    Column(Modifier.weight(1f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Bottom){
                        Avatar(x.player,if(place==1)54.dp else 42.dp)
                        Text(x.player.name,color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text("${x.finds} pts",color=color,fontSize=12.sp)
                        Box(Modifier.fillMaxWidth().height(if(place==1)40.dp else if(place==2)30.dp else 22.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha=.18f)),contentAlignment=Alignment.Center){Text("#$place",color=color,fontWeight=FontWeight.Bold)}
                    }
                }
            }
        }
        Text(if(m.competitive)"Final standings" else "Finds by player",fontWeight=FontWeight.Bold,color=Color.White,fontSize=15.sp)
        Leaderboard(rank,Modifier.weight(if(showPodium)2f else 1f),showPlaces=showPodium)
    }
}
@Composable private fun Leaderboard(rank:List<Standing>,modifier:Modifier,showPlaces:Boolean=true){
    BoxWithConstraints(modifier.fillMaxWidth()){
        val columns=if(rank.size>6)2 else 1
        val rows=((rank.size+columns-1)/columns).coerceAtLeast(1)
        val avatar=(maxHeight.value/rows-10).coerceIn(20f,36f).dp
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(4.dp)){
            rank.chunked(columns).forEachIndexed{row,group->Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                group.forEachIndexed{col,x->
                    Row(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Panel).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        if(showPlaces)Text((rank.indexOfFirst{it.finds==x.finds&&it.best==x.best}+1).toString(),color=Muted,fontSize=12.sp);Avatar(x.player,avatar)
                        Column(Modifier.weight(1f)){Text(x.player.name,color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis);x.best?.let{if(avatar>=28.dp)Text(clock(it),fontSize=10.sp,color=Muted,maxLines=1)}}
                        Text("${x.finds}",color=Mint,fontSize=17.sp,fontWeight=FontWeight.Bold)
                    }
                }
                repeat(columns-group.size){Spacer(Modifier.weight(1f))}
            }}
        }
    }
}
@Composable private fun ColumnScope.PlayerEditor(original:Player?,newId:String,onCancel:()->Unit,onSave:(Player)->Unit,onRemove:(()->Unit)?){
    val context=LocalContext.current
    val id=original?.id?:newId
    var name by rememberSaveable(id){mutableStateOf(original?.name?:"")}
    var avatar by rememberSaveable(id){mutableIntStateOf(original?.avatar?:0)}
    var photo by rememberSaveable(id){mutableStateOf(original?.photo)}
    var source by remember{mutableStateOf<Bitmap?>(null)}
    var error by remember{mutableStateOf<String?>(null)}
    var cameraPath by rememberSaveable{mutableStateOf<String?>(null)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->
        if(uri!=null){source=runCatching{decodePhoto(context,uri)}.getOrNull();if(source==null)error="Could not open this photo."}
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){ok->
        val file=cameraPath?.let{File(it)}
        if(ok&&file!=null){source=runCatching{decodePhoto(context,Uri.fromFile(file))}.getOrNull();if(source==null)error="Could not open camera photo."}
        file?.delete();cameraPath=null
    }
    val bitmap=source
    if(bitmap!=null){
        Header("Fit your photo","Cancel",{source=null})
        Text("Pinch to zoom · drag to move",color=Muted,fontSize=13.sp)
        CropEditor(bitmap,Modifier.weight(1f),onSave={cropped->
            val path="avatars/${UUID.randomUUID()}.jpg"
            try{val file=File(context.filesDir,path);file.parentFile?.mkdirs();file.outputStream().use{check(cropped.compress(Bitmap.CompressFormat.JPEG,93,it))};photo=path;source=null;error=null}
            catch(e:Exception){error="Could not save photo."}
        })
        error?.let{Text(it,color=Gold)}
    }else{
        Header(if(original==null)"New player" else "Edit player","Cancel",onCancel)
        OutlinedTextField(name,{name=it.take(30)},label={Text("Name")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().weight(.75f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
            Avatar(Player(id,name,avatar,photo),76.dp)
            Column(Modifier.padding(start=8.dp)){
                TextButton(onClick={picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))}){Text("Choose photo")}
                TextButton(onClick={
                    try{val dir=File(context.cacheDir,"camera").apply{mkdirs()};val file=File.createTempFile("avatar",".jpg",dir);cameraPath=file.path;camera.launch(FileProvider.getUriForFile(context,context.packageName+".files",file))}
                    catch(e:Exception){error="Camera unavailable."}
                }){Text("Take photo")}
            }
        }
        Text("Or choose an avatar",fontSize=13.sp,color=Muted)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Animals.chunked(4).forEachIndexed{r,group->Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                group.forEachIndexed{c,emoji->val index=r*4+c
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(if(photo==null&&avatar==index)Palette[index%Palette.size] else Panel)
                        .clickable(role=Role.Button){avatar=index;photo=null},contentAlignment=Alignment.Center){Text(emoji,fontSize=25.sp)}
                }
            }}
        }
        error?.let{Text(it,color=Gold,fontSize=12.sp)}
        Primary("Save player",enabled=name.isNotBlank()){onSave(Player(id,name.trim(),avatar,photo))}
        if(onRemove!=null)TextButton(onClick=onRemove,modifier=Modifier.fillMaxWidth()){Text("Remove player",color=Gold)}
    }
}
private fun decodePhoto(context:Context,uri:Uri):Bitmap{
    if(Build.VERSION.SDK_INT>=28){
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)){decoder,info,_->
            val ratio=(max(info.size.width,info.size.height)/1600f).coerceAtLeast(1f)
            decoder.setTargetSize((info.size.width/ratio).roundToInt().coerceAtLeast(1),(info.size.height/ratio).roundToInt().coerceAtLeast(1))
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,bounds)}
    var sample=1;while(max(bounds.outWidth,bounds.outHeight)/sample>1600)sample*=2
    return requireNotNull(context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})})
}
@Composable private fun ColumnScope.CropEditor(bitmap:Bitmap,modifier:Modifier,onSave:(Bitmap)->Unit){
    var zoom by remember(bitmap){mutableFloatStateOf(1f)}
    var centerX by remember(bitmap){mutableFloatStateOf(bitmap.width/2f)}
    var centerY by remember(bitmap){mutableFloatStateOf(bitmap.height/2f)}
    val base=min(bitmap.width,bitmap.height).toFloat()
    fun side()=(base/zoom).roundToInt().coerceAtLeast(1)
    fun clamp(){val half=side()/2f;centerX=centerX.coerceIn(half,bitmap.width-half);centerY=centerY.coerceIn(half,bitmap.height-half)}
    fun left()=(centerX-side()/2f).roundToInt().coerceIn(0,bitmap.width-side())
    fun top()=(centerY-side()/2f).roundToInt().coerceIn(0,bitmap.height-side())
    val image=remember(bitmap){bitmap.asImageBitmap()}
    BoxWithConstraints(modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        val diameter=min(maxWidth.value,maxHeight.value).coerceAtLeast(1f).dp
        Canvas(Modifier.size(diameter).clip(CircleShape).background(Panel).pointerInput(bitmap){
            detectTransformGestures{_,pan,scale,_->
                zoom=(zoom*scale).coerceIn(1f,6f)
                centerX-=pan.x*side()/size.width.coerceAtLeast(1)
                centerY-=pan.y*side()/size.height.coerceAtLeast(1);clamp()
            }
        }){
            drawImage(image,srcOffset=IntOffset(left(),top()),srcSize=IntSize(side(),side()),dstSize=IntSize(size.width.roundToInt().coerceAtLeast(1),size.height.roundToInt().coerceAtLeast(1)))
        }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Zoom",fontSize=13.sp);Slider(zoom,{zoom=it;clamp()},modifier=Modifier.weight(1f),valueRange=1f..6f)}
    Primary("Use photo"){val square=Bitmap.createBitmap(bitmap,left(),top(),side(),side());onSave(Bitmap.createScaledBitmap(square,384,384,true))}
}

private fun toneName(t:Tone)=when(t){Tone.LOCATOR->"Locator pulse";Tone.SINE->"Classic beep";Tone.CHIRP->"Chirp";Tone.PULSE->"Electronic pulse";Tone.NOISE->"Noise"}
private fun clock(ms:Long):String{val sec=ms/1000;return "%02d:%02d.%01d".format(sec/60,sec%60,(ms%1000)/100)}
