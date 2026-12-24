package com.cleansweep.whatsapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WhatsAppScannerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun mediaRoot(): File =
        File(tmp.root, WhatsAppStorage.MEDIA_RELATIVE).apply { mkdirs() }

    private fun file(relativeToRoot: String, size: Int): File {
        val f = File(tmp.root, relativeToRoot)
        f.parentFile?.mkdirs()
        f.writeBytes(ByteArray(size))
        return f
    }

    @Test
    fun `classifies root sent and private, and rejects anything outside`() {
        val media = mediaRoot()
        val base = WhatsAppStorage.MEDIA_RELATIVE

        val root = file("$base/WhatsApp Video/VID-1.mp4", 10)
        val sent = file("$base/WhatsApp Video/Sent/VID-2.mp4", 10)
        val priv = file("$base/WhatsApp Video/Private/VID-3.mp4", 10)

        assertEquals(MediaFolder.VIDEO to Section.ROOT, WhatsAppStorage.classify(media, root))
        assertEquals(MediaFolder.VIDEO to Section.SENT, WhatsAppStorage.classify(media, sent))
        assertEquals(MediaFolder.VIDEO to Section.PRIVATE, WhatsAppStorage.classify(media, priv))

        val elsewhere = file("Download/holiday.jpg", 10)
        assertNull(WhatsAppStorage.classify(media, elsewhere))
    }

    @Test
    fun `totals add up to the bytes on disk and split by section`() {
        val media = mediaRoot()
        val base = WhatsAppStorage.MEDIA_RELATIVE

        file("$base/WhatsApp Video/VID-1.mp4", 100)
        file("$base/WhatsApp Video/Sent/VID-2.mp4", 200)
        file("$base/WhatsApp Video/Private/VID-3.mp4", 300)
        file("$base/WhatsApp Video/.nomedia", 7)

        val scanner = WhatsAppScanner(media)
        val video = scanner.total(MediaFolder.VIDEO)

        assertEquals(607L, video.bytes)
        assertEquals(4, video.files)
        assertEquals(3, video.mediaFiles)
        assertEquals(107L, video.bytesIn(Section.ROOT))
        assertEquals(200L, video.bytesIn(Section.SENT))
        assertEquals(300L, video.bytesIn(Section.PRIVATE))

        val images = scanner.total(MediaFolder.IMAGES)
        assertEquals(0L, images.bytes)
        assertEquals(0, images.files)
    }

    @Test
    fun `a placeholder-only folder has no reviewable media but keeps honest totals`() {
        val media = mediaRoot()
        val base = WhatsAppStorage.MEDIA_RELATIVE
        file("$base/WhatsApp Audio/.nomedia", 0)
        file("$base/WhatsApp Audio/nested/.nomedia", 0)

        val audio = WhatsAppScanner(media).total(MediaFolder.AUDIO)

        assertEquals(2, audio.files)
        assertEquals(0, audio.mediaFiles)
        assertEquals(0L, audio.bytes)
    }

    @Test
    fun `voice notes nested one directory per chat are flattened`() {
        val media = mediaRoot()
        val base = WhatsAppStorage.MEDIA_RELATIVE

        file("$base/WhatsApp Voice Notes/abc123/00001.opus", 50)
        file("$base/WhatsApp Voice Notes/def456/00002.opus", 70)

        val voice = WhatsAppScanner(media).total(MediaFolder.VOICE_NOTES)

        assertEquals(120L, voice.bytes)
        assertEquals(2, voice.files)
        assertEquals(120L, voice.bytesIn(Section.ROOT))
        assertEquals(0L, voice.bytesIn(Section.SENT))
    }

    @Test
    fun `other sums unknown directories and root files, known folders stay apart`() {
        val media = mediaRoot()
        val base = WhatsAppStorage.MEDIA_RELATIVE

        file("$base/WhatsApp Video/VID-1.mp4", 100)
        file("$base/AI Media/generated.bin", 400)
        file("$base/AI Media/deep/more.bin", 30)
        file("$base/.Links/thumb.bin", 50)
        file("$base/loose.bin", 10)

        val scanner = WhatsAppScanner(media)
        val other = scanner.total(MediaFolder.OTHER)

        assertEquals(440L, other.bytes)
        assertEquals(3, other.files)
        assertEquals(listOf("AI Media" to 430L), other.detail)
        assertEquals(100L, scanner.total(MediaFolder.VIDEO).bytes)

        val ai = File(media, "AI Media/generated.bin")
        assertNull(WhatsAppStorage.classify(media, ai))
    }

    @Test
    fun `other is display only and cannot open a deck`() {
        val media = mediaRoot()
        file("${WhatsAppStorage.MEDIA_RELATIVE}/AI Media/generated.bin", 10)

        val scanner = WhatsAppScanner(media)

        assertFalse(MediaFolder.OTHER.isReviewable)
        assertFalse(MediaFolder.OTHER.isCache)
        assertFalse(scanner.exists(MediaFolder.OTHER))
        assertEquals(emptyList<MediaFile>(), scanner.files(MediaFolder.OTHER))
    }

    @Test
    fun `other detail is capped and the remainder is aggregated`() {
        val media = mediaRoot()
        val base = WhatsAppStorage.MEDIA_RELATIVE
        repeat(12) { index ->
            file("$base/Unknown $index/file.bin", index + 1)
        }

        val other = WhatsAppScanner(media).total(MediaFolder.OTHER)

        assertEquals(11, other.detail.size) // 10 rows + one aggregate
        assertEquals("2 more", other.detail.last().first)
        assertEquals(1L + 2L, other.detail.last().second)
        assertEquals(78L, other.bytes) // 1..12
    }
}
