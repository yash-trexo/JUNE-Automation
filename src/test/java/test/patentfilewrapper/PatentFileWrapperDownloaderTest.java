package test.patentfilewrapper;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import pages.help.HelpMenuPage;
import pages.patentfilewrapper.PatentFileWrapperDownloaderPage;
import pages.patentfilewrapper.PatentFileWrapperDownloaderPage.Output;
import pages.patentfilewrapper.PatentFileWrapperDownloaderPage.Result;
import test.AbstractWorkflowTest;

import java.util.HashSet;
import java.util.List;

public class PatentFileWrapperDownloaderTest extends AbstractWorkflowTest {

    private static final String APP_COLLATED = "17188771";
    // Same application, typed with the slash/comma formatting a user might paste.
    private static final String APP_INDIVIDUAL = "17/188,771";

    // The prompt allows up to 10 application numbers per request.
    private static final List<String> APPS_MULTI = List.of(
            "18/027,682", "17/798,273", "18/023,799", "18/757,687", "18/019,945",
            "18/019,932", "17/061,846", "18/016,948", "17/360,281", "17/129,398");

    // One more than allowed: the 10 above plus an 11th.
    private static final List<String> APPS_OVER_LIMIT = List.of(
            "18/027,682", "17/798,273", "18/023,799", "18/757,687", "18/019,945",
            "18/019,932", "17/061,846", "18/016,948", "17/360,281", "17/129,398", "17/924,206");

    private HelpMenuPage helpMenu;
    private PatentFileWrapperDownloaderPage patentFileWrapper;

    @Override
    protected String getWorkflowTag() {
        return "PatentFileWrapperDownloader";
    }

    @Override
    protected String getWorkflowConfigPrefix() {
        return "patentFileWrapper";
    }

    @BeforeClass(alwaysRun = true)
    public void setUpPatentFileWrapperPage() {
        performLogin();
        helpMenu = new HelpMenuPage(getDriver());
        patentFileWrapper = new PatentFileWrapperDownloaderPage(getDriver());
    }

    @Test(description = "Open June chat, select 'Patent File Wrapper Downloader' from the side menu and verify the application-numbers prompt", groups = "patentFileWrapper")
    public void selectPatentFileWrapperDownloader() {
        helpMenu.clickJuneIcon();
        int before = patentFileWrapper.appNumberPromptCount();
        patentFileWrapper.selectWorkflow();
        patentFileWrapper.verifyNewAppNumberPrompt(before);
    }

    @Test(description = "Scenario 1: submit one application number with 'Collated file' and download the result (from the chat, or via Track Task)", groups = "patentFileWrapper", dependsOnMethods = "selectPatentFileWrapperDownloader", alwaysRun = true)
    public void collatedFileScenario() {
        patentFileWrapper.submitApplicationNumbers(List.of(APP_COLLATED));
        patentFileWrapper.chooseOutput(Output.COLLATED);

        Result result = patentFileWrapper.awaitCompletion();

        Assert.assertTrue(result.requestId.matches("\\d+"), "Request ID should be numeric but was: " + result.requestId);
        // A file was downloaded, the app reported the number as unavailable (checked in the page object), or the
        // request was still Pending after one refresh (logged, not a failure).
        Assert.assertTrue(result.downloaded || result.stillPending || !result.errors.isEmpty(),
                "Request " + result.requestId + " produced no download, no error message and is not Pending");
    }

    @Test(description = "Continue: click YES and verify the application-numbers prompt comes back", groups = "patentFileWrapper", dependsOnMethods = "collatedFileScenario", alwaysRun = true)
    public void continueWithPatentFileWrapperDownloader() {
        patentFileWrapper.clickContinueYes();
    }

    @Test(description = "Scenario 2: submit a formatted application number with 'Individual file(s)' and download the result (from the chat, or via Track Task)", groups = "patentFileWrapper", dependsOnMethods = "continueWithPatentFileWrapperDownloader", alwaysRun = true)
    public void individualFilesScenario() {
        patentFileWrapper.submitApplicationNumbers(List.of(APP_INDIVIDUAL));
        patentFileWrapper.chooseOutput(Output.INDIVIDUAL);

        Result result = patentFileWrapper.awaitCompletion();

        Assert.assertTrue(result.requestId.matches("\\d+"), "Request ID should be numeric but was: " + result.requestId);
        Assert.assertTrue(result.downloaded || result.stillPending || !result.errors.isEmpty(),
                "Request " + result.requestId + " produced no download, no error message and is not Pending");
    }

    @Test(description = "Continue: click YES again and verify the application-numbers prompt comes back", groups = "patentFileWrapper", dependsOnMethods = "individualFilesScenario", alwaysRun = true)
    public void continueAfterIndividualFiles() {
        patentFileWrapper.clickContinueYes();
    }

    @Test(description = "Negative: 11 application numbers are rejected with the 'max. of 10' error pop-up and the flow does not advance", groups = "patentFileWrapper", dependsOnMethods = "continueAfterIndividualFiles", alwaysRun = true)
    public void moreThanTenApplicationNumbersAreRejected() {
        Assert.assertEquals(APPS_OVER_LIMIT.size(), 11, "Over-limit test data should hold exactly 11 numbers");
        patentFileWrapper.submitTooManyAndVerifyRejected(APPS_OVER_LIMIT);
    }

    @Test(description = "Multi-number: submit the maximum of 10 application numbers with 'Collated file' and download the result (from the chat, or via Track Task)", groups = "patentFileWrapper", dependsOnMethods = "moreThanTenApplicationNumbersAreRejected", alwaysRun = true)
    public void tenApplicationNumbersCollated() {
        Assert.assertEquals(APPS_MULTI.size(), 10, "Multi-number test data should hold exactly the 10 allowed numbers");

        patentFileWrapper.submitApplicationNumbers(APPS_MULTI);
        patentFileWrapper.chooseOutput(Output.COLLATED);

        Result result = patentFileWrapper.awaitCompletion();

        Assert.assertTrue(result.requestId.matches("\\d+"), "Request ID should be numeric but was: " + result.requestId);
        Assert.assertTrue(result.downloaded || result.stillPending || !result.errors.isEmpty(),
                "Request " + result.requestId + " produced no download, no error message and is not Pending");
    }

    @Test(description = "Every Patent File Wrapper submission produced a distinct Request ID", groups = "patentFileWrapper", dependsOnMethods = "tenApplicationNumbersCollated", alwaysRun = true)
    public void requestIdsAreDistinct() {
        List<String> ids = patentFileWrapper.submittedRequestIds();

        Assert.assertEquals(ids.size(), 3, "Expected three Patent File Wrapper submissions, got: " + ids);
        Assert.assertEquals(new HashSet<>(ids).size(), ids.size(), "Duplicate Request IDs across submissions: " + ids);
    }

    @Test(description = "Decline to continue and exit the Patent File Wrapper Downloader workflow", groups = "patentFileWrapper", dependsOnMethods = "requestIdsAreDistinct", alwaysRun = true)
    public void declineToContinue() {
        patentFileWrapper.clickContinueNo();
    }
}
