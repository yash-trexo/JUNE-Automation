package pages;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class DashboardPage {
	// In this class we are identifying weblements in Dashboard page.
	// Author : Yash Shrivastava

	private WebDriver driver;
	private WebDriverWait wait;

	public DashboardPage(WebDriver driver) {
		this.driver = driver;
		this.wait = new WebDriverWait(driver, Duration.ofSeconds(20));
	}

	private void clickWithRetry(By locator) {
		int attempts = 0;
		while (attempts < 5) { // try 5 times
			try {
				WebElement element = wait.until(ExpectedConditions.elementToBeClickable(locator));
				element.click();
				return; // success
			} catch (Exception e) {
				attempts++;
				try {
					Thread.sleep(500); // small wait before retry
				} catch (InterruptedException ignored) {
				}
			}
		}
		throw new RuntimeException("Failed to click element after retries: " + locator);
	}

	private void clickElement(By locator) {
		int attempts = 0;
		while (attempts < 5) {
			try {
				WebElement element = wait.until(ExpectedConditions.elementToBeClickable(locator));
				((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView(true);", element);
				element.click();
				return;
			} catch (Exception e) {
				attempts++;
				try {
					Thread.sleep(500);
				} catch (InterruptedException ignored) {
				}
			}
		}
		throw new RuntimeException("Failed to click element after retries: " + locator);
	}

	public void clickonDocgenImg() {
		// wait for entire docgen container to appear before clicking
		By docgenLocator = By.xpath("//img[@alt='JUNE']");
		wait.until(ExpectedConditions.visibilityOfElementLocated(docgenLocator)); // wait until visible
		clickWithRetry(docgenLocator);
	}

	public void clickonSettingImg() {
		By settingLocator = By.xpath("//*[local-name()='svg' and @data-testid='SettingsIcon']");
		clickWithRetry(settingLocator);
	}

	public boolean inviteUserDisplayed() {
		By inviteLocator = By.xpath("//span[text()='Invite Users']");
		WebElement inviteUser = wait.until(ExpectedConditions.visibilityOfElementLocated(inviteLocator));
		return inviteUser.isDisplayed();
	}

	public boolean isHomeIconDisplayed() {
		By homeLocator = By.xpath("(//div[contains(@class,'MuiAvatar-root')])[1]");
		return wait.until(ExpectedConditions.visibilityOfElementLocated(homeLocator)).isDisplayed();
	}

	public boolean isSettingIconDisplayed() {
		By locator = By.xpath("//*[name()='svg' and @data-testid='SettingsIcon']");
		return wait.until(ExpectedConditions.visibilityOfElementLocated(locator)).isDisplayed();
	}

	public boolean isProfileIconDisplayed() {
		By locator = By.xpath("//*[name()='svg' and @data-testid='PersonIcon']");
		return wait.until(ExpectedConditions.visibilityOfElementLocated(locator)).isDisplayed();
	}

}
