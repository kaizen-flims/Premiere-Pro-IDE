package air.podium.studio

import java.io.*
import java.util.UUID
import java.nio.file.*

private const val VERSION=1
private fun DataInputStream.sizeChecked()=readInt().also { require(it in 0..1000000) }
private fun readSong(file:File):Song=DataInputStream(file.inputStream().buffered()).use { d ->
    with(d) {
        require(readUTF()=="PodiumAir Studio")
        val version=readInt()
        if(version>VERSION) throw UnsupportedOperationException("Requires newer Studio")
        require(version==VERSION)
        val song=Song(readUTF(),readInt(),readInt(),readInt(),readDouble(),List(sizeChecked()){
            val name=readUTF()
            val voice=Voice.valueOf(readUTF())
            val gain=readDouble()
            val pan=readDouble()
            val mute=readBoolean()
            val solo=readBoolean()
            val points=List(sizeChecked()){ Point(readLong(),readDouble()) }
            val fx=List(sizeChecked()){ Insert(Effect.valueOf(readUTF()),readDouble()) }
            val clips=List(sizeChecked()){
                Clip(readLong(),readLong(),readInt(),readInt(),readLong(),readDouble(),readLong(),
                    readLong(),readUTF(),readBoolean(),readBoolean())
            }
            Track(name,voice,clips,gain,pan,mute,solo,points,fx)
        })
        require(readUTF()=="END" && read()==-1)
        song
    }
}

class Projects(private val root:File) {
    init { check(root.isDirectory || root.mkdirs()) }
    fun list()=root.listFiles().orEmpty().filter { it.isDirectory && File(it,"song").exists() }
        .mapNotNull { runCatching { UUID.fromString(it.name) }.getOrNull() }
    fun create(song:Song)=UUID.randomUUID().also { save(it,song) }
    fun duplicate(id:UUID,title:String)=create(load(id).copy(title=title))
    fun rename(id:UUID,title:String)=save(id,load(id).copy(title=title))
    fun load(id:UUID):Song {
        val dir=File(root,id.toString())
        return try { readSong(File(dir,"song")) }
        catch(e:UnsupportedOperationException){ throw e }
        catch(e:Exception){ readSong(File(dir,"previous")) }
    }
    @Synchronized fun save(id:UUID,song:Song){
        val dir=File(root,id.toString())
        check(dir.isDirectory || dir.mkdirs())
        val live=File(dir,"song")
        val next=File(dir,"writing")
        FileOutputStream(next).use { stream ->
            with(DataOutputStream(stream.buffered())){
                writeUTF("PodiumAir Studio"); writeInt(VERSION)
                writeUTF(song.title); writeInt(song.tempo); writeInt(song.beats)
                writeInt(song.unit); writeDouble(song.master); writeInt(song.tracks.size)
                for(t in song.tracks) {
                    writeUTF(t.name); writeUTF(t.voice.name); writeDouble(t.gain); writeDouble(t.pan)
                    writeBoolean(t.mute); writeBoolean(t.solo)
                    writeInt(t.lane.size)
                    t.lane.forEach { writeLong(it.tick); writeDouble(it.gain) }
                    writeInt(t.chain.size)
                    t.chain.forEach { writeUTF(it.kind.name); writeDouble(it.amount) }
                    writeInt(t.clips.size)
                    for(c in t.clips){
                        writeLong(c.at); writeLong(c.length); writeInt(c.key); writeInt(c.velocity)
                        writeLong(c.offset); writeDouble(c.gain); writeLong(c.fadeIn); writeLong(c.fadeOut)
                        writeUTF(c.sample); writeBoolean(c.loop); writeBoolean(c.muted)
                    }
                }
                writeUTF("END"); flush(); stream.fd.sync()
            }
        }
        check(readSong(next)==song)
        if(live.exists()){
            val valid=try { readSong(live); true }
                catch(e:UnsupportedOperationException){ throw e }
                catch(e:Exception){ false }
            if(valid) {
                val backup=File(dir,"backup-writing")
                live.copyTo(backup,overwrite=true)
                Files.move(backup.toPath(),File(dir,"previous").toPath(),StandardCopyOption.ATOMIC_MOVE)
            }
        }
        Files.move(next.toPath(),live.toPath(),StandardCopyOption.ATOMIC_MOVE)
    }
}
