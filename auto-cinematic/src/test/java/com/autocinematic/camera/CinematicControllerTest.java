package com.autocinematic.camera;

import com.autocinematic.config.AutoCinematicConfig;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class CinematicControllerTest {

	private static final long SECOND = 1_000_000_000L;

	@Test
	void entersCinematicAfterAfkDelayAndTransitionsSmoothlyToActive() {
		AtomicLong clock = new AtomicLong(0L);
		CinematicController controller = new CinematicController(clock::get);
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.afkDelaySeconds = 10;
		config.transitionDurationSeconds = 1.0f;

		// Tick for 9.5 seconds: still inactive
		for (int i = 0; i < 19; i++) {
			clock.addAndGet(SECOND / 2);
			controller.tick(config, true, false, false, false, false, 0.0f);
		}
		assertEquals(CinematicController.State.INACTIVE, controller.getState());
		assertEquals(0.0f, controller.getTransitionWeight(), 1.0e-5f);

		// Cross 10s threshold -> ENTERING
		clock.addAndGet(SECOND / 2);
		controller.tick(config, true, false, false, false, false, 0.0f);
		assertEquals(CinematicController.State.ENTERING, controller.getState());

		// Advance frames across 1.0s transition -> ACTIVE
		for (int i = 0; i < 12; i++) {
			clock.addAndGet(SECOND / 10);
			controller.stepFrame(config, false);
		}
		assertEquals(CinematicController.State.ACTIVE, controller.getState());
		assertEquals(1.0f, controller.getTransitionWeight(), 1.0e-5f);
	}

	@Test
	void pausesAfkTimerWhileScreenIsOpenWhenConfigured() {
		AtomicLong clock = new AtomicLong(0L);
		CinematicController controller = new CinematicController(clock::get);
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.afkDelaySeconds = 5;
		config.pauseTimerWhenScreenOpen = true;

		for (int i = 0; i < 20; i++) {
			clock.addAndGet(SECOND / 2);
			controller.tick(config, true, false, true, false, false, 0.0f);
		}

		assertEquals(CinematicController.State.INACTIVE, controller.getState());
		assertEquals(0.0, controller.getIdleSeconds(), 1.0e-5);
	}

	@Test
	void mouseDeadzoneIgnoresMicroJitterButExitsOnDeliberateMovement() {
		AtomicLong clock = new AtomicLong(0L);
		CinematicController controller = new CinematicController(clock::get);
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.transitionDurationSeconds = 0.5f;

		controller.toggleManual(0.0f, config);
		for (int i = 0; i < 8; i++) {
			clock.addAndGet(SECOND / 10);
			controller.stepFrame(config, false);
		}
		assertEquals(CinematicController.State.ACTIVE, controller.getState());

		// Tiny jitter well below deadzone should NOT exit
		controller.onMouseMove(0.5, 0.3);
		assertEquals(CinematicController.State.ACTIVE, controller.getState());

		// Deliberate mouse move should initiate smooth exit
		controller.onMouseMove(12.0, 0.0);
		assertEquals(CinematicController.State.EXITING, controller.getState());

		// Advance frames to finish exiting
		for (int i = 0; i < 10; i++) {
			clock.addAndGet(SECOND / 10);
			controller.stepFrame(config, false);
		}
		assertEquals(CinematicController.State.INACTIVE, controller.getState());
		assertEquals(0.0f, controller.getTransitionWeight(), 1.0e-5f);
	}

	@Test
	void damageTriggersImmediateEmergencyExitWithoutAnimationDelay() {
		AtomicLong clock = new AtomicLong(0L);
		CinematicController controller = new CinematicController(clock::get);
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.exitOnDamage = true;

		controller.toggleManual(45.0f, config);
		clock.addAndGet(SECOND);
		controller.stepFrame(config, false);
		assertTrue(controller.isCinematicActiveOrTransitioning());

		// Player takes damage
		clock.addAndGet(SECOND / 20);
		controller.tick(config, true, false, false, false, true, 45.0f);

		assertEquals(CinematicController.State.INACTIVE, controller.getState());
		assertEquals(0.0f, controller.getTransitionWeight(), 1.0e-5f);
	}

	@Test
	void manualToggleEntersAndExitsIndependentlyOfAutoEnabledSetting() {
		AtomicLong clock = new AtomicLong(0L);
		CinematicController controller = new CinematicController(clock::get);
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.enabled = false;

		assertTrue(controller.toggleManual(120.0f, config));
		assertEquals(CinematicController.State.ENTERING, controller.getState());
		assertTrue(controller.isManualMode());

		assertFalse(controller.toggleManual(120.0f, config));
		assertEquals(CinematicController.State.EXITING, controller.getState());
	}
}
