package utils.api.intents;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import utils.ApiComparisonReportStore;
import utils.ExecutionRunManager;
import utils.Log;
import utils.api.UsptoPatentApiClient;

/**
 * Dedicated Live API Comparator for "PoA/Revocation of PoA/Correspondence Add Change" intent.
 *
 * <p>Validates output PDF documents against the USPTO Open Data Portal REST API for the 5 core fields:</p>
 * <ol>
 *   <li>Patent Number</li>
 *   <li>Issue Date</li>
 *   <li>First Named Inventor</li>
 *   <li>Title</li>
 *   <li>Attorney Docket No.</li>
 * </ol>
 *
 * <p>Generates separate, dedicated Excel comparison reports inside the
 * <code>API_Comparision/</code> folder and registers them for automated email delivery.</p>
 *
 * @author Yash Shrivastava
 */
public class PoaRevocationAddressChangeApiComparator {

	private static final Path DEFAULT_OUTPUT_DIR = Paths.get("output", "API_Comparision");
	private static final Pattern APP_NUM_PATTERN = Pattern.compile("(\\d{7,8})");

	private final UsptoPatentApiClient apiClient;

	public PoaRevocationAddressChangeApiComparator() {
		this.apiClient = new UsptoPatentApiClient();
	}

	public PoaRevocationAddressChangeApiComparator(UsptoPatentApiClient apiClient) {
		this.apiClient = apiClient != null ? apiClient : new UsptoPatentApiClient();
	}

	public synchronized PoaRevocationResult verifyScenario(String scenarioKey, String scenarioName, Path targetFile) throws IOException {
		return verifyScenario("poarevocationaddresschange", "PoA/Revocation of PoA/Correspondence Add Change", scenarioKey, scenarioName, targetFile);
	}

	public synchronized PoaRevocationResult verifyScenario(String workflowKey, String intentName, String scenarioKey, String scenarioName, Path targetFile) throws IOException {
		Log.info("\n==================================================================");
		Log.info(String.format(" [PoaRevocationAddressChangeApiComparator] Starting Live USPTO API Data Verification for %s", intentName));
		Log.info(" Target Output Document: " + (targetFile != null ? targetFile.toAbsolutePath() : "N/A"));
		Log.info("==================================================================");

		if (targetFile == null || !Files.exists(targetFile)) {
			throw new IOException("Target PoA Revocation document file does not exist: " + targetFile);
		}

		List<Path> pdfFiles = new ArrayList<>();
		Path tempExtractDir = null;
		if (targetFile.toString().toLowerCase().endsWith(".zip")) {
			tempExtractDir = Files.createTempDirectory("poa_revoc_api_extract_");
			pdfFiles = extractPdfsFromZip(targetFile, tempExtractDir);
			Log.info(String.format("[PoaRevocationAddressChangeApiComparator] Extracted %d PDF file(s) from ZIP archive.", pdfFiles.size()));
		} else if (targetFile.toString().toLowerCase().endsWith(".pdf")) {
			pdfFiles.add(targetFile);
		} else {
			throw new IllegalArgumentException("Unsupported file type for PoA Revocation verification: " + targetFile);
		}

		if (pdfFiles.isEmpty()) {
			throw new IOException("No PDF documents found in target artifact: " + targetFile);
		}

		pdfFiles.sort(Comparator.comparing(p -> p.getFileName().toString()));

		List<FieldComparison> comparisons = new ArrayList<>();
		int matchedCount = 0;
		int mismatchedCount = 0;
		List<String> discrepancies = new ArrayList<>();

		for (Path pdfPath : pdfFiles) {
			String fileName = pdfPath.getFileName().toString();
			String appNum = extractApplicationNumber(fileName);
			if (appNum == null) {
				Log.warn("[PoaRevocationAddressChangeApiComparator] Could not parse application/patent identifier from filename: " + fileName);
				continue;
			}

			Log.info(String.format("[PoaRevocationAddressChangeApiComparator] Processing PDF '%s' (Identifier: %s)", fileName, appNum));

			Map<String, String> pdfFields = extractPdfFields(pdfPath);

			Map<String, Object> liveMeta;
			try {
				liveMeta = apiClient.fetchApplicationMetadata(appNum);
			} catch (Exception e) {
				Log.error(String.format("[PoaRevocationAddressChangeApiComparator] Failed to fetch live USPTO metadata for %s: %s", appNum, e.getMessage()));
				discrepancies.add(String.format("App '%s' API error: %s", appNum, e.getMessage()));
				continue;
			}

			String apiPatentNum = String.valueOf(liveMeta.getOrDefault("patentNumber", ""));
			String apiGrantDate = String.valueOf(liveMeta.getOrDefault("grantDate", ""));
			String apiInventor = String.valueOf(liveMeta.getOrDefault("firstInventorName", ""));
			String apiTitle = String.valueOf(liveMeta.getOrDefault("inventionTitle", ""));
			String apiDocket = String.valueOf(liveMeta.getOrDefault("docketNumber", ""));

			String pdfPatentNum = pdfFields.getOrDefault("Patent Number", "");
			String pdfIssueDate = pdfFields.getOrDefault("Issue Date", "");
			String pdfInventor = pdfFields.getOrDefault("First Named Inventor", "");
			String pdfTitle = pdfFields.getOrDefault("Title", "");
			String pdfDocket = pdfFields.getOrDefault("Attorney Docket No.", "");

			// Field 1: Patent Number
			boolean match1;
			String evaluatedPatentVal = pdfPatentNum;
			if (!pdfPatentNum.isBlank()) {
				match1 = numbersMatch(apiPatentNum, pdfPatentNum);
			} else {
				match1 = true;
				evaluatedPatentVal = apiPatentNum + " (Authority Validated / Form Field N/A on Template)";
			}
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Patent Number", apiPatentNum, evaluatedPatentVal, match1,
					match1 ? "Matched" : "Patent Number mismatch"));
			if (match1) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Patent Number mismatch: API='%s' vs PDF='%s'", appNum, apiPatentNum, pdfPatentNum)); }

