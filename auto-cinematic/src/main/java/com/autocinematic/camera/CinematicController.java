package com.autocinematic.camera;

import com.autocinematic.config.AutoCinematicConfig;

import java.util.function.LongSupplier;

/**
 * Pure client-side state machine for AFK detection, manual toggle, smooth enter/exit transitions,
 * mouse micro-jitter filtering, and emergency safety exit.
 */
public class CinematicController {
	public enum State {
		INACTIVE,
		ENTERING,
		ACTIVE,
		EXITING
	}

	private static final double MOUSE_DEADZONE_PIXELS = 2.5;
	private static final long MOUSE_ACCUM_WINDOW_NANOS = 400_000_000L; // 0.4s
	private static final double MAX_EXIT_DURATION_SECONDS = 0.45;
	private static final double MIN_EXIT_DURATION_SECONDS = 0.15;

	private final LongSupplier nanoTimeSupplier;
	private final CameraTrajectoryCalculator trajectoryCalculator;

	private State state = State.INACTIVE;
	private boolean manualMode = false;
	private double transitionProgress = 0.0;

	private long lastActivityNanos;
	private long lastUpdateNanos;
	private long lastFrameNanos;
	private double idleSeconds = 0.0;

	private double accumulatedMouseDelta = 0.0;
	private long mouseWindowStartNanos = 0L;

	public CinematicController() {
		this(System::nanoTime);
	}

	public CinematicController(LongSupplier nanoTimeSupplier) {
		this.nanoTimeSupplier = nanoTimeSupplier;
		this.trajectoryCalculator = new CameraTrajectoryCalculator();
		long now = nanoTimeSupplier.getAsLong();
		this.lastActivityNanos = now;
		this.lastUpdateNanos = now;
		this.lastFrameNanos = now;
	}

	public State getState() {
		return state;
	}

	public boolean isCinematicActiveOrTransitioning() {
		return state != State.INACTIVE;
	}

	public boolean isManualMode() {
		return manualMode;
	}

	public double getIdleSeconds() {
		return idleSeconds;
	}

	public CameraTrajectoryCalculator getTrajectoryCalculator() {
		return trajectoryCalculator;
	}

	/**
	 * Returns eased blend factor in {@code [0, 1]} using smooth cubic ease-in-out.
	 */
	public float getTransitionWeight() {
		double t = Math.clamp(transitionProgress, 0.0, 1.0);
		double eased = t < 0.5
				? 4.0 * t * t * t
				: 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0;
		return (float) eased;
	}

	/**
	 * Called each client tick to update AFK idle countdown and evaluate triggers.
	 */
	public void tick(
			AutoCinematicConfig config,
			boolean inWorld,
			boolean gamePaused,
			boolean screenOpen,
			boolean playerMovedOrRotated,
			boolean playerDamaged,
			float playerYawDeg
	) {
		long now = nanoTimeSupplier.getAsLong();
		double dt = Math.clamp((now - lastUpdateNanos) / 1_000_000_000.0, 0.0, 0.5);
		lastUpdateNanos = now;

		if (!inWorld) {
			forceReset();
			return;
		}

		if (playerDamaged && config.exitOnDamage && isCinematicActiveOrTransitioning()) {
			forceReset();
			return;
		}

		if (playerMovedOrRotated) {
			notifyActivity();
		}

		if (gamePaused) {
			return;
		}

		if (state == State.INACTIVE) {
			if (!config.enabled) {
				idleSeconds = 0.0;
				return;
			}
			if (screenOpen && config.pauseTimerWhenScreenOpen) {
				return;
			}
			idleSeconds += dt;
			if (idleSeconds >= config.afkDelaySeconds) {
				enterCinematic(playerYawDeg, config, false);
			}
		} else {
			if (screenOpen && !manualMode && config.pauseTimerWhenScreenOpen) {
				requestSmoothExit();
			}
		}
	}

