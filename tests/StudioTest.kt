package air.podium.studio

import java.io.File
import java.nio.file.Files
import javax.sound.sampled.AudioSystem

fun main(){
    val dir=Files.createTempDirectory("studio").toFile()
    try {
        val clip=Clip(0,960,69,100)
        val track=Track("Keys",Voice.KEYS,listOf(clip),pan=-1.0,
            lane=listOf(Point(0,1.0),Point(960,.5)),chain=listOf(Insert(Effect.COMPRESSOR,.5)))
        val song=Song("Test",tracks=listOf(track))
        val store=Projects(dir)
        val id=store.create(song)
        check(store.load(id)==song)
        val copy=store.duplicate(id,"Copy")
        store.rename(copy,"New")
        check(store.load(copy).title=="New" && store.list().size==2)
        store.rename(id,"Edited")
        File(dir,"$id/song").writeText("incomplete")
        check(store.load(id)==song)
        val edited=song.copy(tracks=listOf(track.copy(clips=clip.split(480))))
        val history=History(song)
        history.edit(edited); history.undo(); check(history.song==song)
        history.redo(); check(history.song==edited)
        check(clip.copy(at=235).snap(240).at==240L)
        val mix=File(dir,"mix.wav")
        val tag=Signature(TAGLINE,48000,shortArrayOf(101,101,202,202))
        fun render(s:Song,signature:Signature?):ByteArray{
            renderWav(mix,Transport(s,48000),signature){a,b->check(a<=b)}
            return AudioSystem.getAudioInputStream(mix).use { it.readBytes() }
        }
        val plain=render(song,null)
        check(plain.size==24000*4 && plain.any { it.toInt()!=0 })
        check(plain.indices.all { it%4<2 || plain[it].toInt()==0 })
        check(render(edited,null).contentEquals(plain))
        val marked=render(song,tag)
        check(marked.contentEquals(byteArrayOf(101,0,101,0,-54,0,-54,0)+plain))
        check(render(song,null).contentEquals(plain))
        check(runCatching { renderWav(mix,Transport(song,48000),tag){_,_->error("cancel")} }.isFailure)
        check(AudioSystem.getAudioInputStream(mix).use { it.readBytes() }.contentEquals(plain))
        println("Project recovery, edit history, split continuity, pan, WAV, prefix isolation and cancellation passed")
    } finally {dir.deleteRecursively()}
}
