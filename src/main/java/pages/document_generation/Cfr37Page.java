package pages.document_generation;

import java.time.Duration;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import pages.JuneChatPage;
import utils.Log;

/**
 * Page Object for Document Generation - 37 CFR or 3.73(c) flow.
 * Extends {@link JuneChatPage} and adds Document Generation-specific elements.
 *
 * @author Yash Shrivastava
 */
public class Cfr37Page extends JuneChatPage {

	public Cfr37Page(WebDriver driver) {
		super(driver);
	}

	@Override
	public void selectDropdownOptionByLabel(String fieldLabel, String optionText) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		
		By optionLocator = By.xpath("//li[@role='option' and contains(normalize-space(), '" + optionText + "')]");
		By comboboxLocator = By.xpath("//div[@role='combobox' and (.//span[text()='Document Generation'] or .//span[text()='" + fieldLabel + "'])]");
		
		// If the option is not yet visible, click the combobox
		if (driver.findElements(optionLocator).isEmpty() || !driver.findElement(optionLocator).isDisplayed()) {
			try {
				WebElement combobox = waitClickable(comboboxLocator);
				try {
					combobox.click();
				} catch (Exception e) {
					((JavascriptExecutor) driver).executeScript("arguments[0].click();", combobox);
				}
				Thread.sleep(1500);
			} catch (Exception e) {
				try {
					WebElement span = driver.findElement(By.xpath("//div//span[text()='Document Generation']"));
					((JavascriptExecutor) driver).executeScript("arguments[0].click();", span);
					Thread.sleep(1500);
				} catch (Exception ignored) {}
			}
		}

		WebElement option = new WebDriverWait(driver, Duration.ofSeconds(20))
				.until(ExpectedConditions.elementToBeClickable(optionLocator));
		try {
			option.click();
		} catch (Exception e) {
			((JavascriptExecutor) driver).executeScript("arguments[0].click();", option);
		}
		
		try {
			Thread.sleep(2000);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
	}

	@Override
	protected String getWorkflowName() {
		return "37 CFR or 3.73(c)";
	}

	public void clickYes() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 20);
		By locator = By.xpath("//button[(translate(normalize-space(), 'YES', 'yes')='yes') and not(@disabled)]");
		try {
			new WebDriverWait(driver, Duration.ofSeconds(20))
				.until(ExpectedConditions.presenceOfElementLocated(locator));
		} catch (Exception ignored) {}
		
		List<WebElement> buttons = driver.findElements(locator);
		if (!buttons.isEmpty()) {
			WebElement btn = buttons.get(buttons.size() - 1);
			scrollIntoView(btn);
			try {
				btn.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", btn);
			}
		} else {
			safeClick(locator);
		}
		try {
			Thread.sleep(1000);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
	}

	public void clickNo() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 20);
		By locator = By.xpath("//button[(translate(normalize-space(), 'NO', 'no')='no') and not(@disabled)]");
		try {
			new WebDriverWait(driver, Duration.ofSeconds(20))
				.until(ExpectedConditions.presenceOfElementLocated(locator));
		} catch (Exception ignored) {}
		
		List<WebElement> buttons = driver.findElements(locator);
		if (!buttons.isEmpty()) {
			WebElement btn = buttons.get(buttons.size() - 1);
			scrollIntoView(btn);
			try {
				btn.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", btn);
			}
		} else {
			safeClick(locator);
		}
		try {
			Thread.sleep(1000);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
	}


	public void uploadGpoaFile(String absoluteFilePath) {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		By fileInputLocator = By.xpath("//input[@type='file']");
		WebElement fileInput;
		try {
			fileInput = new WebDriverWait(driver, Duration.ofSeconds(20))
					.until(ExpectedConditions.presenceOfElementLocated(fileInputLocator));
		} catch (Exception e) {
			fileInput = driver.findElement(fileInputLocator);
		}
		
		Log.info("[Cfr37Page] Uploading GPOA file: " + absoluteFilePath);
		fileInput.sendKeys(absoluteFilePath);
		
		// Wait dynamically for the attached file preview or filename text to appear on the screen
		try {
			new WebDriverWait(driver, Duration.ofSeconds(15))
				.until(ExpectedConditions.visibilityOfElementLocated(
					By.xpath("//*[contains(text(), 'GPOA.pdf') or contains(text(), 'GPOA')]")));
			Log.info("[Cfr37Page] GPOA file upload preview detected.");
		} catch (Exception e) {
			Log.warn("[Cfr37Page] Timeout waiting for file upload preview: " + e.getMessage() + ". Falling back to sleep.");
			try {
				Thread.sleep(4000);
			} catch (InterruptedException ignored) {}
		}

		try {
			Thread.sleep(1500);
		} catch (InterruptedException ignored) {}

		Log.info("[Cfr37Page] Clicking submit button for GPOA upload.");
		safeClick(SUBMIT_BUTTON);
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
	}

	public void clickGenerateWithoutGPOA() {
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 30);
		By btnLocator = By.xpath("//button[contains(translate(., 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'without gpoa') and not(@disabled)]");
		try {
			new WebDriverWait(driver, Duration.ofSeconds(25))
				.until(ExpectedConditions.presenceOfElementLocated(btnLocator));
		} catch (Exception ignored) {}
		
		List<WebElement> buttons = driver.findElements(btnLocator);
		if (buttons.isEmpty()) {
			buttons = driver.findElements(By.xpath("//*[contains(translate(., 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'without gpoa') and (self::button or @role='button') and not(@disabled)]"));
		}
		
		if (!buttons.isEmpty()) {
			WebElement btn = buttons.get(buttons.size() - 1);
			scrollIntoView(btn);
			try {
				btn.click();
			} catch (Exception e) {
				((JavascriptExecutor) driver).executeScript("arguments[0].click();", btn);
			}
		} else {
			safeClick(btnLocator);
		}
		try {
			Thread.sleep(1500);
		} catch (InterruptedException ignored) {}
		utils.PlatformRetryUtil.waitForLoaderToDisappear(driver, 10);
	}
}