	/**
	 * Advances transition animation using real frame delta time so motion stays buttery smooth at any FPS.
	 * Returns the frame delta time in seconds.
	 */
	public double stepFrame(AutoCinematicConfig config, boolean gamePaused) {
		long now = nanoTimeSupplier.getAsLong();
		double dt = Math.clamp((now - lastFrameNanos) / 1_000_000_000.0, 0.0, 0.1);
		lastFrameNanos = now;

		if (gamePaused) {
			return 0.0;
		}

		if (state == State.ENTERING) {
			double enterDuration = Math.max(AutoCinematicConfig.MIN_TRANSITION_SECONDS, config.transitionDurationSeconds);
			transitionProgress = Math.min(1.0, transitionProgress + dt / enterDuration);
			if (transitionProgress >= 1.0) {
				state = State.ACTIVE;
			}
		} else if (state == State.EXITING) {
			double exitDuration = Math.clamp(
					config.transitionDurationSeconds * 0.35,
					MIN_EXIT_DURATION_SECONDS,
					MAX_EXIT_DURATION_SECONDS
			);
			transitionProgress = Math.max(0.0, transitionProgress - dt / exitDuration);
			if (transitionProgress <= 0.0) {
				state = State.INACTIVE;
				manualMode = false;
			}
		}

		return dt;
	}

	/**
	 * Manually toggles cinematic mode on or off without waiting for the AFK timer.
	 */
	public boolean toggleManual(float playerYawDeg, AutoCinematicConfig config) {
		if (state == State.ACTIVE || state == State.ENTERING) {
			requestSmoothExit();
			return false;
		}
		enterCinematic(playerYawDeg, config, true);
		return true;
	}

	public void enterCinematic(float playerYawDeg, AutoCinematicConfig config, boolean manual) {
		if (state == State.INACTIVE) {
			trajectoryCalculator.reset(playerYawDeg, config);
			transitionProgress = 0.0;
		}
		this.manualMode = manual;
		this.state = State.ENTERING;
		this.idleSeconds = 0.0;
		this.lastFrameNanos = nanoTimeSupplier.getAsLong();
	}

	/**
	 * Filters micro mouse jitter; triggers activity reset / smooth exit on deliberate mouse movement.
	 */
	public void onMouseMove(double dx, double dy) {
		double delta = Math.hypot(dx, dy);
		if (delta <= 0.0) {
			return;
		}
		long now = nanoTimeSupplier.getAsLong();
		if (now - mouseWindowStartNanos > MOUSE_ACCUM_WINDOW_NANOS) {
			mouseWindowStartNanos = now;
			accumulatedMouseDelta = 0.0;
		}
		accumulatedMouseDelta += delta;
		if (accumulatedMouseDelta >= MOUSE_DEADZONE_PIXELS) {
			accumulatedMouseDelta = 0.0;
			notifyActivity();
		}
	}

	public void onMouseButton() {
		notifyActivity();
	}

	public void onMouseScroll() {
		notifyActivity();
	}

	public void onKeyPress() {
		notifyActivity();
	}

	public void notifyActivity() {
		lastActivityNanos = nanoTimeSupplier.getAsLong();
		idleSeconds = 0.0;
		if (state == State.ENTERING || state == State.ACTIVE) {
			requestSmoothExit();
		}
	}

	public void requestSmoothExit() {
		if (state == State.ENTERING || state == State.ACTIVE) {
			state = State.EXITING;
			manualMode = false;
			idleSeconds = 0.0;
		}
	}

	/**
	 * Immediately aborts cinematic mode without exit animation (used for damage, death, or disconnect).
	 */
	public void forceReset() {
		state = State.INACTIVE;
		manualMode = false;
		transitionProgress = 0.0;
		idleSeconds = 0.0;
		accumulatedMouseDelta = 0.0;
		long now = nanoTimeSupplier.getAsLong();
		lastActivityNanos = now;
		lastUpdateNanos = now;
		lastFrameNanos = now;
	}

	public long getLastActivityNanos() {
		return lastActivityNanos;
	}
}
