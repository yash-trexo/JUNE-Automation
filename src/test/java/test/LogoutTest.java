package test;

import org.openqa.selenium.By;
import org.testng.Assert;
import org.testng.annotations.Test;

import base.BaseTest;
import pages.LogoutPage;
import utils.WaitUtils;

public class LogoutTest extends BaseTest {

	@Test(priority = 9)
	public void Logout() {
		LogoutPage logoutPage = new LogoutPage(getDriver());
		logoutPage.enterUsername(config.getProperty("username"));
		logoutPage.enterPassword(config.getProperty("password"));
		logoutPage.clickSignin();
		WaitUtils.waitForPageToLoadCompletely(getDriver(), 10);

		logoutPage.clickProfileIcon();
		logoutPage.clickLogoutOption();

		org.openqa.selenium.WebElement submitBtn = new org.openqa.selenium.support.ui.WebDriverWait(getDriver(), java.time.Duration.ofSeconds(20))
				.until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(By.xpath("//button[@type='submit']")));
		Assert.assertTrue(submitBtn.isDisplayed(), "FAIL: Button is NOT displayed");
		// Assert.fail("Intentionally failing the test case");

	}
}
