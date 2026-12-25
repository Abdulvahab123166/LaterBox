package com.abdulvahab.laterbox

import com.abdulvahab.laterbox.data.engine.YtDlpEngine
import com.abdulvahab.laterbox.data.local.CookieStore
import com.abdulvahab.laterbox.data.model.formatDurationSeconds
import com.abdulvahab.laterbox.data.model.formatFileSize
import com.abdulvahab.laterbox.data.model.sanitizeFileName
import com.abdulvahab.laterbox.ui.LaterBoxViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaterBoxCoreTest {

    @Test
    fun durationFormatting_handlesMinutesAndHours() {
        assertEquals("", formatDurationSeconds(0))
        assertEquals("0:45", formatDurationSeconds(45))
        assertEquals("3:07", formatDurationSeconds(187))
        assertEquals("1:02:05", formatDurationSeconds(3725))
    }

    @Test
    fun fileSizeFormatting_scalesUnitsProperly() {
        assertEquals("", formatFileSize(0))
        assertEquals("512 B", formatFileSize(512))
        assertEquals("2.0 KB", formatFileSize(2048))
        assertEquals("1.5 MB", formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun sanitizeFileName_removesIllegalCharacters() {
        val raw = "How to: Build / Run *Fast* \"Apps\"? <v1>\n"
        assertEquals("How to Build Run Fast Apps v1", sanitizeFileName(raw))
    }

    @Test
    fun extractFirstUrl_parsesSharedYouTubeText() {
        val shared = "Check this out! https://youtu.be/dQw4w9WgXcQ?si=abc123."
        assertEquals("https://youtu.be/dQw4w9WgXcQ?si=abc123", LaterBoxViewModel.extractFirstUrl(shared))
    }

    @Test
    fun cookieHeaderParsing_producesValidNetscapeFormat() {
        val header = "SID=abc123; SAPISID=xyz789; PREF=tz=Asia.Kolkata"
        val cookies = CookieStore.parseCookieHeader(header, ".youtube.com")
        assertEquals(3, cookies.size)
        val fileText = CookieStore.buildNetscapeFile(cookies)
        assertTrue(fileText.startsWith("# Netscape HTTP Cookie File"))
        assertTrue(CookieStore.hasAuthCookies(fileText))
        assertFalse(CookieStore.hasAuthCookies("# Netscape\n.youtube.com\tTRUE\t/\tFALSE\t0\tPREF\ttz=UTC\n"))
    }

    @Test
    fun parsePlaylistJson_skipsPrivateAndDeletedEntries() {
        val json = """
            {
              "entries": [
                {"id": "vid1", "title": "First Video", "uploader": "Channel A", "duration": 125},
                {"id": "vid2", "title": "[Private video]", "uploader": "", "duration": 0},
                {"id": "vid3", "title": "[Deleted video]", "uploader": "", "duration": 0},
                {"id": "vid4", "title": "Second Video", "channel": "Channel B", "duration": 64}
              ]
            }
        """.trimIndent()
        val items = YtDlpEngine.parsePlaylistJson(json)
        assertEquals(2, items.size)
        assertEquals("vid1", items[0].id)
        assertEquals("Channel A", items[0].channel)
        assertEquals("vid4", items[1].id)
        assertEquals("Channel B", items[1].channel)
    }

    @Test
    fun parsePlaylistsFeedJson_excludesWatchLaterDuplicate() {
        val json = """
            {
              "entries": [
                {"id": "WL", "title": "Watch Later", "url": "https://www.youtube.com/playlist?list=WL"},
                {"id": "PL123", "title": "Coding Talks", "playlist_count": 14}
              ]
            }
        """.trimIndent()
        val playlists = YtDlpEngine.parsePlaylistsFeedJson(json)
        assertEquals(1, playlists.size)
        assertEquals("PL123", playlists[0].id)
        assertEquals("Coding Talks", playlists[0].title)
        assertEquals(14, playlists[0].itemCount)
    }
}
