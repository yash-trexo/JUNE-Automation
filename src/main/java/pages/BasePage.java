package pages;

import java.time.Duration;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import utils.Log;

public abstract class BasePage {
	// this class is created to resuse Waits
	// Author : Yash Shrivastava

	protected WebDriver driver;
	protected WebDriverWait wait;

	protected BasePage(WebDriver driver) {
		this.driver = driver;
		this.wait = new WebDriverWait(driver, Duration.ofSeconds(30));
	}

	protected WebElement waitVisible(By locator) {
		return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
	}

	protected WebElement waitClickable(By locator) {
		return wait.until(ExpectedConditions.elementToBeClickable(locator));
	}

	protected void safeClick(By locator) {
		WebElement element = waitClickable(locator);
		scrollIntoView(element);
		try {
			element.click();
		} catch (WebDriverException e) {
			// Fallback: click via Javascript if click is intercepted by an overlay/backdrop
			try {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
			} catch (Exception jsEx) {
				try {
					((JavascriptExecutor) driver).executeScript(
							"arguments[0].dispatchEvent(new MouseEvent('click', {bubbles: true, cancelable: true, view: window}));", element);
				} catch (Exception ignored) {
					throw e;
				}
			}
		}
	}

	protected void safeClick(WebElement element) {
		scrollIntoView(element);
		try {
			element.click();
		} catch (WebDriverException e) {
			try {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
			} catch (Exception jsEx) {
				try {
					((JavascriptExecutor) driver).executeScript(
							"arguments[0].dispatchEvent(new MouseEvent('click', {bubbles: true, cancelable: true, view: window}));", element);
				} catch (Exception ignored) {
					throw e;
				}
			}
		}
	}

	protected void safeType(By locator, String text) {
		WebElement element = waitVisible(locator);
		scrollIntoView(element);
		element.clear();
		element.sendKeys(text);
	}

	protected void safeType(WebElement element, String text) {
		scrollIntoView(element);
		element.clear();
		element.sendKeys(text);
	}

	protected void scrollIntoView(WebElement element) {
		((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", element);
	}

	protected void assertExactText(WebElement element, String expectedText, String context) {
		String actual = normalizeWhitespace(element.getText());
		String expected = normalizeWhitespace(expectedText);
		Assert.assertEquals(actual, expected, context + " - exact text mismatch");
		Log.pass("Text assertion passed for {} - expected='{}', actual='{}'", context, expected, actual);
	}

	protected void assertExactText(By locator, String expectedText, String context) {
		assertExactText(waitVisible(locator), expectedText, context);
	}

	protected void assertExactText(String actualText, String expectedText, String context) {
		String actual = normalizeWhitespace(actualText);
		String expected = normalizeWhitespace(expectedText);
		Assert.assertEquals(actual, expected, context + " - exact text mismatch");
		Log.pass("Text assertion passed for {} - expected='{}', actual='{}'", context, expected, actual);
	}

	// For messages that are word-for-word fixed except for one backend-generated value
	// (a count, a date/time) - expectedPattern is a regex over the whitespace-normalized
	// text, so every word is still pinned down; only the volatile value is wildcarded.
	protected void assertTextMatchesFormat(String actualText, String expectedPattern, String context) {
		String actual = normalizeWhitespace(actualText);
		Assert.assertTrue(actual != null && actual.matches(expectedPattern),
				context + " - text does not match expected format.\nExpected pattern: " + expectedPattern + "\nActual: " + actual);
		Log.pass("Text assertion passed for {} - matched expected pattern, actual='{}'", context, actual);
	}

	// private (not protected) to avoid colliding with FAQsPage's own instance-level
	// normalizeWhitespace(String) - a subclass can't override a static method with an
	// instance one, so this must not be inherited.
	private static String normalizeWhitespace(String text) {
		return text == null ? null : text.trim().replaceAll("\\s+", " ");
	}
}
