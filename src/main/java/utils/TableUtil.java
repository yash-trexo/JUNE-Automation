package utils;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

public class TableUtil {

	private final WebDriver driver;

	public TableUtil(WebDriver driver) {
		this.driver = driver;
	}

	/**
	 * Check if a value is present in a dynamic table (e.g. Material-UI Table).
	 * Utilizes a single targeted XPath query instead of N+1 remote element iterations,
	 * eliminating high latency roundtrips over WebDriver.
	 * 
	 * @param value            The text to search
	 * @param timeoutInSeconds Max wait time for table to load
	 * @return true if value exists, false otherwise
	 */
	public boolean isValuePresentInTable(String value, int timeoutInSeconds) {
		if (value == null) {
			return false;
		}
		String cleanValue = value.trim();
		String xpathExpr = cleanValue.contains("'")
				? "//tbody[contains(@class,'MuiTableBody-root')]//td[normalize-space()=\"" + cleanValue + "\"]"
				: "//tbody[contains(@class,'MuiTableBody-root')]//td[normalize-space()='" + cleanValue + "']";
		By targetCell = By.xpath(xpathExpr);

		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeoutInSeconds));

		for (int attempt = 0; attempt < 3; attempt++) {
			try {
				WebElement cell = wait.until(ExpectedConditions.presenceOfElementLocated(targetCell));
				return cell != null;
			} catch (TimeoutException e) {
				return false;
			} catch (StaleElementReferenceException e) {
				// Retry if DOM re-rendered dynamically during check
			}
		}
		return false;
	}
}

