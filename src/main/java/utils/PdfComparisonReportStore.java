package utils;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central thread-safe reporting repository for Document Generation PDF comparison results.
 * Manages PDF-level and placeholder-level validation data and renders structured Extent Report sections
 * segmented cleanly by Intent without hardcoded conditionals.
 *
 * @author Yash Shrivastava
 */
public final class PdfComparisonReportStore {

	private static final List<PdfScenarioResult> RESULTS = Collections.synchronizedList(new ArrayList<>());

	private PdfComparisonReportStore() {
	}

	public static synchronized void clear() {
		RESULTS.clear();
	}

	public static synchronized void record(PdfScenarioResult result) {
		RESULTS.add(result);
	}

	public static synchronized List<PdfScenarioResult> getResults() {
		return new ArrayList<>(RESULTS);
	}

	public static synchronized boolean hasFailures() {
		return RESULTS.stream().anyMatch(r -> !r.isMatch());
	}

	public static synchronized String buildEmailSummary() {
		if (RESULTS.isEmpty()) {
			return "";
		}

		// Group scenarios strictly by Workflow Key
		Map<String, List<PdfScenarioResult>> byWorkflow = new LinkedHashMap<>();
		for (PdfScenarioResult r : RESULTS) {
			byWorkflow.computeIfAbsent(r.getWorkflowKey(), k -> new ArrayList<>()).add(r);
		}

		StringBuilder summary = new StringBuilder();

		for (Map.Entry<String, List<PdfScenarioResult>> entry : byWorkflow.entrySet()) {
			String wfKey = entry.getKey();
			List<PdfScenarioResult> scenarios = entry.getValue();
			String intentName = scenarios.get(0).getIntentName();
			boolean allMatch = scenarios.stream().allMatch(PdfScenarioResult::isMatch);

			long passed = scenarios.stream().filter(PdfScenarioResult::isMatch).count();
			long failed = scenarios.size() - passed;

			summary.append("========================================\n");
			summary.append("📄 ").append(intentName.toUpperCase()).append(" VALIDATION SUMMARY\n");
			summary.append("========================================\n\n");
			summary.append("Intent/Workflow: ").append(intentName).append(" (").append(wfKey).append(")\n");
			summary.append("  • Status: ").append(allMatch ? "✅ PASSED" : "❌ FAILED").append("\n");
			summary.append("  • Total Scenarios Compared: ").append(scenarios.size()).append("\n");
			summary.append("  • Successful Scenarios: ").append(passed).append("\n");
			summary.append("  • Failed Scenarios: ").append(failed).append("\n\n");

			summary.append("Detailed Scenario Comparisons:\n");
			for (PdfScenarioResult r : scenarios) {
				String statusStr;
				if (r.getFailureReason() != null && r.getFailureReason().startsWith("NOT APPLIED")) {
					String details = r.getFailureReason().replace("NOT APPLIED", "").replace("(", "").replace(")", "").trim();
					statusStr = "NOT APPLIED (" + details + ")";
				} else if (r.getFailureReason() != null && r.getFailureReason().startsWith("Execution Failed")) {
					statusStr = "❌ " + r.getFailureReason();
				} else {
					statusStr = (r.isMatch() ? "✅ PASS" : "❌ FAIL")
							+ " | Matched Files: " + r.getMatchedFiles() + "/" + r.getTotalFiles()
							+ " | Matched Placeholders: " + r.getMatchedPlaceholders() + "/" + r.getTotalPlaceholders();
				}
				summary.append("  - ").append(r.getScenarioName()).append(" [ReqID: ").append(r.getRequestId() != null ? r.getRequestId() : "N/A").append("]: ")
						.append(statusStr)
						.append("\n");
				if (!r.isMatch() && r.getFailureReason() != null && !r.getFailureReason().isBlank() 
						&& !r.getFailureReason().startsWith("NOT APPLIED") && !r.getFailureReason().startsWith("Execution Failed")) {
					summary.append("    Reason: ").append(r.getFailureReason()).append("\n");
				}
			}
			summary.append("\n");
		}

		return summary.toString();
	}

