package test;

import com.aventstack.extentreports.ExtentReports;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import utils.PdfComparisonEngine;
import utils.PdfComparisonReportStore;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Unit & integration tests for PdfComparisonEngine and PdfComparisonReportStore.
 * Validates ZIP unpacking, PDF parsing, placeholder comparison, and reporting.
 *
 * @author Yash Shrivastava
 */
public class PdfComparisonTest {

	private Path baselineZip;
	private Path tempDir;

	@BeforeClass
	public void setUp() throws IOException {
		tempDir = Files.createTempDirectory("pdf_comp_test");
		Path sourceZip = Paths.get("source", "Document Generation", "37 CFR", "37 CFR Valid inputs with signature.zip");
		Assert.assertTrue(Files.exists(sourceZip), "Reference baseline ZIP must exist for tests: " + sourceZip);
		baselineZip = sourceZip;
	}

	@Test(priority = 1, description = "Verify identical baseline ZIP comparison yields 100% match")
	public void testIdenticalZipComparison() throws IOException {
		PdfComparisonReportStore.clear();

		Path outputDir = tempDir.resolve("run1");
		Files.createDirectories(outputDir);

		PdfComparisonReportStore.PdfScenarioResult result = PdfComparisonEngine.compareScenario(
				"valid-with-sig",
				"37 CFR Valid inputs with signature",
				"REQ-TEST-12345",
				baselineZip,
				baselineZip,
				outputDir
		);

		Assert.assertNotNull(result, "Scenario result must not be null");
		Assert.assertTrue(result.isMatch(), "Comparison of identical ZIP files must pass");
		Assert.assertEquals(result.getTotalFiles(), 3, "Expected 3 PDF files in baseline ZIP");
		Assert.assertEquals(result.getMatchedFiles(), 3, "All 3 PDF files must match");
		Assert.assertTrue(result.getTotalPlaceholders() > 0, "Placeholders must be extracted");
		Assert.assertEquals(result.getMismatchedPlaceholders(), 0, "Zero placeholder mismatches expected");
		Assert.assertNotNull(result.getReportPath(), "HTML report must be generated");
		Assert.assertTrue(Files.exists(result.getReportPath()), "HTML report file must exist on disk");

		// Test Store integration
		Assert.assertFalse(PdfComparisonReportStore.hasFailures(), "Store should have no failures");
		String emailSummary = PdfComparisonReportStore.buildEmailSummary();
		Assert.assertTrue(emailSummary.contains("✅ PASSED"), "Email summary must report PASS");
		Assert.assertTrue(emailSummary.contains("37 CFR Valid inputs with signature"), "Email summary must list scenario");
	}

	@Test(priority = 2, description = "Verify POA with 1.46 folder structure comparison yields 100% match")
	public void testPoaFolderStructureComparison() throws IOException {
		Path poaZip = Paths.get("source", "Document Generation", "37 CFR",
				"37 CFR POA With GPOA Attachment (1.46 = Yes, With Signature).zip");
		Assert.assertTrue(Files.exists(poaZip), "Reference baseline POA ZIP must exist");

		Path outputDir = tempDir.resolve("run2");
		Files.createDirectories(outputDir);

		PdfComparisonReportStore.PdfScenarioResult result = PdfComparisonEngine.compareScenario(
				"poa-with-gpoa-146-yes-with-sig",
				"37 CFR POA With GPOA Attachment (1.46 = Yes, With Signature)",
				"REQ-POA-98765",
				poaZip,
				poaZip,
				outputDir
		);

		Assert.assertNotNull(result, "Scenario result must not be null");
		Assert.assertTrue(result.isMatch(), "Comparison of identical POA ZIP files must pass");
		Assert.assertEquals(result.getTotalFiles(), 6, "Expected 6 PDF files across application subdirectories");
		Assert.assertEquals(result.getMatchedFiles(), 6, "All 6 PDF files must match");
		Assert.assertTrue(result.getTotalPlaceholders() > 0, "Placeholders must be extracted from 1.46 and POA forms");
		Assert.assertEquals(result.getMismatchedPlaceholders(), 0, "Zero placeholder mismatches expected");
	}

	@Test(priority = 3, description = "Verify mismatch detection when comparing different scenario ZIPs")
	public void testMismatchDetection() throws IOException {
		Path zipA = Paths.get("source", "Document Generation", "37 CFR", "37 CFR Valid inputs with signature.zip");
		Path zipB = Paths.get("source", "Document Generation", "37 CFR", "37 CFR Valid inputs without signature.zip");

		Path outputDir = tempDir.resolve("run3");
		Files.createDirectories(outputDir);

		PdfComparisonReportStore.PdfScenarioResult result = PdfComparisonEngine.compareScenario(
				"test-mismatch-sig",
				"37 CFR Signature Mismatch Test",
				"REQ-MISMATCH-111",
				zipA,
				zipB,
				outputDir
		);

		Assert.assertNotNull(result, "Scenario result must not be null");
		// zipA is signed, zipB is unsigned, so signature placeholder should differ!
		Assert.assertFalse(result.isMatch(), "Comparison of signed vs unsigned ZIPs must report mismatch");
		Assert.assertTrue(result.getMismatchedPlaceholders() > 0, "Signature differences must be caught");
		Assert.assertTrue(result.getFailureReason().contains("Signature") || result.getFailureReason().contains("mismatch"),
				"Failure reason must describe the signature mismatch");
	}

	@Test(priority = 4, description = "Verify Extent Report section rendering with PDF comparison results")
	public void testExtentReportSectionRendering() {
		ExtentReports extent = new ExtentReports();
		// Should attach node and pass without exception
		PdfComparisonReportStore.addPdfValidationSection(extent);
		Assert.assertTrue(PdfComparisonReportStore.getResults().size() > 0, "Store should contain results from earlier tests");
	}
}
