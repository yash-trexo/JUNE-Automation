package utils;

import java.io.File;

public class ScreenshotUtils {
	// This utility is created to delete screenshot after they are send over the
	// email in report
	// Author : Yash Shrivastava

	public static void deleteScreenshots(String folderPath) {
		File folder = new File(folderPath);

		if (folder.exists()) {
			File[] files = folder.listFiles();
			if (files != null) {
				for (File file : files) {
					file.delete();
				}
			}
			System.out.println("Screenshots deleted successfully.");
		}
	}

}