	public static synchronized void addPdfValidationSection(ExtentReports extent) {
		if (RESULTS.isEmpty()) {
			return;
		}

		// Group scenarios strictly by Workflow Key
		Map<String, List<PdfScenarioResult>> byWorkflow = new LinkedHashMap<>();
		for (PdfScenarioResult r : RESULTS) {
			byWorkflow.computeIfAbsent(r.getWorkflowKey(), k -> new ArrayList<>()).add(r);
		}

		for (Map.Entry<String, List<PdfScenarioResult>> entry : byWorkflow.entrySet()) {
			String wfKey = entry.getKey();
			List<PdfScenarioResult> scenarios = entry.getValue();
			String intentName = scenarios.get(0).getIntentName();

			String sectionTitle = "Centralized " + intentName + " PDF Comparison & Validation Results";
			String nodeTitle = intentName + " Verification Summary";
			String overallLabel = "Overall " + intentName + " Validation";

			ExtentTest section = extent.createTest(sectionTitle);
			boolean allPass = scenarios.stream().allMatch(PdfScenarioResult::isMatch);
			String overallBadge = allPass
					? "<span style='background-color:#d4edda; color:#155724; padding:6px 14px; border-radius:20px; font-weight:bold; font-size:12px; border:1px solid #c3e6cb;'>✅ PASSED</span>"
					: "<span style='background-color:#f8d7da; color:#721c24; padding:6px 14px; border-radius:20px; font-weight:bold; font-size:12px; border:1px solid #f5c6cb;'>❌ FAILED</span>";

			int totalScenarios = scenarios.size();
			long passedScenarios = scenarios.stream().filter(PdfScenarioResult::isMatch).count();
			long failedScenarios = totalScenarios - passedScenarios;
			int totalPdfs = scenarios.stream().mapToInt(PdfScenarioResult::getTotalFiles).sum();
			int totalMatchedPdfs = scenarios.stream().mapToInt(PdfScenarioResult::getMatchedFiles).sum();
			int totalPlaceholders = scenarios.stream().mapToInt(PdfScenarioResult::getTotalPlaceholders).sum();
			int totalMatchedPlaceholders = scenarios.stream().mapToInt(PdfScenarioResult::getMatchedPlaceholders).sum();
			int totalMismatchedPlaceholders = scenarios.stream().mapToInt(PdfScenarioResult::getMismatchedPlaceholders).sum();

			ExtentTest node = section.createNode(nodeTitle);

			StringBuilder html = new StringBuilder();
			html.append("<div style='font-family:\"Segoe UI\",Arial,sans-serif; margin:10px 0;'>");

			// Executive Summary Table
			html.append("<table style='width:100%; border-collapse:collapse; margin-bottom:20px; font-size:13px; box-shadow:0 1px 3px rgba(0,0,0,0.1); border-radius:4px; overflow:hidden;'>");
			html.append("<tr style='background-color:#f8f9fa; border-bottom:2px solid #dee2e6;'>");
			html.append("<th style='padding:10px 14px; text-align:left; width:260px; color:#495057;'>Metric / Property</th>");
			html.append("<th style='padding:10px 14px; text-align:left; color:#495057;'>Execution Summary</th>");
			html.append("</tr>");

			html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
			html.append("<td style='padding:8px 14px; font-weight:bold; color:#6c757d;'>").append(overallLabel).append("</td>");
			html.append("<td style='padding:8px 14px;'>").append(overallBadge).append("</td>");
			html.append("</tr>");

			html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
			html.append("<td style='padding:8px 14px; font-weight:bold; color:#6c757d;'>Scenarios Verified</td>");
			html.append("<td style='padding:8px 14px; color:#212529;'><b>").append(totalScenarios).append("</b> (Passed: <span style='color:green;'>").append(passedScenarios).append("</span>, Failed: <span style='color:red;'>").append(failedScenarios).append("</span>)</td>");
			html.append("</tr>");

			html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
			html.append("<td style='padding:8px 14px; font-weight:bold; color:#6c757d;'>Total PDF Files Processed</td>");
			html.append("<td style='padding:8px 14px; color:#212529;'><b>").append(totalPdfs).append("</b> (Matched: <span style='color:green;'>").append(totalMatchedPdfs).append("</span>, Mismatched: <span style='color:red;'>").append(totalPdfs - totalMatchedPdfs).append("</span>)</td>");
			html.append("</tr>");

			html.append("<tr style='border-bottom:1px solid #dee2e6;'>");
			html.append("<td style='padding:8px 14px; font-weight:bold; color:#6c757d;'>Total Placeholders Verified</td>");
			html.append("<td style='padding:8px 14px; color:#212529;'><b>").append(totalPlaceholders).append("</b> (Matched: <span style='color:green;'>").append(totalMatchedPlaceholders).append("</span>, Mismatched: <span style='color:").append(totalMismatchedPlaceholders > 0 ? "red" : "#28a745").append("; font-weight:bold;'>").append(totalMismatchedPlaceholders).append("</span>)</td>");
			html.append("</tr>");

			html.append("</table>");

			// Scenario Summary Table
			html.append("<h4 style='color:#333; margin-top:20px; margin-bottom:8px;'>Scenario-Level Comparison Matrix</h4>");
			html.append("<table style='width:100%; border-collapse:collapse; font-size:12px; margin-bottom:20px; box-shadow:0 1px 3px rgba(0,0,0,0.08);'>");
			html.append("<tr style='background-color:#e9ecef; border-bottom:2px solid #dee2e6; font-weight:bold;'>");
			html.append("<th style='padding:8px; width:28%;'>Scenario</th>");
			html.append("<th style='padding:8px; width:14%;'>Request ID</th>");
			html.append("<th style='padding:8px; width:12%;'>PDF Files</th>");
			html.append("<th style='padding:8px; width:14%;'>Placeholders</th>");
			html.append("<th style='padding:8px; width:12%;'>Status</th>");
			html.append("<th style='padding:8px; width:20%;'>Details / Discrepancies</th>");
			html.append("</tr>");

			for (PdfScenarioResult sc : scenarios) {
				String scBadge;
				if (sc.getFailureReason() != null && sc.getFailureReason().startsWith("NOT APPLIED")) {
					scBadge = "<span style='background-color:#e9ecef; color:#495057; padding:3px 8px; border-radius:12px; font-weight:bold; font-size:11px;'>NOT APPLIED</span>";
				} else if (sc.getFailureReason() != null && sc.getFailureReason().startsWith("Execution Failed")) {
					scBadge = "<span style='background-color:#f8d7da; color:#721c24; padding:3px 8px; border-radius:12px; font-weight:bold; font-size:11px;'>FAILED</span>";
				} else {
					scBadge = sc.isMatch()
							? "<span style='background-color:#d4edda; color:#155724; padding:3px 8px; border-radius:12px; font-weight:bold; font-size:11px;'>MATCH</span>"
							: "<span style='background-color:#f8d7da; color:#721c24; padding:3px 8px; border-radius:12px; font-weight:bold; font-size:11px;'>MISMATCH</span>";
				}

				html.append("<tr style='border-bottom:1px solid #dee2e6; background-color:").append(sc.isMatch() ? "#ffffff" : "#fff8f8").append(";'>");
				html.append("<td style='padding:8px; font-weight:600;'>").append(sc.getScenarioName()).append("</td>");
				html.append("<td style='padding:8px; font-family:monospace;'>").append(sc.getRequestId() != null ? sc.getRequestId() : "-").append("</td>");
				html.append("<td style='padding:8px;'>").append(sc.getMatchedFiles()).append("/").append(sc.getTotalFiles()).append("</td>");
				html.append("<td style='padding:8px;'>").append(sc.getMatchedPlaceholders()).append("/").append(sc.getTotalPlaceholders()).append("</td>");
				html.append("<td style='padding:8px;'>").append(scBadge).append("</td>");
				html.append("<td style='padding:8px; color:").append(sc.isMatch() ? "#28a745" : "#721c24").append(";'>")
					.append(sc.isMatch() ? "All PDF files and placeholders matched expected baseline." : sc.getFailureReason())
					.append("</td>");
				html.append("</tr>");
			}
			html.append("</table>");

			// Detailed PDF & Placeholder Discrepancies
			html.append("<h4 style='color:#333; margin-top:20px; margin-bottom:8px;'>PDF & Placeholder Detailed Inspection</h4>");
			for (PdfScenarioResult sc : scenarios) {
				if (sc.getFailureReason() != null && (sc.getFailureReason().startsWith("NOT APPLIED") || sc.getFailureReason().startsWith("Execution Failed"))) {
					continue;
				}
				html.append("<div style='border:1px solid #e0e0e0; border-radius:6px; margin-bottom:15px; background:#fff; padding:12px;'>");
				html.append("<div style='font-size:14px; font-weight:bold; color:#1a237e; margin-bottom:8px;'>")
					.append(sc.getScenarioName())
					.append(" <span style='font-size:12px; font-weight:normal; color:#666;'>[Request ID: ").append(sc.getRequestId() != null ? sc.getRequestId() : "N/A").append("]</span>")
					.append("</div>");

				for (PdfFileResult fileRes : sc.getFileResults()) {
					String fileBadge = fileRes.isMatch()
							? "<span style='color:green; font-weight:bold;'>✔ MATCH</span>"
							: "<span style='color:red; font-weight:bold;'>✘ MISMATCH</span>";

					html.append("<div style='margin-left:10px; margin-top:8px; margin-bottom:6px; font-size:13px;'>");
					html.append("📄 <b>").append(fileRes.getFileName()).append("</b> — ").append(fileBadge);
					html.append(" (Pages: ").append(fileRes.getActualPages()).append("/").append(fileRes.getExpectedPages()).append(")");
					html.append("</div>");

					if (!fileRes.getPlaceholderComparisons().isEmpty()) {
						html.append("<table style='width:95%; margin-left:15px; margin-bottom:10px; border-collapse:collapse; font-size:11px;'>");
						html.append("<tr style='background-color:#f1f3f5; border-bottom:1px solid #ccc; font-weight:bold;'>");
						html.append("<td style='padding:5px; width:22%;'>Placeholder / Field</td>");
						html.append("<td style='padding:5px; width:8%;'>Page</td>");
						html.append("<td style='padding:5px; width:30%;'>Expected Value</td>");
						html.append("<td style='padding:5px; width:30%;'>Actual Value</td>");
						html.append("<td style='padding:5px; width:10%;'>Status</td>");
						html.append("</tr>");

						for (PlaceholderComparison pc : fileRes.getPlaceholderComparisons()) {
							String pcBadge = pc.isMatch()
									? "<span style='color:green; font-weight:bold;'>OK</span>"
									: "<span style='color:red; font-weight:bold;'>DIFF</span>";

							html.append("<tr style='border-bottom:1px solid #eee; background-color:").append(pc.isMatch() ? "#ffffff" : "#fff2f2").append(";'>");
							html.append("<td style='padding:5px; font-weight:600;'>").append(pc.getPlaceholderName()).append("</td>");
							html.append("<td style='padding:5px;'>").append(pc.getPageNumber() > 0 ? "P." + pc.getPageNumber() : "All").append("</td>");
							html.append("<td style='padding:5px; word-break:break-word; color:#495057;'>").append(escapeHtml(pc.getExpectedValue())).append("</td>");
							html.append("<td style='padding:5px; word-break:break-word; color:#212529;'>").append(escapeHtml(pc.getActualValue())).append("</td>");
							html.append("<td style='padding:5px;'>").append(pcBadge).append("</td>");
							html.append("</tr>");
						}
						html.append("</table>");
					}

					if (!fileRes.getDiscrepancies().isEmpty()) {
						html.append("<div style='margin-left:15px; color:#c92a2a; font-size:12px; margin-bottom:8px;'>");
						html.append("<b>Discrepancies:</b><br/>");
						for (String d : fileRes.getDiscrepancies()) {
							html.append(" • ").append(escapeHtml(d)).append("<br/>");
						}
						html.append("</div>");
					}
				}
				html.append("</div>");
			}

			html.append("</div>");

			if (allPass) {
				node.pass(html.toString());
			} else {
				node.fail(html.toString());
			}
		}
	}

