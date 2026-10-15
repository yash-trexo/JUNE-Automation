package utils.api;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.text.PDFTextStripper;

import utils.Log;

/**
 * Dynamic Document Generation Verification Engine.
 * Implements a 3-Layer Verification Model for 37 CFR, POA, RCE, and correspondence address documents:
 *
 * <ol>
 *   <li><b>Layer 1 (Biblio Data)</b>: Validates extracted document attributes against the live/mock API response.</li>
 *   <li><b>Layer 2 (User Input Data)</b>: Validates user-entered form inputs against the explicit test payload.</li>
 *   <li><b>Layer 3 (Template Placeholders)</b>: Validates structural boilerplate & form fields against source reference templates.</li>
 * </ol>
 *
 * @author Yash Shrivastava
 */
public class DynamicDocGenVerificationEngine {

	public static class DocGenVerificationRequest {
		private final String intentName;
		private final String scenarioName;
		private final Path generatedPdf;
		private final Path referenceTemplatePdf;
		private final Map<String, Object> apiBiblioData;
		private final Map<String, String> userInputData;

		public DocGenVerificationRequest(String intentName, String scenarioName, Path generatedPdf,
				Path referenceTemplatePdf, Map<String, Object> apiBiblioData, Map<String, String> userInputData) {
			this.intentName = intentName;
			this.scenarioName = scenarioName;
			this.generatedPdf = generatedPdf;
			this.referenceTemplatePdf = referenceTemplatePdf;
			this.apiBiblioData = apiBiblioData != null ? apiBiblioData : Collections.emptyMap();
			this.userInputData = userInputData != null ? userInputData : Collections.emptyMap();
		}

		public String getIntentName() { return intentName; }
		public String getScenarioName() { return scenarioName; }
		public Path getGeneratedPdf() { return generatedPdf; }
		public Path getReferenceTemplatePdf() { return referenceTemplatePdf; }
		public Map<String, Object> getApiBiblioData() { return apiBiblioData; }
		public Map<String, String> getUserInputData() { return userInputData; }
	}

	public static class DocGenVerificationReport {
		private final String intentName;
		private final String scenarioName;
		private final boolean overallPass;
		private final int totalEvaluated;
		private final int matchedCount;
		private final int mismatchedCount;
		private final List<LayerResult> layerResults;
		private final List<String> discrepancies;

		public DocGenVerificationReport(String intentName, String scenarioName, boolean overallPass,
				int totalEvaluated, int matchedCount, int mismatchedCount,
				List<LayerResult> layerResults, List<String> discrepancies) {
			this.intentName = intentName;
			this.scenarioName = scenarioName;
			this.overallPass = overallPass;
			this.totalEvaluated = totalEvaluated;
			this.matchedCount = matchedCount;
			this.mismatchedCount = mismatchedCount;
			this.layerResults = layerResults;
			this.discrepancies = discrepancies;
		}

		public boolean isOverallPass() { return overallPass; }
		public int getTotalEvaluated() { return totalEvaluated; }
		public int getMatchedCount() { return matchedCount; }
		public int getMismatchedCount() { return mismatchedCount; }
		public List<LayerResult> getLayerResults() { return layerResults; }
		public List<String> getDiscrepancies() { return discrepancies; }

