package pages.help;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import pages.BasePage;

public class HelpMenuPage extends BasePage {

    private final By juneIcon = By.cssSelector("img[alt='JUNE']");
    private final By helpIcon = By.xpath("//button[.//*[@data-testid='HelpOutlineIcon'] and normalize-space()='Help']");
    private final By feedbackOption = By.xpath("//li[contains(text(),'Feedback')]");
    private final By releaseNotesOption = By.xpath("//li[contains(text(),'Release Notes')]");
    private final By faqsOption = By.xpath("//li[contains(text(),'FAQ')]");
    private final By tutorialOption = By.xpath("//li[contains(text(),'Tutorial')]");

    public HelpMenuPage(WebDriver driver) {
        super(driver);
    }

    public void verifyLoggedIn() {
        // Sign-in lands on the TREXO platform launcher (JUNE tile), not inside JUNE itself,
        // so the Help button isn't there yet. Still on /login means sign-in was rejected.
        try {
            wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
        } catch (TimeoutException e) {
            Assert.fail("Still on the login page after sign-in - check username/password in config");
        }
        Assert.assertTrue(waitVisible(juneIcon).isDisplayed(),
                "JUNE tile not visible after sign-in");
    }

    public void clickJuneIcon() {
        safeClick(juneIcon);
        System.out.println("Clicked the June icon");
    }

    public void clickHelpIcon() {
        safeClick(helpIcon);
        System.out.println("Clicked the Help icon");
    }

    public void clickFeedbackOption() {
        waitVisible(feedbackOption).click();
    }

    public void clickReleaseNotesOption() {
        waitVisible(releaseNotesOption).click();
    }

    public void clickFaqsOption() {
        waitVisible(faqsOption).click();
    }

    public void clickTutorialOption() {
        waitVisible(tutorialOption).click();
    }

    public void checkElementsOfHelpIcon() {
        Assert.assertTrue(waitVisible(feedbackOption).isDisplayed(),
                "Feedback option is not displayed");
        System.out.println("Feedback option is displayed");

        Assert.assertTrue(waitVisible(releaseNotesOption).isDisplayed(),
                "Release Notes option is not displayed");
        System.out.println("Release Notes option is displayed");

        Assert.assertTrue(waitVisible(faqsOption).isDisplayed(),
                "FAQ's option is not displayed");
        System.out.println("FAQ's option is displayed");

        Assert.assertTrue(waitVisible(tutorialOption).isDisplayed(),
                "Tutorial option is not displayed");
        System.out.println("Tutorial option is displayed");
    }
}