package air.podium.studio

import java.io.*
import kotlin.math.*

const val TAGLINE="This song is created with PodiumAir Studio."
const val PPQ=960
enum class Voice { SINE, KEYS, BASS, KICK, SNARE, HAT, SAMPLE }
data class Point(val tick:Long,val gain:Double)
data class Clip(val at:Long,val length:Long,val key:Int=60,val velocity:Int=96,
    val offset:Long=0,val gain:Double=1.0,val fadeIn:Long=0,val fadeOut:Long=0,
    val sample:String="",val loop:Boolean=false,val muted:Boolean=false) {
    init {
        require(at>=0 && length>0 && offset>=0 && key in 0..127 && velocity in 0..127)
        require(gain.isFinite() && fadeIn>=0 && fadeOut>=0)
    }
    fun split(tick:Long):List<Clip>{
        val n=tick-at
        require(n in 1 until length)
        return listOf(copy(length=n,fadeOut=0),copy(at=tick,offset=offset+n,length=length-n,fadeIn=0))
    }
    fun snap(grid:Long):Clip {
        require(grid>0)
        return copy(at=((at+grid/2)/grid)*grid)
    }
}
enum class Effect { LOWPASS, DELAY, COMPRESSOR, LIMITER }
data class Insert(val kind:Effect,val amount:Double)
data class Track(val name:String,val voice:Voice,val clips:List<Clip> = emptyList(),
    val gain:Double=0.7,val pan:Double=0.0,val mute:Boolean=false,val solo:Boolean=false,
    val lane:List<Point> = emptyList(), val chain:List<Insert> = emptyList()) {
    init {
        require(pan in -1.0..1.0 && gain.isFinite())
        require(lane.zipWithNext().all { it.first.tick<it.second.tick })
    }
    fun volume(t:Double):Double {
        if(lane.isEmpty()) return gain
        val i=lane.indexOfFirst { it.tick>=t }
        if(i<=0) return gain*(if(i<0) lane.last() else lane.first()).gain
        val a=lane[i-1]
        val b=lane[i]
        return gain*(a.gain+(b.gain-a.gain)*(t-a.tick)/(b.tick-a.tick))
    }
}
data class Song(val title:String,val tempo:Int=120,val beats:Int=4,val unit:Int=4,
    val master:Double=0.8,val tracks:List<Track> = emptyList()){
    init { require(tempo>0 && beats>0 && unit in listOf(1,2,4,8,16) && master.isFinite()) }
    val bar get()=PPQ*4L*beats/unit
}
class History(initial:Song) {
    private val past=ArrayDeque<Song>()
    private val future=ArrayDeque<Song>()
    var song=initial
        private set
    fun edit(next:Song){
        if(next==song) return
        past.addLast(song)
        if(past.size>200) past.removeFirst()
        future.clear()
        song=next
    }
    fun undo(){ if(past.isNotEmpty()){ future.addLast(song); song=past.removeLast() } }
    fun redo(){ if(future.isNotEmpty()){ past.addLast(song); song=future.removeLast() } }
}