	private static String escapeHtml(String text) {
		if (text == null) return "<span style='color:#999;'>[empty/null]</span>";
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	// ──────────────────────────────────────────────────────────
	//  Data Models
	// ──────────────────────────────────────────────────────────

	public static class PdfScenarioResult {
		private final String workflowKey;
		private final String intentName;
		private final String scenarioKey;
		private final String scenarioName;
		private final String requestId;
		private final Path expectedZipPath;
		private final Path actualZipPath;
		private final boolean match;
		private final int totalFiles;
		private final int matchedFiles;
		private final int totalPlaceholders;
		private final int matchedPlaceholders;
		private final int mismatchedPlaceholders;
		private final List<PdfFileResult> fileResults;
		private final String failureReason;
		private final Path reportPath;

		public PdfScenarioResult(String workflowKey, String intentName, String scenarioKey, String scenarioName, String requestId, Path expectedZipPath,
				Path actualZipPath, boolean match, int totalFiles, int matchedFiles, int totalPlaceholders,
				int matchedPlaceholders, int mismatchedPlaceholders, List<PdfFileResult> fileResults,
				String failureReason, Path reportPath) {
			this.workflowKey = workflowKey != null && !workflowKey.isBlank() 
					? workflowKey 
					: WorkflowRegistry.mapClassNameToWorkflowKey(scenarioName != null ? scenarioName : scenarioKey);
			this.intentName = intentName != null && !intentName.isBlank() 
					? intentName 
					: WorkflowRegistry.resolveIntentName(this.workflowKey, "Document Generation");
			this.scenarioKey = scenarioKey;
			this.scenarioName = scenarioName;
			this.requestId = requestId;
			this.expectedZipPath = expectedZipPath;
			this.actualZipPath = actualZipPath;
			this.match = match;
			this.totalFiles = totalFiles;
			this.matchedFiles = matchedFiles;
			this.totalPlaceholders = totalPlaceholders;
			this.matchedPlaceholders = matchedPlaceholders;
			this.mismatchedPlaceholders = mismatchedPlaceholders;
			this.fileResults = fileResults != null ? fileResults : new ArrayList<>();
			this.failureReason = failureReason != null ? failureReason : "";
			this.reportPath = reportPath;
		}

		public PdfScenarioResult(String scenarioKey, String scenarioName, String requestId, Path expectedZipPath,
				Path actualZipPath, boolean match, int totalFiles, int matchedFiles, int totalPlaceholders,
				int matchedPlaceholders, int mismatchedPlaceholders, List<PdfFileResult> fileResults,
				String failureReason, Path reportPath) {
			this(null, null, scenarioKey, scenarioName, requestId, expectedZipPath, actualZipPath, match,
					totalFiles, matchedFiles, totalPlaceholders, matchedPlaceholders, mismatchedPlaceholders,
					fileResults, failureReason, reportPath);
		}

		public String getWorkflowKey() { return workflowKey; }
		public String getIntentName() { return intentName; }
		public String getScenarioKey() { return scenarioKey; }
		public String getScenarioName() { return scenarioName; }
		public String getRequestId() { return requestId; }
		public Path getExpectedZipPath() { return expectedZipPath; }
		public Path getActualZipPath() { return actualZipPath; }
		public boolean isMatch() { return match; }
		public int getTotalFiles() { return totalFiles; }
		public int getMatchedFiles() { return matchedFiles; }
		public int getTotalPlaceholders() { return totalPlaceholders; }
		public int getMatchedPlaceholders() { return matchedPlaceholders; }
		public int getMismatchedPlaceholders() { return mismatchedPlaceholders; }
		public List<PdfFileResult> getFileResults() { return fileResults; }
		public String getFailureReason() { return failureReason; }
		public Path getReportPath() { return reportPath; }
	}

	public static class PdfFileResult {
		private final String fileName;
		private final boolean match;
		private final int expectedPages;
		private final int actualPages;
		private final List<PlaceholderComparison> placeholderComparisons;
		private final List<String> discrepancies;

		public PdfFileResult(String fileName, boolean match, int expectedPages, int actualPages,
				List<PlaceholderComparison> placeholderComparisons, List<String> discrepancies) {
			this.fileName = fileName;
			this.match = match;
			this.expectedPages = expectedPages;
			this.actualPages = actualPages;
			this.placeholderComparisons = placeholderComparisons != null ? placeholderComparisons : new ArrayList<>();
			this.discrepancies = discrepancies != null ? discrepancies : new ArrayList<>();
		}

		public String getFileName() { return fileName; }
		public boolean isMatch() { return match; }
		public int getExpectedPages() { return expectedPages; }
		public int getActualPages() { return actualPages; }
		public List<PlaceholderComparison> getPlaceholderComparisons() { return placeholderComparisons; }
		public List<String> getDiscrepancies() { return discrepancies; }
	}

	public static class PlaceholderComparison {
		private final String placeholderName;
		private final int pageNumber;
		private final String expectedValue;
		private final String actualValue;
		private final boolean match;
		private final String notes;

		public PlaceholderComparison(String placeholderName, int pageNumber, String expectedValue,
				String actualValue, boolean match, String notes) {
			this.placeholderName = placeholderName;
			this.pageNumber = pageNumber;
			this.expectedValue = expectedValue;
			this.actualValue = actualValue;
			this.match = match;
			this.notes = notes != null ? notes : "";
		}

		public String getPlaceholderName() { return placeholderName; }
		public int getPageNumber() { return pageNumber; }
		public String getExpectedValue() { return expectedValue; }
		public String getActualValue() { return actualValue; }
		public boolean isMatch() { return match; }
		public String getNotes() { return notes; }
	}
}
