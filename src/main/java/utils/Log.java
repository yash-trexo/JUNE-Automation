package utils;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class Log {

	// High-performance static Logger avoiding reflection/StackWalker overhead on every call.
	private static final Logger LOGGER = LogManager.getLogger("Automation");

	public static void info(String message, Object... args) {
		LOGGER.info(message, args);
	}

	/**
	 * Verification step pass logger.
	 * Logged at DEBUG level to avoid flooding logs with routine assertion passes.
	 */
	public static void pass(String message, Object... args) {
		LOGGER.debug(message, args);
	}

	public static void warn(String message, Object... args) {
		LOGGER.warn(message, args);
	}

	/** Failed verification step. */
	public static void fail(String message, Object... args) {
		LOGGER.error(message, args);
	}

	public static void error(String message, Object... args) {
		LOGGER.error(message, args);
	}

	public static void debug(String message, Object... args) {
		LOGGER.debug(message, args);
	}
}