private class Processor(val fx:Insert,rate:Int) {
    val mix=fx.amount.coerceIn(0.0,1.0)
    var last=0.0
    val delay=if(fx.kind==Effect.DELAY) DoubleArray(rate/4) else null
    var pos=0
    fun apply(x:Double):Double=when(fx.kind) {
        Effect.LOWPASS -> { last+=(x-last)*(1.0-.985*mix); last }
        Effect.DELAY -> {
            val line=delay!!
            val wet=line[pos]
            line[pos]=x+wet*.35
            pos=(pos+1)%line.size
            x+wet*mix
        }
        Effect.COMPRESSOR -> sign(x)*(min(abs(x),.35)+max(abs(x)-.35,0.0)/(1+mix*7))
        Effect.LIMITER -> x.coerceIn(-1+mix*.8,1-mix*.8)
    }
}
data class Sample(val rate:Int,val mono:FloatArray)
class Transport(val song:Song,val rate:Int,private val samples:Map<String,Sample> = emptyMap()) {
    private val perTick=rate*60.0/(song.tempo*PPQ)
    private val tracks=song.tracks.filter { !it.mute && (it.solo || song.tracks.none { t->t.solo }) }
    private val processors=tracks.map { it.chain.map { fx->Processor(fx,rate) } }
    private val pans=tracks.map { (it.pan+1)*PI/4 }
    val peaks=DoubleArray(tracks.size)
    var overload=false
        private set
    var frame=0L
        private set
    val end=ceil((song.tracks.maxOfOrNull { t-> t.clips.maxOfOrNull { it.at+it.length } ?: 0L } ?: 0L)*perTick).toLong()+
        if(tracks.any { it.chain.any { fx->fx.kind==Effect.DELAY } }) rate*3L else 0L
    init {
        require(rate in 8000..192000)
        tracks.filter { it.voice==Voice.SAMPLE }.forEach { track->
            track.clips.filterNot { it.muted }.forEach { require(!samples[it.sample]?.mono.isNullOrEmptyAudio()) { "Missing audio: ${it.sample}" } }
        }
    }
    private fun FloatArray?.isNullOrEmptyAudio()=this==null || isEmpty()
    private fun sound(voice:Voice,c:Clip,tick:Double):Double {
        val local=tick-c.at
        if(c.muted || local<0 || local>=c.length) return 0.0
        val t=(local+c.offset)*perTick/rate
        val phase=2*PI*440*2.0.pow((c.key-69)/12.0)*t
        val wave=when(voice){
            Voice.SINE -> sin(phase)
            Voice.KEYS -> (sin(phase)+.3*sin(2*phase)+.1*sin(3*phase))*exp(-2*t)
            Voice.BASS -> tanh(1.9*sin(phase))*.8
            Voice.KICK -> sin(2*PI*(48*t+2*(1-exp(-55*t))))*exp(-11*t)
            Voice.SNARE, Voice.HAT -> {
                val noise=(((t*rate).toLong()*2654435761L xor ((t*rate).toLong()*1234567L shr 4)) and 65535)/32768.0-1
                if(voice==Voice.HAT) noise*exp(-45*t) else (noise+.4*sin(2*PI*185*t))*exp(-16*t)
            }
            Voice.SAMPLE -> {
                val s=samples.getValue(c.sample)
                val x=t*s.rate
                val j=x.toLong()
                if(j>=s.mono.size && !c.loop) return 0.0
                val i=(j%s.mono.size).toInt()
                val k=if(c.loop) (i+1)%s.mono.size else min(i+1,s.mono.lastIndex)
                s.mono[i]+(s.mono[k]-s.mono[i])*(x-j)
            }
        }
        val attack=if(c.fadeIn==0L) 1.0 else min(1.0,local/c.fadeIn)
        val release=if(c.fadeOut==0L) 1.0 else min(1.0,(c.length-local)/c.fadeOut)
        return wave*c.gain*c.velocity/127*attack*release
    }
    fun read(stereo:ShortArray):Int {
        val n=min(stereo.size/2L,end-frame).toInt()
        peaks.fill(0.0)
        for(i in 0 until n) {
            val tick=frame/perTick
            var l=0.0
            var r=0.0
            for(j in tracks.indices) {
                val track=tracks[j]
                var v=track.clips.sumOf { sound(track.voice,it,tick) }
                for(fx in processors[j]) v=fx.apply(v)
                v*=track.volume(tick)
                peaks[j]=max(peaks[j],abs(v))
                l+=v*cos(pans[j])
                r+=v*sin(pans[j])
            }
            l*=song.master
            r*=song.master
            if(max(abs(l),abs(r))>1) overload=true
            stereo[2*i]=(l.coerceIn(-1.0,1.0)*32767).roundToInt().toShort()
            stereo[2*i+1]=(r.coerceIn(-1.0,1.0)*32767).roundToInt().toShort()
            frame++
        }
        return n
    }
}

class Signature(val text:String,val rate:Int,val stereo:ShortArray){
    init { require(text==TAGLINE && stereo.isNotEmpty() && stereo.size%2==0) }
}
fun renderWav(target:File,engine:Transport,signature:Signature?,progress:(Long,Long)->Unit) {
    require(engine.frame==0L && engine.end>0 && (signature==null || signature.rate==engine.rate))
    val bytes=engine.end*4+(signature?.stereo?.size ?: 0)*2L
    require(bytes<=0xffffffffL-36)
    val partial=File.createTempFile("mix",".tmp",target.absoluteFile.parentFile)
    try {
        DataOutputStream(partial.outputStream().buffered()).use { out->
            fun word(x:Int)=out.writeShort(java.lang.Short.reverseBytes(x.toShort()).toInt())
            fun int(x:Int)=out.writeInt(Integer.reverseBytes(x))
            out.writeBytes("RIFF"); int((bytes+36).toInt()); out.writeBytes("WAVEfmt ")
            int(16); word(1); word(2); int(engine.rate); int(engine.rate*4); word(4); word(16)
            out.writeBytes("data"); int(bytes.toInt())
            signature?.stereo?.forEach { word(it.toInt()) }
            val buffer=ShortArray(4096)
            while(engine.frame<engine.end) {
                val count=engine.read(buffer)
                for(i in 0 until count*2) word(buffer[i].toInt())
                progress(engine.frame,engine.end)
            }
        }
        check(partial.renameTo(target)) { "Cannot finalize export" }
    } finally { partial.delete() }
}