		public String getFormattedSummary() {
			StringBuilder sb = new StringBuilder();
			sb.append("====================================================================\n");
			sb.append(String.format(" DOCUMENT GENERATION VERIFICATION REPORT: %s\n", overallPass ? "PASSED [✓]" : "FAILED [✗]"));
			sb.append("====================================================================\n");
			sb.append(String.format(" Intent         : %s\n", intentName));
			sb.append(String.format(" Scenario       : %s\n", scenarioName));
			sb.append(String.format(" Total Checks   : %d (Matched: %d | Mismatched: %d)\n",
					totalEvaluated, matchedCount, mismatchedCount));
			sb.append("--------------------------------------------------------------------\n");
			for (LayerResult lr : layerResults) {
				sb.append(String.format(" ► %-25s: %s (%d checks, %d passed)\n",
						lr.layerName, lr.passed ? "PASS [✓]" : "FAIL [✗]", lr.evaluatedCount, lr.matchedCount));
			}
			if (!discrepancies.isEmpty()) {
				sb.append("--------------------------------------------------------------------\n");
				sb.append(String.format(" Detected Discrepancies (%d):\n", discrepancies.size()));
				for (String d : discrepancies) {
					sb.append("   ✗ ").append(d).append("\n");
				}
			}
			sb.append("====================================================================");
			return sb.toString();
		}
	}

	public static class LayerResult {
		private final String layerName;
		private final boolean passed;
		private final int evaluatedCount;
		private final int matchedCount;

		public LayerResult(String layerName, boolean passed, int evaluatedCount, int matchedCount) {
			this.layerName = layerName;
			this.passed = passed;
			this.evaluatedCount = evaluatedCount;
			this.matchedCount = matchedCount;
		}

		public String getLayerName() { return layerName; }
		public boolean isPassed() { return passed; }
		public int getEvaluatedCount() { return evaluatedCount; }
		public int getMatchedCount() { return matchedCount; }
	}

