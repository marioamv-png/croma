package com.croma.tv

import com.croma.tv.data.LocalMediaRepository
import com.croma.tv.data.OnlineSubtitleRepository
import com.croma.tv.model.NetworkProtocol
import com.croma.tv.model.NetworkServer
import com.croma.tv.model.PlaybackProgress
import com.croma.tv.model.VideoItem
import com.croma.tv.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CromaUnitTest {

    @Test
    fun formatTime_formatsMinutesAndHoursCorrectly() {
        assertEquals("00:00", FormatUtils.formatTime(0L))
        assertEquals("01:05", FormatUtils.formatTime(65_000L))
        assertEquals("1:01:05", FormatUtils.formatTime(3_665_000L))
    }

    @Test
    fun formatDelay_formatsSignedMilliseconds() {
        assertEquals("0 ms", FormatUtils.formatSignedDelayMs(0L))
        assertEquals("+150 ms", FormatUtils.formatSignedDelayMs(150L))
        assertEquals("-250 ms", FormatUtils.formatSignedDelayMs(-250L))
    }

    @Test
    fun networkServer_buildsSmbAndFtpUrisCorrectly() {
        val smb = NetworkServer(
            id = "1",
            name = "NAS",
            protocol = NetworkProtocol.SMB,
            host = "192.168.1.20",
            sharePath = "Movies",
            username = "mario",
            password = "secret"
        )
        assertEquals("smb://mario:secret@192.168.1.20/Movies", smb.buildUri())

        val ftpCustomPort = NetworkServer(
            id = "2",
            name = "FTP",
            protocol = NetworkProtocol.FTP,
            host = "10.0.0.5",
            port = 2121
        )
        assertEquals("ftp://10.0.0.5:2121/", ftpCustomPort.buildUri())
    }

    @Test
    fun mediaExtensions_detectVlcVideoAndSubtitleFormats() {
        assertTrue(LocalMediaRepository.isVideoFileName("Movie.2026.2160p.HEVC.mkv"))
        assertTrue(LocalMediaRepository.isVideoFileName("capture.m2ts"))
        assertTrue(LocalMediaRepository.isVideoFileName("classic.avi"))
        assertFalse(LocalMediaRepository.isVideoFileName("readme.txt"))

        assertTrue(LocalMediaRepository.isSubtitleFileName("Movie.es.srt"))
        assertTrue(LocalMediaRepository.isSubtitleFileName("anime.ass"))
        assertTrue(LocalMediaRepository.isSubtitleFileName("stream.vtt"))
        assertFalse(LocalMediaRepository.isSubtitleFileName("Movie.mp4"))
    }

    @Test
    fun videoItemAndProgress_computeBadgesAndCompletion() {
        val uhd = VideoItem(id = "1", title = "Demo", uri = "file:///demo.mkv", width = 3840, height = 2160)
        assertEquals("4K", uhd.resolutionBadge)
        assertEquals("MKV", uhd.extensionBadge)

        val progress = PlaybackProgress(
            mediaId = "1",
            uri = "file:///demo.mkv",
            title = "Demo",
            positionMs = 95_000L,
            durationMs = 100_000L,
            lastPlayedEpochMs = 1L
        )
        assertTrue(progress.isCompleted)
    }

    @Test
    fun onlineSubtitleParser_extractsCleanTitleYearAndEpisode() {
        val movie = OnlineSubtitleRepository.parseVideoQuery("The.Matrix.1999.2160p.UHD.BluRay.x265.mkv")
        assertEquals("The Matrix", movie.cleanTitle)
        assertEquals(1999, movie.year)
        assertFalse(movie.isSeries)

        val ep = OnlineSubtitleRepository.parseVideoQuery("Breaking.Bad.S02E05.1080p.WEB-DL.mkv")
        assertEquals("Breaking Bad", ep.cleanTitle)
        assertEquals(2, ep.season)
        assertEquals(5, ep.episode)
        assertTrue(ep.isSeries)

        assertEquals("Español", OnlineSubtitleRepository.friendlyLanguageLabel("spa"))
        assertEquals("Inglés", OnlineSubtitleRepository.friendlyLanguageLabel("en"))
    }
}
