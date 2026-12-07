package uz.simulator.piano

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.simulator.piano.audio.NoteOutput
import uz.simulator.piano.data.SongNote
import uz.simulator.piano.music.PracticeHand
import uz.simulator.piano.music.PracticeMode
import uz.simulator.piano.music.SessionResult
import uz.simulator.piano.music.SongSession

class SongSessionTest {
    /** Records what the session plays by itself. */
    private class FakeOutput : NoteOutput {
        val played = mutableListOf<Int>()
        val released = mutableListOf<Int>()

        override fun noteOn(midi: Int, velocity: Float) {
            played += midi
        }

        override fun noteOff(midi: Int) {
            released += midi
        }
    }

    private val output = FakeOutput()

    /** C4 at 0 ms and D4 at 500 ms in the right hand, C3 under the first one in the left. */
    private val song = listOf(
        SongNote(midi = 48, start = 0, duration = 900, hand = "left"),
        SongNote(midi = 60, start = 0, duration = 400, hand = "right"),
        SongNote(midi = 62, start = 500, duration = 400, hand = "right"),
    )

    private fun session(mode: PracticeMode, hand: PracticeHand = PracticeHand.Both, speed: Float = 1f) =
        SongSession(song, mode, hand, speed, output)

    /** Run the clock from [fromMs] to [toMs] in 16 ms frames, as the screen does. */
    private fun SongSession.runFrames(fromMs: Long, toMs: Long) {
        var now = fromMs

        while (now <= toMs) {
            tick(now)
            now += 16
        }
    }

    @Test
    fun `wait mode stops on a chord until every note of it is pressed`() {
        val session = session(PracticeMode.Wait)

        session.runFrames(0, 5_000)

        assertEquals(setOf(48, 60), session.targets)
        assertEquals(0.0, session.timeMs, 0.001)

        session.notePlayed(60)
        session.runFrames(5_016, 5_100)

        assertEquals(setOf(48), session.targets)
        assertEquals(0.0, session.timeMs, 0.001)

        session.notePlayed(48)
        session.runFrames(5_116, 5_400)

        assertTrue(session.timeMs > 0)
    }

    @Test
    fun `wait mode scores every note and takes points off for wrong keys`() {
        val session = session(PracticeMode.Wait)

        session.runFrames(0, 2_100)
        session.notePlayed(61) // wrong key
        session.notePlayed(60)
        session.notePlayed(48)
        session.runFrames(2_116, 2_700)
        session.notePlayed(62)
        session.runFrames(2_716, 5_000)

        assertTrue(session.finished)
        // 3 notes, 1 wrong press: 3 / (3 + 1).
        assertEquals(SessionResult(score = 75, hits = 3, wrong = 1, missed = 0, total = 3), session.result)
        assertTrue("the player's own notes are not played by the app", output.played.isEmpty())
    }

    @Test
    fun `practising one hand lets the app play the other`() {
        val session = session(PracticeMode.Wait, PracticeHand.Right)

        session.runFrames(0, 2_100)

        assertEquals(setOf(60), session.targets)
        assertEquals(listOf(48), output.played)
    }

    @Test
    fun `rhythm mode keeps going and counts notes that were not hit in time as missed`() {
        val session = session(PracticeMode.Rhythm)

        // 2000 ms of lead-in, then the first chord at song time 0.
        session.runFrames(0, 2_000)
        session.notePlayed(60)
        session.notePlayed(48)
        session.runFrames(2_016, 6_000)

        assertTrue(session.finished)
        // 2 of 3 hit, D4 missed: 2 / 3.
        assertEquals(SessionResult(score = 67, hits = 2, wrong = 0, missed = 1, total = 3), session.result)
        assertEquals(SongSession.NOTE_MISSED, session.states[2])
    }

    @Test
    fun `rhythm mode counts a key pressed far from its note as wrong`() {
        val session = session(PracticeMode.Rhythm)

        session.runFrames(0, 1_000) // a second before the first note arrives
        session.notePlayed(60)
        session.runFrames(1_016, 6_000)

        assertEquals(0, session.result?.hits)
        assertEquals(1, session.result?.wrong)
        assertEquals(3, session.result?.missed)
    }

    @Test
    fun `listen mode plays and releases every note and is not scored`() {
        val session = session(PracticeMode.Listen)

        session.runFrames(0, 6_000)

        assertTrue(session.finished)
        assertNull(session.result)
        assertEquals(listOf(48, 60, 62), output.played)
        assertEquals(setOf(48, 60, 62), output.released.toSet())
        assertTrue(session.targets.isEmpty())
    }

    @Test
    fun `half speed takes twice as long to reach a note`() {
        val session = session(PracticeMode.Listen, speed = 0.5f)

        session.runFrames(0, 3_900) // the 2000 ms lead-in lasts 4000 ms at half speed

        assertTrue(output.played.isEmpty())

        session.runFrames(3_916, 4_100)

        assertEquals(listOf(48, 60), output.played)
    }

    @Test
    fun `stopping releases the notes the app was holding`() {
        val session = session(PracticeMode.Listen)

        session.runFrames(0, 2_100)
        session.stop()

        assertEquals(setOf(48, 60), output.released.toSet())
        assertTrue(session.finished)

        session.runFrames(2_116, 6_000)

        assertFalse("ticks after stop must not play more notes", 62 in output.played)
    }

    @Test
    fun `scores map to zero to three stars`() {
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3), listOf(39, 40, 69, 70, 89, 90, 100).map(SongSession::starsFor))
    }
}
