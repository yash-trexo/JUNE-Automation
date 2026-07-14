package pages;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class LogoutPage {
	// In this class we are identifying WebElements of LogoutPage
	// Author : Yash Shrivastava

	private WebDriver driver;
	private WebDriverWait wait;

	public LogoutPage(WebDriver driver) {
		this.driver = driver;
		this.wait = new WebDriverWait(driver, Duration.ofSeconds(20));
	}

	private void clickElement(By locator) {
		int attempts = 0;
		int waitTime = 500; // Initial wait time in milliseconds
		while (attempts < 3) {
			try {
				WebElement element = wait.until(ExpectedConditions.elementToBeClickable(locator));
				((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView(true);", element);
				element.click();
				return;
			} catch (Exception e) {
				attempts++;
				try {
					// Thread.sleep(500);
					Thread.sleep(waitTime);
					waitTime *= 2; // Exponential backoff
				} catch (InterruptedException ignored) {
				}
			}
		}
		throw new RuntimeException("Failed to click element after retries: " + locator);
	}

	public void enterUsername(String username) {
		By locator = By.xpath("//input[@name='email']");
		WebElement element = wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
		element.clear();
		element.sendKeys(username);
	}

	public void enterPassword(String password) {
		By locator = By.xpath("//input[@name='password']");
		WebElement element = wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
		element.clear();
		element.sendKeys(password);
	}

	public void clickSignin() {
		clickElement(By.xpath("//button[@type='submit']"));
	}

	public void clickProfileIcon() {
		By profileIcon = By.xpath("//*[name()='svg' and @data-testid='PersonIcon']");
		clickElement(profileIcon);
	}

	public void clickLogoutOption() {
		By logoutLocator = By.xpath("//div//span[text()='Logout']");
		wait.until(ExpectedConditions.visibilityOfElementLocated(logoutLocator));
		clickElement(logoutLocator);
	}

	public String checkInvalidLogin() {
		By locator = By.xpath("//div[@role='alert']/div[2]");
		WebElement element = wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
		return element.getText();
	}
}
