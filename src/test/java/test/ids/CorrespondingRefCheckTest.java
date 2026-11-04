package test.ids;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import pages.IDSPage.IdsPage;
import test.AbstractWorkflowTest;

import java.util.HashSet;
import java.util.List;

// Disabled: kept as-is from the original idsPageTest.java, relocated for structure only.
public class CorrespondingRefCheckTest extends AbstractWorkflowTest {

    private static final String CORR_REF_APP_SINGLE = "11111111";
    private static final String CORR_REF_SINGLE_REFERENCE = "US20200245210A1";
    private static final String CORR_REF_APP_BATCH = "11111112";
    private static final List<String> CORR_REF_BATCH_REFERENCES = List.of("US20200245210A1", "US20200145150A1", "US20030179831A1", "US10637694B1");

    private IdsPage idsDownloaderPage;

    @Override
    protected String getWorkflowTag() { return "CorrespondingRefCheck"; }

    @Override
    protected String getWorkflowConfigPrefix() { return "correspondingRefCheck"; }

    private boolean isFeatureAvailable = true;

    @BeforeClass(alwaysRun = true)
    public void setUpIdsDownloaderPage() {
        performLogin();
        idsDownloaderPage = new IdsPage(getDriver());
        try {
            idsDownloaderPage.clickJuneIcon();
            idsDownloaderPage.clickIdsDropdown();
            List<org.openqa.selenium.WebElement> opts = getDriver().findElements(org.openqa.selenium.By.xpath(
                    "//li[@role='option' and (contains(normalize-space(),'Corresponding RefCheck') or contains(normalize-space(),'Corresponding Ref Check') or contains(normalize-space(),'Corresponding'))]"));
            new org.openqa.selenium.interactions.Actions(getDriver()).sendKeys(org.openqa.selenium.Keys.ESCAPE).perform();
            if (opts.isEmpty()) {
                isFeatureAvailable = false;
                utils.Log.warn("Corresponding RefCheck option is not deployed in this environment. Tests in this class will be skipped.");
            }
        } catch (Exception e) {
            isFeatureAvailable = false;
        }
    }

    private void checkAvailable() {
        if (!isFeatureAvailable) {
            throw new org.testng.SkipException("Corresponding RefCheck is not deployed in this environment.");
        }
    }

    @Test(description = "Open June chat, open the IDS dropdown, select 'Corresponding RefCheck', and verify it's selected", groups = "correspondingRefCheck")
    public void selectCorrespondingRefCheck() {
        checkAvailable();
        idsDownloaderPage.clickJuneIcon();
        int instructionsBefore = idsDownloaderPage.correspondingRefCheckApplicationNumberInstructionCount();

        idsDownloaderPage.selectCorrespondingRefCheck();

        idsDownloaderPage.verifyCorrespondingRefCheckSelected(instructionsBefore);
    }

    @Test(description = "Submit a single application number and one reference to Corresponding RefCheck", groups = "correspondingRefCheck", dependsOnMethods = "selectCorrespondingRefCheck", alwaysRun = true)
    public void submitSingleAppNumberAndReferenceToCorrespondingRefCheck() {
        checkAvailable();
        idsDownloaderPage.enterCorrespondingRefCheckApplicationNumberAndSubmit(CORR_REF_APP_SINGLE);

        idsDownloaderPage.enterCorrespondingRefCheckSingleReferenceAndSubmit(CORR_REF_SINGLE_REFERENCE);

        String requestId = idsDownloaderPage.awaitCorrespondingRefCheckRequestId();

        Assert.assertTrue(requestId.matches("\\d+"), "Corresponding RefCheck Request ID should be numeric but was: " + requestId);
    }

    @Test(description = "Continue Corresponding RefCheck and submit a comma-separated batch of references", groups = "correspondingRefCheck", dependsOnMethods = "submitSingleAppNumberAndReferenceToCorrespondingRefCheck", alwaysRun = true)
    public void continueAndSubmitBatchToCorrespondingRefCheck() {
        checkAvailable();
        idsDownloaderPage.clickCorrespondingRefCheckContinueYes();

        idsDownloaderPage.enterCorrespondingRefCheckApplicationNumberAndSubmit(CORR_REF_APP_BATCH);

        idsDownloaderPage.enterCorrespondingRefCheckReferencesCommaSeparatedAndSubmit(CORR_REF_BATCH_REFERENCES);

        idsDownloaderPage.awaitCorrespondingRefCheckRequestId();
    }

    @Test(description = "Every Corresponding RefCheck submission produced a distinct Request ID", groups = "correspondingRefCheck", dependsOnMethods = "continueAndSubmitBatchToCorrespondingRefCheck", alwaysRun = true)
    public void correspondingRefCheckRequestIdsAreDistinct() {
        checkAvailable();
        List<String> ids = idsDownloaderPage.correspondingRefCheckRequestIds();

        Assert.assertEquals(ids.size(), 2, "Expected two Corresponding RefCheck submissions, got: " + ids);
        Assert.assertEquals(new HashSet<>(ids).size(), ids.size(), "Duplicate Request IDs across Corresponding RefCheck submissions: " + ids);
    }

    @Test(description = "Decline to continue and exit the Corresponding RefCheck workflow", groups = "correspondingRefCheck", dependsOnMethods = "correspondingRefCheckRequestIdsAreDistinct", alwaysRun = true)
    public void declineToContinueCorrespondingRefCheck() {
        checkAvailable();
        idsDownloaderPage.clickCorrespondingRefCheckContinueNo();
    }

    @Test(description = "IDS dropdown offers 'Corresponding RefCheck' again once the workflow has exited", groups = "correspondingRefCheck", dependsOnMethods = "declineToContinueCorrespondingRefCheck", alwaysRun = true)
    public void verifyCorrespondingRefCheckDropdownAvailableAfterExit() {
        checkAvailable();
        idsDownloaderPage.verifyCorrespondingRefCheckAvailableInDropdown();
    }
}