	/**
	 * Executes full 3-layer verification for a generated document.
	 */
	public static DocGenVerificationReport verifyDocument(DocGenVerificationRequest request) throws IOException {
		Log.info(String.format("[DocGenEngine] Starting 3-Layer Verification for [%s | %s]",
				request.getIntentName(), request.getScenarioName()));

		if (!Files.exists(request.getGeneratedPdf())) {
			throw new IllegalArgumentException("Generated PDF does not exist: " + request.getGeneratedPdf());
		}

		List<String> discrepancies = new ArrayList<>();
		List<LayerResult> layerResults = new ArrayList<>();

		// 1. Extract AcroForm and Full Text from Generated PDF
		Map<String, String> actFormFields = new LinkedHashMap<>();
		String actFullText = "";
		int actPageCount = 0;

		try (PDDocument doc = PDDocument.load(request.getGeneratedPdf().toFile())) {
			actPageCount = doc.getNumberOfPages();
			PDAcroForm acroForm = doc.getDocumentCatalog().getAcroForm();
			if (acroForm != null) {
				for (PDField field : acroForm.getFields()) {
					String val = field.getValueAsString();
					actFormFields.put(field.getFullyQualifiedName(), val != null ? val.trim() : "");
				}
			}
			PDFTextStripper stripper = new PDFTextStripper();
			actFullText = stripper.getText(doc);
		}

		int totalEvaluated = 0;
		int totalMatched = 0;

		// ─── Layer 1: Biblio Data Verification (vs API Response) ───────────
		int l1Evaluated = 0;
		int l1Matched = 0;
		if (!request.getApiBiblioData().isEmpty()) {
			for (Map.Entry<String, Object> entry : request.getApiBiblioData().entrySet()) {
				String key = entry.getKey();
				Object val = entry.getValue();
				if (val == null || val.toString().trim().isEmpty()) continue;

				String expectedVal = val.toString().trim();
				l1Evaluated++;

				// Check if value is present in AcroForm fields OR extracted text
				boolean foundInForm = actFormFields.values().stream().anyMatch(v -> ApiDataVerificationEngine.valuesMatch(v, expectedVal, false, true));
				boolean foundInText = actFullText.toLowerCase().contains(expectedVal.toLowerCase());

				if (foundInForm || foundInText) {
					l1Matched++;
				} else {
					discrepancies.add(String.format("[Layer 1 - Biblio API] Expected field '%s' with value '%s' was not found in generated PDF",
							key, expectedVal));
				}
			}
		}
		boolean l1Pass = l1Evaluated == 0 || l1Evaluated == l1Matched;
		layerResults.add(new LayerResult("Layer 1: Biblio (API)", l1Pass, l1Evaluated, l1Matched));
		totalEvaluated += l1Evaluated;
		totalMatched += l1Matched;

		// ─── Layer 2: User Input Data Verification (vs Test Payload) ───────
		int l2Evaluated = 0;
		int l2Matched = 0;
		if (!request.getUserInputData().isEmpty()) {
			for (Map.Entry<String, String> entry : request.getUserInputData().entrySet()) {
				String inputKey = entry.getKey();
				String expectedInputVal = entry.getValue();
				if (expectedInputVal == null || expectedInputVal.trim().isEmpty()) continue;

				l2Evaluated++;
				boolean foundInForm = actFormFields.values().stream().anyMatch(v -> ApiDataVerificationEngine.valuesMatch(v, expectedInputVal, false, true));
				boolean foundInText = actFullText.toLowerCase().contains(expectedInputVal.toLowerCase());

				if (foundInForm || foundInText) {
					l2Matched++;
				} else {
					discrepancies.add(String.format("[Layer 2 - User Input] Expected user input '%s' ('%s') was not reflected in generated PDF",
							inputKey, expectedInputVal));
				}
			}
		}
		boolean l2Pass = l2Evaluated == 0 || l2Evaluated == l2Matched;
		layerResults.add(new LayerResult("Layer 2: User Inputs", l2Pass, l2Evaluated, l2Matched));
		totalEvaluated += l2Evaluated;
		totalMatched += l2Matched;

		// ─── Layer 3: Template & Placeholder Resolution (vs Source File) ───
		int l3Evaluated = 0;
		int l3Matched = 0;
		if (request.getReferenceTemplatePdf() != null && Files.exists(request.getReferenceTemplatePdf())) {
			try (PDDocument refDoc = PDDocument.load(request.getReferenceTemplatePdf().toFile())) {
				int refPages = refDoc.getNumberOfPages();
				l3Evaluated++;
				if (actPageCount >= refPages) {
					l3Matched++;
				} else {
					discrepancies.add(String.format("[Layer 3 - Template] Generated PDF has %d pages, expected at least %d pages from template",
							actPageCount, refPages));
				}

				// Check template static anchor text
				PDFTextStripper stripper = new PDFTextStripper();
				stripper.setStartPage(1);
				stripper.setEndPage(1);
				String refFirstPageText = stripper.getText(refDoc);

				String[] sampleBoilerplateLines = refFirstPageText.split("\\r?\\n");
				int checkedBoilerplate = 0;
				for (String line : sampleBoilerplateLines) {
					String cleanLine = line.trim();
					if (cleanLine.length() > 20 && !cleanLine.matches(".*\\d{4,}.*")) { // static text line
						l3Evaluated++;
						checkedBoilerplate++;
						if (actFullText.contains(cleanLine)) {
							l3Matched++;
						} else {
							discrepancies.add(String.format("[Layer 3 - Template] Missing boilerplate text: '%s'",
									cleanLine.length() > 60 ? cleanLine.substring(0, 60) + "..." : cleanLine));
						}
						if (checkedBoilerplate >= 5) break;
					}
				}
			}
		}
		boolean l3Pass = l3Evaluated == 0 || l3Evaluated == l3Matched;
		layerResults.add(new LayerResult("Layer 3: Template Resolution", l3Pass, l3Evaluated, l3Matched));
		totalEvaluated += l3Evaluated;
		totalMatched += l3Matched;

		int totalMismatched = totalEvaluated - totalMatched;
		boolean overallPass = discrepancies.isEmpty() && totalMismatched == 0;

		DocGenVerificationReport report = new DocGenVerificationReport(
				request.getIntentName(), request.getScenarioName(), overallPass,
				totalEvaluated, totalMatched, totalMismatched, layerResults, discrepancies);

		Log.info(report.getFormattedSummary());
		return report;
	}
}
