package com.happypuppy.carrierfury.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlightAndFlipTest {

    private fun makeAirbornePlayer(
        speed: Float = 185f,
        pitchDeg: Float = 0f,
        y: Float = 250f,
    ) = PlayerState(
        x = 1200f,
        y = y,
        speed = speed,
        throttle = 0.5f,
        pitchDeg = pitchDeg,
        facingDir = 1,
        onDeck = false,
        gearDown = false,
    )

    @Test
    fun climbingPitchBleedsAirspeedComparedToLevel() {
        val climbPlayer = makeAirbornePlayer(speed = 210f, pitchDeg = 50f)
        val levelPlayer = makeAirbornePlayer(speed = 210f, pitchDeg = 0f)
        val events = mutableListOf<GameEvent>()
        val input = ControlInput()

        repeat(45) {
            FlightPhysics.stepFlight(climbPlayer, input, FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 1f / 60f, events)
            FlightPhysics.stepFlight(levelPlayer, input, FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 1f / 60f, events)
        }
        assertTrue("Climbing should bleed speed (${climbPlayer.speed} vs ${levelPlayer.speed})", climbPlayer.speed < levelPlayer.speed - 20f)
    }

    @Test
    fun divingPitchAcceleratesTowardMaxSpeed() {
        val divePlayer = makeAirbornePlayer(speed = 150f, pitchDeg = -55f, y = 400f)
        val events = mutableListOf<GameEvent>()
        val input = ControlInput()

        repeat(60) {
            FlightPhysics.stepFlight(divePlayer, input, FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 1f / 60f, events)
        }
        assertTrue("Dive should accelerate strongly (${divePlayer.speed})", divePlayer.speed > 210f)
    }

    @Test
    fun stallBehaviorDiffersBetweenArcadeAndClassic() {
        val arcadePlayer = makeAirbornePlayer(speed = 82f, pitchDeg = 10f, y = 300f).apply { throttle = 0f }
        val classicPlayer = makeAirbornePlayer(speed = 82f, pitchDeg = 10f, y = 300f).apply { throttle = 0f }
        val events = mutableListOf<GameEvent>()
        val input = ControlInput()

        repeat(20) {
            FlightPhysics.stepFlight(arcadePlayer, input, FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 1f / 60f, events)
            FlightPhysics.stepFlight(classicPlayer, input, FlightMode.CLASSIC_AMIGA, false, false, 0f, 4800f, 1f / 60f, events)
        }

        assertTrue(arcadePlayer.isStalling)
        assertTrue(classicPlayer.isStalling)
        assertTrue("Classic Amiga drops nose more sharply (${classicPlayer.pitchDeg} vs ${arcadePlayer.pitchDeg})",
            classicPlayer.pitchDeg < arcadePlayer.pitchDeg)
    }

    @Test
    fun midAirFlipReversesFacingDirIn038SecondsWithSeaCushion() {
        val player = makeAirbornePlayer(speed = 180f, pitchDeg = -10f, y = WorldConstants.SEA_Y + 6f)
        val events = mutableListOf<GameEvent>()

        FlightPhysics.stepFlight(
            player,
            ControlInput(flipPressed = true),
            FlightMode.ARCADE_ASSIST,
            false,
            false,
            0f,
            4800f,
            1f / 60f,
            events,
        )
        assertTrue(player.isFlipping)
        assertTrue(events.any { it is GameEvent.FlipStarted })

        repeat(24) {
            FlightPhysics.stepFlight(player, ControlInput(), FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 1f / 60f, events)
            if (player.isFlipping) {
                assertTrue("Arcade flip must keep sea cushion", player.y >= WorldConstants.SEA_Y + FlightPhysics.FLIP_SEA_CUSHION - 0.01f)
            }
        }
        assertFalse(player.isFlipping)
        assertEquals(-1, player.facingDir)
    }

    @Test
    fun cloudBandGrantsConcealmentAndInvertPitchReversesStick() {
        assertTrue(FlightPhysics.isInCloudCover(455f))
        assertFalse(FlightPhysics.isInCloudCover(320f))

        val normalUp = makeAirbornePlayer()
        val normalDown = makeAirbornePlayer()
        val invertedUp = makeAirbornePlayer()
        val invertedDown = makeAirbornePlayer()
        val events = mutableListOf<GameEvent>()

        // Push stick up / W / UP => pitchInput = +1f
        FlightPhysics.stepFlight(normalUp, ControlInput(pitchInput = 1f), FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 0.1f, events)
        FlightPhysics.stepFlight(invertedUp, ControlInput(pitchInput = 1f), FlightMode.ARCADE_ASSIST, true, false, 0f, 4800f, 0.1f, events)
        // Pull stick down / S / DOWN => pitchInput = -1f
        FlightPhysics.stepFlight(normalDown, ControlInput(pitchInput = -1f), FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 0.1f, events)
        FlightPhysics.stepFlight(invertedDown, ControlInput(pitchInput = -1f), FlightMode.ARCADE_ASSIST, true, false, 0f, 4800f, 0.1f, events)

        assertTrue("Non-inverted push up should climb", normalUp.pitchDeg > 0f)
        assertTrue("Non-inverted pull down should dive", normalDown.pitchDeg < 0f)
        assertTrue("Inverted push up should dive", invertedUp.pitchDeg < 0f)
        assertTrue("Inverted pull down should climb", invertedDown.pitchDeg > 0f)
        assertEquals(-normalUp.pitchDeg, invertedUp.pitchDeg, 0.001f)
        assertEquals(-normalDown.pitchDeg, invertedDown.pitchDeg, 0.001f)
    }

    @Test
    fun deadStickGlideDescendsGracefullyWithoutPower() {
        val player = makeAirbornePlayer(speed = 160f, pitchDeg = 0f, y = 300f).apply {
            fuel = 0f
            throttle = 1f
        }
        val events = mutableListOf<GameEvent>()
        repeat(60) {
            FlightPhysics.stepFlight(player, ControlInput(throttleDelta = 1f), FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 1f / 60f, events)
        }
        assertEquals(0f, player.throttle, 0.001f)
        assertTrue("Dead-stick plane should descend smoothly", player.y < 300f)
    }
}
