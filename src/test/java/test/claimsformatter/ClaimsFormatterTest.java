package test.claimsformatter;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import pages.claimsformatter.ClaimsFormatterPage;
import pages.help.HelpMenuPage;
import test.AbstractWorkflowTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;

public class ClaimsFormatterTest extends AbstractWorkflowTest {

    // Local fixtures: the two claims DOCX files used for manual testing.
    private static final Path FIXTURE_ANNOTATIONS = Paths.get("source", "ClaimsFormatter", "claims_annotations.docx").toAbsolutePath();
    private static final Path FIXTURE_STANDARD_CHECKS = Paths.get("source", "ClaimsFormatter", "claims_standard_checks.docx").toAbsolutePath();

    private HelpMenuPage helpMenu;
    private ClaimsFormatterPage claimsFormatter;

    @Override
    protected String getWorkflowTag() {
        return "ClaimsFormatter";
    }

    @Override
    protected String getWorkflowConfigPrefix() {
        return "claimsFormatter";
    }

    @BeforeClass(alwaysRun = true)
    public void setUpClaimsFormatterPage() {
        performLogin();
        helpMenu = new HelpMenuPage(getDriver());
        claimsFormatter = new ClaimsFormatterPage(getDriver());
    }

    @Test(description = "Open June chat, select 'Claims Formatter' from the side menu and verify the upload prompt", groups = "claimsFormatter")
    public void selectClaimsFormatter() {
        Assert.assertTrue(Files.isRegularFile(FIXTURE_ANNOTATIONS), "Fixture is missing: " + FIXTURE_ANNOTATIONS);
        Assert.assertTrue(Files.isRegularFile(FIXTURE_STANDARD_CHECKS), "Fixture is missing: " + FIXTURE_STANDARD_CHECKS);

        helpMenu.clickJuneIcon();
        int before = claimsFormatter.uploadPromptCount();
        claimsFormatter.selectWorkflow();
        claimsFormatter.verifyNewUploadPrompt(before);
    }

    @Test(description = "Negative: two DOCX files in one submission are rejected with 'Please upload only one DOCX file.'", groups = "claimsFormatter", dependsOnMethods = "selectClaimsFormatter", alwaysRun = true)
    public void multipleFilesAreRejected() {
        claimsFormatter.attachMultipleAndSubmit(List.of(FIXTURE_ANNOTATIONS, FIXTURE_STANDARD_CHECKS));
        claimsFormatter.verifyMultiFileRejectedAndDismiss();
    }

    @Test(description = "Upload the first claims DOCX and download the formatted result", groups = "claimsFormatter", dependsOnMethods = "multipleFilesAreRejected", alwaysRun = true)
    public void formatFirstDocument() {
        claimsFormatter.uploadAndSubmit(FIXTURE_ANNOTATIONS);

        String requestId = claimsFormatter.awaitCompletionAndDownload(FIXTURE_ANNOTATIONS);

        Assert.assertTrue(requestId.matches("\\d+"), "Request ID should be numeric but was: " + requestId);
    }

    @Test(description = "Continue: upload the second claims DOCX and download the formatted result", groups = "claimsFormatter", dependsOnMethods = "formatFirstDocument", alwaysRun = true)
    public void continueAndFormatSecondDocument() {
        claimsFormatter.clickContinueYes();

        claimsFormatter.uploadAndSubmit(FIXTURE_STANDARD_CHECKS);

        claimsFormatter.awaitCompletionAndDownload(FIXTURE_STANDARD_CHECKS);
    }

    @Test(description = "Every Claims Formatter submission produced a distinct Request ID", groups = "claimsFormatter", dependsOnMethods = "continueAndFormatSecondDocument", alwaysRun = true)
    public void requestIdsAreDistinct() {
        List<String> ids = claimsFormatter.submittedRequestIds();

        Assert.assertEquals(ids.size(), 2, "Expected two Claims Formatter submissions, got: " + ids);
        Assert.assertEquals(new HashSet<>(ids).size(), ids.size(), "Duplicate Request IDs across submissions: " + ids);
    }

    @Test(description = "Decline to continue and exit the Claims Formatter workflow", groups = "claimsFormatter", dependsOnMethods = "requestIdsAreDistinct", alwaysRun = true)
    public void declineToContinue() {
        claimsFormatter.clickContinueNo();
    }
}
