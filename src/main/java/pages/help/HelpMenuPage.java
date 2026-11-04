package pages.help;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import pages.BasePage;

public class HelpMenuPage extends BasePage {

    private final By juneIcon = By.xpath("//img[@alt='JUNE'] | //*[normalize-space(text())='JUNE' and not(ancestor::header)]");
    private final By chatInput = By.xpath("//*[@placeholder='Enter your query or select a task to get started'] | //textarea[contains(@placeholder,'query') or contains(@placeholder,'started')]");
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
        // If already inside June chat, no need to navigate
        if (!driver.findElements(chatInput).isEmpty()) {
            System.out.println("Already inside June chat");
            return;
        }

        // Wait for and click the June dashboard tile
        try {
            WebElement tile = waitClickable(juneIcon);
            safeClick(tile);
            // Ensure transition into June Chat is complete
            waitVisible(chatInput);
            System.out.println("Clicked the June icon and navigated to June chat");
        } catch (Exception e) {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            System.out.println("June navigation handled: " + e.getMessage());
        }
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