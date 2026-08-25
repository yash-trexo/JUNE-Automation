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

	public static void info(String message) {
		getCallerLogger().info(message);
	}

	public static void warn(String message) {
		getCallerLogger().warn(message);
	}

	public static void error(String message) {
		getCallerLogger().error(message);
	}

	public static void debug(String message) {
		getCallerLogger().debug(message);
	}
}