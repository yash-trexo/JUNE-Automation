package utils;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class Log {

	// this class is written for logging purpose when test cases run through the
	// CI/CD.
	// Author : Yash Shrivastava

	private static Logger getCallerLogger() {
		String className = StackWalker.getInstance()
				.walk(frames -> frames.skip(2)
						.findFirst()
						.map(StackWalker.StackFrame::getClassName)
						.orElse(Log.class.getName()));
		return LogManager.getLogger(className);
	}

	// All methods accept "{}" placeholders (log4j2 parameterized messages), e.g.
	// Log.info("Selected '{}' from {}", option, dropdown). A trailing Throwable is logged as the
	// exception. Each method calls getCallerLogger() directly (no delegation between them) so the
	// StackWalker skip depth above keeps resolving to the class that called Log.

	public static void info(String message, Object... args) {
		getCallerLogger().info(message, args);
	}

	/** Successful verification step. */
	public static void pass(String message, Object... args) {
		getCallerLogger().info(message, args);
	}

	public static void warn(String message, Object... args) {
		getCallerLogger().warn(message, args);
	}

	/** Failed verification step. */
	public static void fail(String message, Object... args) {
		getCallerLogger().error(message, args);
	}

	public static void error(String message, Object... args) {
		getCallerLogger().error(message, args);
	}

	public static void debug(String message, Object... args) {
		getCallerLogger().debug(message, args);
	}
}