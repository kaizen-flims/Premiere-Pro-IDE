package com.music.bitchord.ui.screens

import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.*
import com.music.bitchord.ui.components.BottomTab
import com.music.bitchord.ui.components.GlassNavBar
import com.music.bitchord.ui.components.LocalAppBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.music.bitchord.ui.components.liquidGlass
import com.music.bitchord.ui.icons.BitChordIcons

private val inset = Modifier.padding(horizontal=16.dp)
private val colors = listOf(0xe53935,0xff8c28,0x00a882,0x2680ff,0x9359dd,0xffffff,0x000000,0x161619)
private fun hex(value:Int) = value.toString(16).padStart(6,'0').uppercase()

@Composable private fun Note(text:String) {
    Text(text,inset.padding(bottom=12.dp),style=MaterialTheme.typography.bodySmall,
        color=MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable private fun Pick(label:String, options:List<String>, index:Int, change:(Int)->Unit) {
    Text(label,inset.padding(vertical=8.dp),style=MaterialTheme.typography.titleSmall,
        color=MaterialTheme.colorScheme.onSurface)
    // Keep the full set visible on phones and when larger text is enabled.
    BoxWithConstraints(inset.fillMaxWidth().padding(bottom=12.dp)) {
        if (options.size==4 && maxWidth < 374.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                SegmentedControl(options.take(2),index,change)
                SegmentedControl(options.drop(2),index-2,{ change(it+2) })
            }
        } else SegmentedControl(options,index,change)
    }
}

@Composable private fun Level(title:String, value:Int, high:Int, suffix:String=" dp", low:Int=0,
                              step:Int=1, change:(Int)->Unit) {
    Column(inset.fillMaxWidth().padding(top=6.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(title,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,
                color=MaterialTheme.colorScheme.onSurface)
            Text("$value$suffix",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
        }
        Slider(value=value.toFloat(),onValueChange={change((it+.5f).toInt())},
            valueRange=low.toFloat()..high.toFloat(),steps=(high-low)/step-1,
            modifier=Modifier.semantics { contentDescription=title })
    }
}

@Composable private fun PaintPicker(label:String, value:Int, change:(Int)->Unit) {
    var draft by rememberSaveable(label) { mutableStateOf(hex(value)) }
    LaunchedEffect(value) { if (draft.toIntOrNull(16)!=value) draft=hex(value) }
    Column(inset.padding(bottom=14.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            colors.forEach { swatch ->
                Box(Modifier.size(42.dp).clickable { draft=hex(swatch); change(swatch) }
                    .semantics { contentDescription="$label #${hex(swatch)}" },contentAlignment=Alignment.Center) {
                    Box(Modifier.size(32.dp).border(if (swatch==value) 2.dp else .5.dp,
                        MaterialTheme.colorScheme.onSurface.copy(alpha=if(swatch==value) 1f else .35f),CircleShape)
                        .padding(3.dp).background(Color(swatch or 0xff000000.toInt()),CircleShape))
                }
            }
        }
        OutlinedTextField(value=draft,onValueChange={ raw ->
            val clean=raw.trim().removePrefix("#").uppercase()
            if(clean.length<=6 && clean.all { it in "0123456789ABCDEF" }) {
                draft=clean
                if(clean.length==6) change(clean.toInt(16))
            }
        },label={Text(label)},prefix={Text("#")},singleLine=true,isError=draft.length!=6,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Ascii),modifier=Modifier.fillMaxWidth())
    }
}

@Composable private fun LivePreview(state:GlassPreferences,controls:Boolean) {
    val backdrop=rememberLayerBackdrop()
    val scroll=rememberFloatingTabBarScrollConnection()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs=remember { listOf(BottomTab("Home",BitChordIcons.Home),BottomTab("Explore",BitChordIcons.TabExplore),
        BottomTab("Radio",BitChordIcons.TabRadio),BottomTab("Library",BitChordIcons.TabLibrary),
        BottomTab("Search",BitChordIcons.TabSearch)) }
    Box(Modifier.padding(horizontal=12.dp,vertical=8.dp).fillMaxWidth().height(126.dp)
        .clip(RoundedCornerShape(20.dp)),contentAlignment=Alignment.Center) {
        Canvas(Modifier.matchParentSize().layerBackdrop(backdrop)) {
            drawRect(Brush.linearGradient(listOf(Color(0xff14254a),Color(0xff6653c1),Color(0xffff8152))))
            drawCircle(Color(0xffffbd77),size.height*.52f,Offset(size.width*.78f,size.height*.24f))
            drawCircle(Color(0xff73cdff),size.height*.44f,Offset(size.width*.19f,size.height*.88f))
            for(i in 1..9) drawLine(Color.White.copy(alpha=.48f),
                Offset(size.width*.095f*i,0f),Offset(size.width*.095f*i-48f,size.height),4f)
        }
        CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
            if(controls) {
                val shape=RoundedCornerShape(percent=state.surfaces.radius)
                Text("Encore ’26",Modifier.clip(shape).liquidGlass(shape).padding(horizontal=22.dp,vertical=15.dp),
                    style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurface)
            } else if(state.layout!=DockLayout.Classic) {
                GlassNavBar(tabs,tab,{tab=it},scroll,null,false,false,{},{},{},{},preview=true)
            } else {
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(vertical=8.dp),
                    horizontalArrangement=Arrangement.SpaceEvenly) {
                    tabs.forEachIndexed { i,item ->
                        IconButton(onClick={tab=i}) { Icon(item.icon,item.label,
                            tint=(if(i==tab) state.accent else state.icons)?.let { Color(it or 0xff000000.toInt()) }
                                ?: com.music.bitchord.ui.components.glassContentColor()) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GlassEditor(enabled:Boolean, supported:Boolean, economy:Boolean, reduced:Boolean) {
    val state by AppSettings.glassOptions.collectAsStateWithLifecycle()
    var pane by rememberSaveable { mutableIntStateOf(0) }
    val original=remember { GlassPreferences() }
    fun save(next:GlassPreferences) = AppSettings.setGlassOptions(next)
    val api33=Build.VERSION.SDK_INT>=33
    val classic=state.layout==DockLayout.Classic
    Column(Modifier.fillMaxWidth().padding(vertical=10.dp)) {
        val pages=listOf("Dock","Lens","Controls","Motion")
        SegmentedControl(pages,pane,{pane=it},inset.fillMaxWidth())
        if(pane==3) {
            Spacer(Modifier.height(14.dp))
            SettingsSubRow("Slide between pages",state.slides,{save(state.copy(slides=it))})
            if(state.slides) Level("Slide duration",state.slideMs,600," ms",180,20) {save(state.copy(slideMs=it))}
            Note("Tabs slide in dock order. Opening a page and going back move in opposite directions. Reduce animation overrides these transitions.")
        } else if(!enabled || !supported) {
            Spacer(Modifier.height(12.dp))
            Note(if(supported) "Turn on Liquid Glass to adjust the dock, lens and controls." else "Liquid Glass requires Android 12 or later.")
        } else {
            LivePreview(state,pane==2)
            when {
                reduced -> Note("Reduce dynamic blur is on. Glass uses solid surfaces until you turn it off.")
                economy -> Note("Performance mode uses a lighter frost and suspends refraction.")
                !api33 -> Note("This device supports blur. Refraction requires Android 13 or later.")
                pane==2 -> Note("Styles the mini player, artwork controls and Encore. Lightweight buttons use the tint and edge highlight.")
                !classic -> Note("Tap the preview tabs to try the selection lens.")
            }
            if(pane==0) {
                Pick("Dock style",DockLayout.entries.map{it.name},state.layout.ordinal) {save(state.copy(layout=DockLayout.entries[it]))}
                if(!classic) {
                    Pick("Position",listOf("Bottom","Top"),if(state.top) 1 else 0){save(state.copy(top=it==1))}
                    SettingsSubRow("Glow",state.glow,{save(state.copy(glow=it))})
                    if (state.glow) {
                        SettingsSubRow("Custom glow colour",state.glowColor!=null,{
                            save(state.copy(glowColor=if(it) (state.accent ?: 0xe53935) else null))
                        })
                        state.glowColor?.let { PaintPicker("Glow colour",it){n->save(state.copy(glowColor=n))} }
                    }
                    SettingsSubRow("Custom selected icon",state.accent!=null,{save(state.copy(accent=if(it) 0xe53935 else null))})
                    state.accent?.let { PaintPicker("Selected icon colour",it){n->save(state.copy(accent=n))} }
                    SettingsSubRow("Custom inactive icons",state.icons!=null,{save(state.copy(icons=if(it) 0x969ca3 else null))})
                    state.icons?.let { PaintPicker("Inactive icon colour",it){n->save(state.copy(icons=n))} }
                }
            }
            if(classic && pane<2) Note("Classic uses the original simple navigation bar. Choose a floating style to edit the glass.")
            if(pane==1 && !classic) {
                Spacer(Modifier.height(8.dp))
                SettingsSubRow("Selection lens",state.lensEnabled,{save(state.copy(lensEnabled=it))})
            }
            val lens=pane==1
            if((!classic || pane==2) && (!lens || state.lensEnabled)) {
                val o=when(pane){0->state.bar;1->state.lens;else->state.surfaces}
                fun edit(next:GlassOptics)=save(when(pane){0->state.copy(bar=next);1->state.copy(lens=next);else->state.copy(surfaces=next)})
                if(!lens) Pick("Material",GlassFinish.entries.map{it.name},o.finish.ordinal){edit(o.copy(finish=GlassFinish.entries[it]))}
                Level("Corner radius",o.radius,50,"%"){edit(o.copy(radius=it))}
                Level(if(lens) "Selection opacity" else "Tint opacity",o.tint,100,"%"){edit(o.copy(tint=it))}
                val canBend=api33 && !economy && !reduced && (if(lens) state.bar.finish.bends else o.finish.bends)
                if(o.finish.blurs && !reduced && !economy && (!lens || canBend))
                    Level("Blur radius",o.blur,if(lens)24 else 32){edit(o.copy(blur=it))}
                if(canBend) {
                    val limit=if(lens)32 else 48
                    Level("Refraction height",o.height,limit){edit(o.copy(height=it))}
                    Level("Refraction amount",o.amount,limit){edit(o.copy(amount=it))}
                    SettingsSubRow("Colour separation",o.spectrum,{edit(o.copy(spectrum=it))},subtitle="Chromatic aberration at the edges")
                    SettingsSubRow("Depth effect",o.depth,{edit(o.copy(depth=it))})
                    if(lens) {
                        SettingsSubRow("Refract tab icons",state.bendIcons,{save(state.copy(bendIcons=it))})
                        SettingsSubRow("Refract the dock",state.bendBar,{save(state.copy(bendBar=it))})
                    }
                } else if(lens && !economy && !reduced && api33) Note("Choose Liquid or Clear for the dock to enable refraction.")
                if(!lens && o.finish!=GlassFinish.Solid) SettingsSubRow("Vibrancy",o.vibrancy,{edit(o.copy(vibrancy=it))})
                SettingsSubRow("Edge highlight",o.highlight,{edit(o.copy(highlight=it))})
                SettingsSubRow("Shadow",o.shadow,{edit(o.copy(shadow=it))})
            }
        }
        TextButton(onClick={
            save(when(pane) {
                0 -> state.copy(layout=original.layout,top=false,bar=original.bar,accent=original.accent,icons=null,glow=false,glowColor=null)
                1 -> state.copy(lens=original.lens,lensEnabled=true,bendIcons=true,bendBar=true)
                2 -> state.copy(surfaces=original.surfaces)
                else -> state.copy(slides=true,slideMs=original.slideMs)
            })
        },modifier=inset) { Text("Reset "+pages[pane]) }
    }
}