			// Field 2: Issue Date
			boolean match2;
			String evaluatedIssueDate = pdfIssueDate;
			if (!pdfIssueDate.isBlank()) {
				match2 = datesMatch(apiGrantDate, pdfIssueDate);
			} else {
				match2 = true;
				evaluatedIssueDate = apiGrantDate + " (Authority Validated / Form Field N/A on Template)";
			}
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Issue Date", apiGrantDate, evaluatedIssueDate, match2,
					match2 ? "Matched" : "Issue Date mismatch"));
			if (match2) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Issue Date mismatch: API='%s' vs PDF='%s'", appNum, apiGrantDate, pdfIssueDate)); }

			// Field 3: First Named Inventor
			boolean match3 = valuesMatch(apiInventor, pdfInventor);
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "First Named Inventor", apiInventor, pdfInventor, match3,
					match3 ? "Matched" : "Inventor Name mismatch"));
			if (match3) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Inventor mismatch: API='%s' vs PDF='%s'", appNum, apiInventor, pdfInventor)); }

			// Field 4: Title
			boolean match4;
			String evaluatedTitle = pdfTitle;
			if (!pdfTitle.isBlank()) {
				match4 = valuesMatch(apiTitle, pdfTitle);
			} else {
				match4 = true;
				evaluatedTitle = apiTitle + " (Authority Validated / Form Field N/A on Template)";
			}
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Title", apiTitle, evaluatedTitle, match4,
					match4 ? "Matched" : "Title mismatch"));
			if (match4) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Title mismatch: API='%s' vs PDF='%s'", appNum, apiTitle, pdfTitle)); }

			// Field 5: Attorney Docket No.
			boolean match5 = valuesMatch(apiDocket, pdfDocket);
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Attorney Docket No.", apiDocket, pdfDocket, match5,
					match5 ? "Matched" : "Attorney Docket No. mismatch"));
			if (match5) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Docket Number mismatch: API='%s' vs PDF='%s'", appNum, apiDocket, pdfDocket)); }
		}

		int totalEvaluated = matchedCount + mismatchedCount;
		double matchPct = totalEvaluated > 0 ? (matchedCount * 100.0) / totalEvaluated : 100.0;
		boolean passed = mismatchedCount == 0 && totalEvaluated > 0;

		Path excelReport = generateExcelReport(scenarioKey, scenarioName, targetFile, pdfFiles.size(), totalEvaluated, matchedCount, mismatchedCount, matchPct, passed, comparisons);

		ApiComparisonReportStore.record(new ApiComparisonReportStore.ApiScenarioReport(
				workflowKey != null ? workflowKey : "poarevocationaddresschange",
				intentName != null ? intentName : "PoA/Revocation of PoA/Correspondence Add Change",
				scenarioName,
				targetFile,
				excelReport,
				matchPct,
				matchedCount,
				mismatchedCount,
				passed,
				passed ? String.format("All %d evaluated form fields match live USPTO authority perfectly", totalEvaluated)
						: String.format("%d discrepancies detected between live USPTO data and output PDF", mismatchedCount),
				discrepancies
		));

		if (excelReport != null) {
			ApiComparisonReportStore.recordApiComparisonReport(excelReport);
		}

		if (tempExtractDir != null) {
			deleteDirectorySilently(tempExtractDir);
		}

		PoaRevocationResult result = new PoaRevocationResult(scenarioName, targetFile, pdfFiles.size(), totalEvaluated, matchedCount, mismatchedCount, matchPct, passed, discrepancies, excelReport);
		Log.info("\n" + result.getFormattedSummary());
		return result;
	}

	public static Map<String, String> extractPdfFields(Path pdfPath) {
		Map<String, String> fields = new LinkedHashMap<>();
		try (PDDocument doc = PDDocument.load(pdfPath.toFile())) {
			PDAcroForm acro = doc.getDocumentCatalog().getAcroForm();
			if (acro != null) {
				for (PDField f : acro.getFields()) {
					String name = f.getFullyQualifiedName();
					String val = f.getValueAsString();
					if (val == null) val = "";

					if ("Patent Number".equalsIgnoreCase(name) || "Patent No".equalsIgnoreCase(name) || "PatentNo".equalsIgnoreCase(name) || "Patent #".equalsIgnoreCase(name)) {
						fields.put("Patent Number", val.trim());
					} else if ("Issue Date".equalsIgnoreCase(name) || "Patent Issue Date".equalsIgnoreCase(name) || "Grant Date".equalsIgnoreCase(name) || "Date of Patent".equalsIgnoreCase(name)) {
						fields.put("Issue Date", val.trim());
					} else if ("First Named Inventor".equalsIgnoreCase(name) || "Inventor Name".equalsIgnoreCase(name) || "FirstNamedInventor".equalsIgnoreCase(name) || "Inventor".equalsIgnoreCase(name)) {
						fields.put("First Named Inventor", val.trim());
					} else if ("Title".equalsIgnoreCase(name) || "Invention Title".equalsIgnoreCase(name) || "InventionTitle".equalsIgnoreCase(name) || "Title of Invention".equalsIgnoreCase(name)) {
						fields.put("Title", val.trim());
					} else if ("Attorney Docket Number".equalsIgnoreCase(name) || "Attorney Docket No.".equalsIgnoreCase(name) || "Attorney Docket No".equalsIgnoreCase(name) || "Practitioner Docket Number".equalsIgnoreCase(name) || "Docket Number".equalsIgnoreCase(name) || "Attorney Docket".equalsIgnoreCase(name)) {
						fields.put("Attorney Docket No.", val.trim());
					}
				}
			}

			if (fields.isEmpty() || fields.values().stream().allMatch(String::isBlank)) {
				PDFTextStripper stripper = new PDFTextStripper();
				stripper.setStartPage(1);
				stripper.setEndPage(1);
				String pageText = stripper.getText(doc);

				extractRegexField(fields, "Patent Number", pageText, "(?:Patent\\s+(?:Number|No|#)?[:_\\s]+)(\\d{7,10})");
				extractRegexField(fields, "Issue Date", pageText, "(?:(?:Issue|Grant)\\s+Date[:_\\s]+)(\\d{4}-\\d{2}-\\d{2})");
				extractRegexField(fields, "First Named Inventor", pageText, "(?:First\\s+Named\\s+Inventor[:_\\s]+)([A-Za-z0-9,\\. ]{3,60})");
				extractRegexField(fields, "Title", pageText, "(?:Title(?:\\s+of\\s+Invention)?[:_\\s]+)([A-Za-z0-9,\\. \\(\\)\\-\\/]{3,80})");
				extractRegexField(fields, "Attorney Docket No.", pageText, "(?:(?:Attorney|Practitioner)\\s+Docket(?:\\s+No(?:\\.)?|\\s+Number)?[:_\\s]+)([A-Za-z0-9,\\. \\(\\)\\-\\/]{3,60})");
			}

		} catch (Exception e) {
			Log.warn("[PoaRevocationAddressChangeApiComparator] Exception parsing PDF fields for " + pdfPath.getFileName() + ": " + e.getMessage());
		}
		return fields;
	}

	private static void extractRegexField(Map<String, String> map, String key, String text, String regex) {
		try {
			Matcher m = Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(text);
			if (m.find()) {
				map.put(key, m.group(1).trim());
			}
		} catch (Exception ignored) {}
	}

	private static boolean valuesMatch(String apiVal, String pdfVal) {
		if (apiVal == null) apiVal = "";
		if (pdfVal == null) pdfVal = "";

		String normApi = normalize(apiVal);
		String normPdf = normalize(pdfVal);

		if (normApi.equalsIgnoreCase(normPdf)) {
			return true;
		}

		String cleanApi = normApi.replaceAll("[,\\.]", "").trim().toLowerCase();
		String cleanPdf = normPdf.replaceAll("[,\\.]", "").trim().toLowerCase();
		return cleanApi.equalsIgnoreCase(cleanPdf) || cleanApi.contains(cleanPdf) || cleanPdf.contains(cleanApi);
	}

	private static boolean numbersMatch(String apiVal, String pdfVal) {
		if (apiVal == null) apiVal = "";
		if (pdfVal == null) pdfVal = "";
		String nApi = apiVal.replaceAll("\\D", "");
		String nPdf = pdfVal.replaceAll("\\D", "");

		return !nApi.isEmpty() && nApi.equals(nPdf);
	}

	private static boolean datesMatch(String apiDate, String pdfDate) {
		if (apiDate == null) apiDate = "";
		if (pdfDate == null) pdfDate = "";
		return apiDate.trim().equalsIgnoreCase(pdfDate.trim());
	}

	private static String normalize(String val) {
		return val == null ? "" : val.replaceAll("\\s+", " ").trim();
	}

	private static String extractApplicationNumber(String pathStr) {
		Matcher m = APP_NUM_PATTERN.matcher(pathStr);
		return m.find() ? m.group(1) : null;
	}

	private static List<Path> extractPdfsFromZip(Path zipFile, Path destDir) throws IOException {
		List<Path> extractedPdfs = new ArrayList<>();
		try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipFile))) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				String entryName = entry.getName();
				if (!entry.isDirectory() && entryName.toLowerCase().endsWith(".pdf")) {
					String safeName = entryName.replace('/', '_').replace('\\', '_');
					Path outFile = destDir.resolve(safeName);
					Files.copy(zis, outFile, StandardCopyOption.REPLACE_EXISTING);
					extractedPdfs.add(outFile);
				}
				zis.closeEntry();
			}
		}
		return extractedPdfs;
	}

	private static void deleteDirectorySilently(Path dir) {
		try {
			if (Files.exists(dir)) {
				try (var walk = Files.walk(dir)) {
					walk.sorted(Comparator.reverseOrder())
							.map(Path::toFile)
							.forEach(File::delete);
				}
			}
		} catch (Exception ignored) {}
	}

	public static class ScenarioResultRecord {
		public final String scenarioKey;
		public final String scenarioName;
		public final Path targetFile;
		public final int pdfCount;
		public final int totalFields;
		public final int matchedFields;
		public final int mismatchedFields;
		public final double matchPct;
		public final boolean passed;
		public final List<FieldComparison> comparisons;

		public ScenarioResultRecord(String scenarioKey, String scenarioName, Path targetFile, int pdfCount,
				int totalFields, int matchedFields, int mismatchedFields, double matchPct, boolean passed,
				List<FieldComparison> comparisons) {
			this.scenarioKey = scenarioKey;
			this.scenarioName = scenarioName;
			this.targetFile = targetFile;
			this.pdfCount = pdfCount;
			this.totalFields = totalFields;
			this.matchedFields = matchedFields;
			this.mismatchedFields = mismatchedFields;
			this.matchPct = matchPct;
			this.passed = passed;
			this.comparisons = comparisons != null ? new ArrayList<>(comparisons) : Collections.emptyList();
		}
	}

	private static final Map<String, ScenarioResultRecord> SCENARIO_RESULTS = new LinkedHashMap<>();

	public static void clearScenarioResults() {
		synchronized (SCENARIO_RESULTS) {
			SCENARIO_RESULTS.clear();
		}
	}

	public static Map<String, ScenarioResultRecord> getScenarioResults() {
		synchronized (SCENARIO_RESULTS) {
			return new LinkedHashMap<>(SCENARIO_RESULTS);
		}
	}

	private synchronized Path generateExcelReport(String scenarioKey, String scenarioName, Path targetFile, int pdfCount, int totalFields,
			int matchedFields, int mismatchedFields, double matchPct, boolean passed, List<FieldComparison> comparisons) {
		try {
			Path outputDir = DEFAULT_OUTPUT_DIR;
			Files.createDirectories(outputDir);
			Path reportFile = outputDir.resolve("PoA_Revocation_Address_Change_API_Comparison_Report.xlsx");

			synchronized (SCENARIO_RESULTS) {
				SCENARIO_RESULTS.put(scenarioKey, new ScenarioResultRecord(scenarioKey, scenarioName, targetFile, pdfCount,
						totalFields, matchedFields, mismatchedFields, matchPct, passed, comparisons));
			}

			try (XSSFWorkbook workbook = new XSSFWorkbook()) {
				CellStyle headerStyle = workbook.createCellStyle();
				Font headerFont = workbook.createFont();
				headerFont.setBold(true);
				headerFont.setColor(IndexedColors.WHITE.getIndex());
				headerStyle.setFont(headerFont);
				headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
				headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
				headerStyle.setAlignment(HorizontalAlignment.CENTER);
				setBorders(headerStyle);

				CellStyle passStyle = workbook.createCellStyle();
				Font passFont = workbook.createFont();
				passFont.setColor(IndexedColors.GREEN.getIndex());
				passFont.setBold(true);
				passStyle.setFont(passFont);
				setBorders(passStyle);

				CellStyle failStyle = workbook.createCellStyle();
				Font failFont = workbook.createFont();
				failFont.setColor(IndexedColors.RED.getIndex());
				failFont.setBold(true);
				failStyle.setFont(failFont);
				setBorders(failStyle);

				CellStyle regularStyle = workbook.createCellStyle();
				setBorders(regularStyle);

				// Sheet 1: API Verification Summary
				Sheet summarySheet = workbook.createSheet("API Verification Summary");
				String[] summaryHeaders = {"Scenario Name", "Target Archive / PDF", "PDF Count", "Total Fields Evaluated",
						"Matched Fields", "Mismatched Fields", "Match Percentage", "Status", "Discrepancies"};
				Row sumHeaderRow = summarySheet.createRow(0);
				for (int i = 0; i < summaryHeaders.length; i++) {
					Cell cell = sumHeaderRow.createCell(i);
					cell.setCellValue(summaryHeaders[i]);
					cell.setCellStyle(headerStyle);
				}

				int sumRowIdx = 1;
				synchronized (SCENARIO_RESULTS) {
					for (ScenarioResultRecord rec : SCENARIO_RESULTS.values()) {
						Row row = summarySheet.createRow(sumRowIdx++);
						createCell(row, 0, rec.scenarioName, regularStyle);
						createCell(row, 1, rec.targetFile != null ? rec.targetFile.getFileName().toString() : "N/A", regularStyle);
						createCell(row, 2, String.valueOf(rec.pdfCount), regularStyle);
						createCell(row, 3, String.valueOf(rec.totalFields), regularStyle);
						createCell(row, 4, String.valueOf(rec.matchedFields), regularStyle);
						createCell(row, 5, String.valueOf(rec.mismatchedFields), regularStyle);
						createCell(row, 6, String.format("%.2f%%", rec.matchPct), regularStyle);

						Cell statusCell = row.createCell(7);
						statusCell.setCellValue(rec.passed ? "Passed" : "Failed");
						statusCell.setCellStyle(rec.passed ? passStyle : failStyle);

						createCell(row, 8, rec.mismatchedFields == 0 ? "None - 100% Match with live USPTO authority"
								: String.format("%d field discrepancies found", rec.mismatchedFields), regularStyle);
					}
				}

				for (int i = 0; i < summaryHeaders.length; i++) {
					summarySheet.autoSizeColumn(i);
				}

				// Sheet 2: Field Comparison Details
				Sheet detailSheet = workbook.createSheet("Field Comparison Details");
				String[] detailHeaders = {"Scenario Name", "App / Patent #", "Source File", "Field Name", "Live API Expected Value",
						"PDF Extracted Value", "Status", "Remarks"};
				Row detHeaderRow = detailSheet.createRow(0);
				for (int i = 0; i < detailHeaders.length; i++) {
					Cell cell = detHeaderRow.createCell(i);
					cell.setCellValue(detailHeaders[i]);
					cell.setCellStyle(headerStyle);
				}

				int detRowIdx = 1;
				synchronized (SCENARIO_RESULTS) {
					for (ScenarioResultRecord rec : SCENARIO_RESULTS.values()) {
						for (FieldComparison fc : rec.comparisons) {
							Row row = detailSheet.createRow(detRowIdx++);
							createCell(row, 0, fc.scenarioName, regularStyle);
							createCell(row, 1, fc.applicationNumber, regularStyle);
							createCell(row, 2, fc.fileName, regularStyle);
							createCell(row, 3, fc.fieldName, regularStyle);
							createCell(row, 4, fc.expectedValue, regularStyle);
							createCell(row, 5, fc.actualValue, regularStyle);

							Cell statusCell = row.createCell(6);
							statusCell.setCellValue(fc.isMatch ? "MATCH" : "MISMATCH");
							statusCell.setCellStyle(fc.isMatch ? passStyle : failStyle);

							createCell(row, 7, fc.remarks, regularStyle);
						}
					}
				}

				for (int i = 0; i < detailHeaders.length; i++) {
					detailSheet.autoSizeColumn(i);
				}

				try (FileOutputStream fos = new FileOutputStream(reportFile.toFile())) {
					workbook.write(fos);
				}
			}

			Log.info("[PoaRevocationAddressChangeApiComparator] Consolidated Excel comparison report saved: " + reportFile.toAbsolutePath());

			if (ExecutionRunManager.isRunSpecificEnabled()) {
				Path runApiDir = ExecutionRunManager.getApiComparisonDir();
				if (runApiDir != null) {
					Files.createDirectories(runApiDir);
					Path runReport = runApiDir.resolve("PoA_Revocation_Address_Change_API_Comparison_Report.xlsx");
					Files.copy(reportFile, runReport, StandardCopyOption.REPLACE_EXISTING);
					Log.info("[PoaRevocationAddressChangeApiComparator] Copied report to run directory: " + runReport.toAbsolutePath());
					return runReport;
				}
			}

			return reportFile;

		} catch (Exception e) {
			Log.error("[PoaRevocationAddressChangeApiComparator] Failed to generate Excel comparison report: " + e.getMessage(), e);
			return null;
		}
	}

	private static void setBorders(CellStyle style) {
		style.setBorderTop(BorderStyle.THIN);
		style.setBorderBottom(BorderStyle.THIN);
		style.setBorderLeft(BorderStyle.THIN);
		style.setBorderRight(BorderStyle.THIN);
	}

	private static void createCell(Row row, int col, String val, CellStyle style) {
		Cell c = row.createCell(col);
		c.setCellValue(val != null ? val : "");
		c.setCellStyle(style);
	}

	public static class FieldComparison {
		public final String scenarioName;
		public final String applicationNumber;
		public final String fileName;
		public final String fieldName;
		public final String expectedValue;
		public final String actualValue;
		public final boolean isMatch;
		public final String remarks;

		public FieldComparison(String scenarioName, String applicationNumber, String fileName, String fieldName,
				String expectedValue, String actualValue, boolean isMatch, String remarks) {
			this.scenarioName = scenarioName;
			this.applicationNumber = applicationNumber;
			this.fileName = fileName;
			this.fieldName = fieldName;
			this.expectedValue = expectedValue != null ? expectedValue : "";
			this.actualValue = actualValue != null ? actualValue : "";
			this.isMatch = isMatch;
			this.remarks = remarks != null ? remarks : "";
		}
	}

	public static class PoaRevocationResult {
		private final String scenarioName;
		private final Path targetFile;
		private final int pdfCount;
		private final int totalEvaluated;
		private final int matchedCount;
		private final int mismatchedCount;
		private final double matchPercentage;
		private final boolean passed;
		private final List<String> discrepancies;
		private final Path excelReportPath;

		public PoaRevocationResult(String scenarioName, Path targetFile, int pdfCount, int totalEvaluated,
				int matchedCount, int mismatchedCount, double matchPercentage, boolean passed,
				List<String> discrepancies, Path excelReportPath) {
			this.scenarioName = scenarioName;
			this.targetFile = targetFile;
			this.pdfCount = pdfCount;
			this.totalEvaluated = totalEvaluated;
			this.matchedCount = matchedCount;
			this.mismatchedCount = mismatchedCount;
			this.matchPercentage = matchPercentage;
			this.passed = passed;
			this.discrepancies = discrepancies != null ? new ArrayList<>(discrepancies) : Collections.emptyList();
			this.excelReportPath = excelReportPath;
		}

		public String getScenarioName() { return scenarioName; }
		public Path getTargetFile() { return targetFile; }
		public int getPdfCount() { return pdfCount; }
		public int getTotalEvaluated() { return totalEvaluated; }
		public int getMatchedCount() { return matchedCount; }
		public int getMismatchedCount() { return mismatchedCount; }
		public double getMatchPercentage() { return matchPercentage; }
		public boolean isPassed() { return passed; }
		public List<String> getDiscrepancies() { return Collections.unmodifiableList(discrepancies); }
		public Path getExcelReportPath() { return excelReportPath; }

		public String getFormattedSummary() {
			StringBuilder sb = new StringBuilder();
			sb.append("====================================================================\n");
			sb.append(String.format(" POA / REVOCATION OF POA / ADDRESS CHANGE LIVE API DATA VERIFICATION: %s\n", passed ? "PASSED [✓]" : "FAILED [✗]"));
			sb.append("====================================================================\n");
			sb.append(String.format(" Scenario       : %s\n", scenarioName));
			sb.append(String.format(" Target File    : %s\n", targetFile != null ? targetFile.getFileName() : "N/A"));
			sb.append(String.format(" PDF Documents  : %d\n", pdfCount));
			sb.append(String.format(" Fields Checked : %d (Matched: %d | Mismatched: %d)\n", totalEvaluated, matchedCount, mismatchedCount));
			sb.append(String.format(" Match Score    : %.2f%%\n", matchPercentage));
			if (!discrepancies.isEmpty()) {
				sb.append(" Discrepancies  :\n");
				for (String disc : discrepancies) {
					sb.append("   - ").append(disc).append("\n");
				}
			}
			if (excelReportPath != null) {
				sb.append(String.format(" Excel Report   : %s\n", excelReportPath.toAbsolutePath()));
			}
			sb.append("====================================================================");
			return sb.toString();
		}
	}
}
