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
 * Dedicated Live API Comparator for "Attorney Withdrawal & Address Change Request" intent.
 *
 * <p>Validates output PDF documents against the USPTO Open Data Portal REST API for the 6 core fields:</p>
 * <ol>
 *   <li>Application Number</li>
 *   <li>Filing Date</li>
 *   <li>First Named Inventor</li>
 *   <li>Art Unit</li>
 *   <li>Examiner Name</li>
 *   <li>Practitioner Docket Number</li>
 * </ol>
 *
 * <p>Generates separate, dedicated Excel comparison reports inside the
 * <code>API_Comparision/</code> folder and registers them for automated email delivery.</p>
 *
 * @author Yash Shrivastava
 */
public class AttorneyWithdrawalApiComparator {

	private static final Path DEFAULT_OUTPUT_DIR = Paths.get("output", "API_Comparision");
	private static final Pattern APP_NUM_PATTERN = Pattern.compile("(\\d{8})");

	private final UsptoPatentApiClient apiClient;

	public AttorneyWithdrawalApiComparator() {
		this.apiClient = new UsptoPatentApiClient();
	}

	public AttorneyWithdrawalApiComparator(UsptoPatentApiClient apiClient) {
		this.apiClient = apiClient != null ? apiClient : new UsptoPatentApiClient();
	}

	/**
	 * Verifies any Attorney Withdrawal scenario output file (ZIP archive or single PDF) against live USPTO API metadata.
	 *
	 * @param scenarioKey Internal key of the scenario
	 * @param scenarioName Name of the scenario
	 * @param targetFile Path to downloaded ZIP or PDF file
	 * @return Verification result containing match metrics and discrepancy details
	 */
	public synchronized AttorneyWithdrawalApiResult verifyScenario(String scenarioKey, String scenarioName, Path targetFile) throws IOException {
		return verifyScenario("attorneywithdrawal", "Attorney Withdrawal & Address Change Request", scenarioKey, scenarioName, targetFile);
	}

	/**
	 * Verifies any scenario output file against live USPTO API metadata for a specified intent.
	 *
	 * @param workflowKey Internal prefix key (e.g. "attorneywithdrawal", "changeofaddress")
	 * @param intentName Name of the intent (e.g. "Attorney Withdrawal & Address Change Request")
	 * @param scenarioKey Internal key of the scenario
	 * @param scenarioName Name of the scenario
	 * @param targetFile Path to downloaded ZIP or PDF file
	 * @return Verification result containing match metrics and discrepancy details
	 */
	public synchronized AttorneyWithdrawalApiResult verifyScenario(String workflowKey, String intentName, String scenarioKey, String scenarioName, Path targetFile) throws IOException {
		Log.info("\n==================================================================");
		Log.info(String.format(" [AttorneyWithdrawalApiComparator] Starting Live USPTO API Data Verification for %s", intentName));
		Log.info(" Target Output Document: " + (targetFile != null ? targetFile.toAbsolutePath() : "N/A"));
		Log.info("==================================================================");

		if (targetFile == null || !Files.exists(targetFile)) {
			throw new IOException("Target Attorney Withdrawal document file does not exist: " + targetFile);
		}

		// 1. Extract PDFs if target file is a ZIP
		List<Path> pdfFiles = new ArrayList<>();
		Path tempExtractDir = null;
		if (targetFile.toString().toLowerCase().endsWith(".zip")) {
			tempExtractDir = Files.createTempDirectory("attorney_api_extract_");
			pdfFiles = extractPdfsFromZip(targetFile, tempExtractDir);
			Log.info(String.format("[AttorneyWithdrawalApiComparator] Extracted %d PDF file(s) from ZIP archive.", pdfFiles.size()));
		} else if (targetFile.toString().toLowerCase().endsWith(".pdf")) {
			pdfFiles.add(targetFile);
		} else {
			throw new IllegalArgumentException("Unsupported file type for Attorney Withdrawal verification: " + targetFile);
		}

		if (pdfFiles.isEmpty()) {
			throw new IOException("No PDF documents found in target artifact: " + targetFile);
		}

		pdfFiles.sort(Comparator.comparing(p -> p.getFileName().toString()));

		List<FieldComparison> comparisons = new ArrayList<>();
		int matchedCount = 0;
		int mismatchedCount = 0;
		List<String> discrepancies = new ArrayList<>();

		// 2. Process each PDF document
		for (Path pdfPath : pdfFiles) {
			String fileName = pdfPath.getFileName().toString();
			String appNum = extractApplicationNumber(fileName);
			if (appNum == null) {
				Log.warn("[AttorneyWithdrawalApiComparator] Could not parse 8-digit application number from filename: " + fileName);
				continue;
			}

			Log.info(String.format("[AttorneyWithdrawalApiComparator] Processing PDF '%s' (Application Number: %s)", fileName, appNum));

			// Extract PDF Form Fields
			Map<String, String> pdfFields = extractPdfFields(pdfPath);

			// If Application Number wasn't explicitly populated in form, fallback to filename app number
			if (!pdfFields.containsKey("Application Number") || pdfFields.get("Application Number").isBlank()) {
				pdfFields.put("Application Number", appNum);
			}

			// Fetch Live Authority Metadata from USPTO API (uses shared in-memory cache)
			Map<String, Object> liveMeta;
			try {
				liveMeta = apiClient.fetchApplicationMetadata(appNum);
			} catch (Exception e) {
				Log.error(String.format("[AttorneyWithdrawalApiComparator] Failed to fetch live USPTO metadata for %s: %s", appNum, e.getMessage()));
				discrepancies.add(String.format("App '%s' API error: %s", appNum, e.getMessage()));
				continue;
			}

			// Expected live values from USPTO authority
			String apiAppNum = String.valueOf(liveMeta.getOrDefault("applicationNumberText", appNum));
			String apiFilingDate = String.valueOf(liveMeta.getOrDefault("filingDate", ""));
			String apiInventor = String.valueOf(liveMeta.getOrDefault("firstInventorName", ""));
			String apiArtUnit = String.valueOf(liveMeta.getOrDefault("groupArtUnitNumber", ""));
			String apiExaminer = String.valueOf(liveMeta.getOrDefault("examinerNameText", ""));
			String apiDocket = String.valueOf(liveMeta.getOrDefault("docketNumber", ""));

			// Actual values extracted from PDF document
			String pdfAppNum = pdfFields.getOrDefault("Application Number", "");
			String pdfFilingDate = pdfFields.getOrDefault("Filing Date", "");
			String pdfInventor = pdfFields.getOrDefault("First Named Inventor", "");
			String pdfArtUnit = pdfFields.getOrDefault("Art Unit", "");
			String pdfExaminer = pdfFields.getOrDefault("Examiner Name", "");
			String pdfDocket = pdfFields.getOrDefault("Practitioner Docket Number", "");

			// Evaluate Field 1: Application Number
			boolean match1 = numbersMatch(apiAppNum, pdfAppNum);
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Application Number", apiAppNum, pdfAppNum, match1,
					match1 ? "Matched" : "Application Number mismatch"));
			if (match1) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] App Number mismatch: API='%s' vs PDF='%s'", appNum, apiAppNum, pdfAppNum)); }

			// Evaluate Field 2: Filing Date
			boolean match2 = datesMatch(apiFilingDate, pdfFilingDate);
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Filing Date", apiFilingDate, pdfFilingDate, match2,
					match2 ? "Matched" : "Filing Date mismatch"));
			if (match2) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Filing Date mismatch: API='%s' vs PDF='%s'", appNum, apiFilingDate, pdfFilingDate)); }

			// Evaluate Field 3: First Named Inventor
			boolean match3 = valuesMatch(apiInventor, pdfInventor);
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "First Named Inventor", apiInventor, pdfInventor, match3,
					match3 ? "Matched" : "Inventor Name mismatch"));
			if (match3) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Inventor mismatch: API='%s' vs PDF='%s'", appNum, apiInventor, pdfInventor)); }

			// Evaluate Field 4: Art Unit
			boolean match4 = numbersMatch(apiArtUnit, pdfArtUnit);
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Art Unit", apiArtUnit, pdfArtUnit, match4,
					match4 ? "Matched" : "Art Unit mismatch"));
			if (match4) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Art Unit mismatch: API='%s' vs PDF='%s'", appNum, apiArtUnit, pdfArtUnit)); }

			// Evaluate Field 5: Examiner Name
			boolean match5 = namesMatch(apiExaminer, pdfExaminer);
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Examiner Name", apiExaminer, pdfExaminer, match5,
					match5 ? "Matched" : "Examiner Name mismatch"));
			if (match5) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Examiner mismatch: API='%s' vs PDF='%s'", appNum, apiExaminer, pdfExaminer)); }

			// Evaluate Field 6: Practitioner Docket Number
			boolean match6 = valuesMatch(apiDocket, pdfDocket);
			comparisons.add(new FieldComparison(scenarioName, appNum, fileName, "Practitioner Docket Number", apiDocket, pdfDocket, match6,
					match6 ? "Matched" : "Practitioner Docket Number mismatch"));
			if (match6) matchedCount++; else { mismatchedCount++; discrepancies.add(String.format("[%s] Docket Number mismatch: API='%s' vs PDF='%s'", appNum, apiDocket, pdfDocket)); }
		}

		int totalEvaluated = matchedCount + mismatchedCount;
		double matchPct = totalEvaluated > 0 ? (matchedCount * 100.0) / totalEvaluated : 100.0;
		boolean passed = mismatchedCount == 0 && totalEvaluated > 0;

		// 3. Generate / Append to Dedicated Attorney_Withdrawal_API_Comparison_Report.xlsx
		Path excelReport = generateExcelReport(scenarioKey, scenarioName, targetFile, pdfFiles.size(), totalEvaluated, matchedCount, mismatchedCount, matchPct, passed, comparisons);

		// 4. Record into ApiComparisonReportStore
		ApiComparisonReportStore.record(new ApiComparisonReportStore.ApiScenarioReport(
				workflowKey != null ? workflowKey : "attorneywithdrawal",
				intentName != null ? intentName : "Attorney Withdrawal & Address Change Request",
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

		// Clean up temporary extracted directory
		if (tempExtractDir != null) {
			deleteDirectorySilently(tempExtractDir);
		}

		AttorneyWithdrawalApiResult result = new AttorneyWithdrawalApiResult(scenarioName, targetFile, pdfFiles.size(), totalEvaluated, matchedCount, mismatchedCount, matchPct, passed, discrepancies, excelReport);
		Log.info("\n" + result.getFormattedSummary());
		return result;
	}

	/**
	 * Extracts the 6 core fields from the Attorney Withdrawal / Address Change PDF document.
	 */
	public static Map<String, String> extractPdfFields(Path pdfPath) {
		Map<String, String> fields = new LinkedHashMap<>();
		try (PDDocument doc = PDDocument.load(pdfPath.toFile())) {
			PDAcroForm acro = doc.getDocumentCatalog().getAcroForm();
			if (acro != null) {
				for (PDField f : acro.getFields()) {
					String name = f.getFullyQualifiedName();
					String val = f.getValueAsString();
					if (val == null) val = "";

					if ("Application Number".equalsIgnoreCase(name) || "Application No".equalsIgnoreCase(name)) {
						fields.put("Application Number", val.trim());
					} else if ("Filing Date".equalsIgnoreCase(name) || "Filed Date".equalsIgnoreCase(name)) {
						fields.put("Filing Date", val.trim());
					} else if ("First Named Inventor".equalsIgnoreCase(name) || "Inventor Name".equalsIgnoreCase(name) || "FirstNamedInventor".equalsIgnoreCase(name)) {
						fields.put("First Named Inventor", val.trim());
					} else if ("Art Unit".equalsIgnoreCase(name) || "Group Art Unit".equalsIgnoreCase(name)) {
						fields.put("Art Unit", val.trim());
					} else if ("Examiner Name".equalsIgnoreCase(name) || "Examiner".equalsIgnoreCase(name)) {
						fields.put("Examiner Name", val.trim());
					} else if ("Attorney Docket Number".equalsIgnoreCase(name) || "Practitioner Docket Number".equalsIgnoreCase(name) || "Docket Number".equalsIgnoreCase(name)) {
						fields.put("Practitioner Docket Number", val.trim());
					}
				}
			}

			// Fallback: If form fields were not present, extract from raw text using regex
			if (fields.isEmpty() || fields.values().stream().allMatch(String::isBlank)) {
				PDFTextStripper stripper = new PDFTextStripper();
				stripper.setStartPage(1);
				stripper.setEndPage(1);
				String pageText = stripper.getText(doc);

				extractRegexField(fields, "Application Number", pageText, "(?:Application Number[:_\\s]+)(\\d{7,10})");
				extractRegexField(fields, "Filing Date", pageText, "(?:Filing Date[:_\\s]+)(\\d{4}-\\d{2}-\\d{2})");
				extractRegexField(fields, "First Named Inventor", pageText, "(?:First Named Inventor[:_\\s]+)([A-Za-z0-9,\\. ]{3,60})");
				extractRegexField(fields, "Art Unit", pageText, "(?:Art Unit[:_\\s]+)(\\d{3,5})");
				extractRegexField(fields, "Examiner Name", pageText, "(?:Examiner Name[:_\\s]+)([A-Za-z0-9,\\. ]{3,60})");
				extractRegexField(fields, "Practitioner Docket Number", pageText, "(?:(?:Attorney|Practitioner)\\s+Docket\\s+Number[:_\\s]+)([A-Za-z0-9,\\. \\(\\)\\-\\/]{3,60})");
			}

		} catch (Exception e) {
			Log.warn("[AttorneyWithdrawalApiComparator] Exception parsing PDF fields for " + pdfPath.getFileName() + ": " + e.getMessage());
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

	private static boolean namesMatch(String apiName, String pdfName) {
		if (apiName == null) apiName = "";
		if (pdfName == null) pdfName = "";

		String normApi = normalize(apiName).toLowerCase();
		String normPdf = normalize(pdfName).toLowerCase();

		if (normApi.equals(normPdf)) {
			return true;
		}

		// Handle "KMET, LAUREN ELIZABETH" vs "LAUREN ELIZABETH KMET"
		String cleanApi = normApi.replaceAll("[,\\.]", " ");
		String cleanPdf = normPdf.replaceAll("[,\\.]", " ");
		String[] apiTokens = cleanApi.split("\\s+");
		String[] pdfTokens = cleanPdf.split("\\s+");

		int tokenMatches = 0;
		for (String at : apiTokens) {
			if (!at.isBlank() && cleanPdf.contains(at)) {
				tokenMatches++;
			}
		}
		return tokenMatches >= Math.min(apiTokens.length, pdfTokens.length) && tokenMatches > 0;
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

	// ── Excel Report Generation & Multi-Scenario Accumulation ──────────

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
			synchronized (SCENARIO_RESULTS) {
				SCENARIO_RESULTS.put(scenarioKey, new ScenarioResultRecord(scenarioKey, scenarioName, targetFile,
						pdfCount, totalFields, matchedFields, mismatchedFields, matchPct, passed, comparisons));
			}

			Files.createDirectories(DEFAULT_OUTPUT_DIR);
			Path reportFile = DEFAULT_OUTPUT_DIR.resolve("Attorney_Withdrawal_API_Comparison_Report.xlsx");

			try (XSSFWorkbook workbook = new XSSFWorkbook()) {
				// Style setups
				Font boldFont = workbook.createFont();
				boldFont.setFontName("Segoe UI");
				boldFont.setBold(true);

				Font regularFont = workbook.createFont();
				regularFont.setFontName("Segoe UI");

				CellStyle headerStyle = workbook.createCellStyle();
				headerStyle.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
				headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
				Font headerFont = workbook.createFont();
				headerFont.setFontName("Segoe UI");
				headerFont.setBold(true);
				headerFont.setColor(IndexedColors.WHITE.getIndex());
				headerStyle.setFont(headerFont);
				headerStyle.setAlignment(HorizontalAlignment.CENTER);
				headerStyle.setBorderBottom(BorderStyle.THIN);
				headerStyle.setBorderTop(BorderStyle.THIN);
				headerStyle.setBorderLeft(BorderStyle.THIN);
				headerStyle.setBorderRight(BorderStyle.THIN);

				CellStyle passStyle = workbook.createCellStyle();
				passStyle.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
				passStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
				Font passFont = workbook.createFont();
				passFont.setFontName("Segoe UI");
				passFont.setBold(true);
				passFont.setColor(IndexedColors.DARK_GREEN.getIndex());
				passStyle.setFont(passFont);
				passStyle.setAlignment(HorizontalAlignment.CENTER);
				passStyle.setBorderBottom(BorderStyle.THIN);
				passStyle.setBorderTop(BorderStyle.THIN);
				passStyle.setBorderLeft(BorderStyle.THIN);
				passStyle.setBorderRight(BorderStyle.THIN);

				CellStyle failStyle = workbook.createCellStyle();
				failStyle.setFillForegroundColor(IndexedColors.ROSE.getIndex());
				failStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
				Font failFont = workbook.createFont();
				failFont.setFontName("Segoe UI");
				failFont.setBold(true);
				failFont.setColor(IndexedColors.DARK_RED.getIndex());
				failStyle.setFont(failFont);
				failStyle.setAlignment(HorizontalAlignment.CENTER);
				failStyle.setBorderBottom(BorderStyle.THIN);
				failStyle.setBorderTop(BorderStyle.THIN);
				failStyle.setBorderLeft(BorderStyle.THIN);
				failStyle.setBorderRight(BorderStyle.THIN);

				CellStyle borderStyle = workbook.createCellStyle();
				borderStyle.setFont(regularFont);
				borderStyle.setBorderBottom(BorderStyle.THIN);
				borderStyle.setBorderTop(BorderStyle.THIN);
				borderStyle.setBorderLeft(BorderStyle.THIN);
				borderStyle.setBorderRight(BorderStyle.THIN);

				CellStyle totalStyle = workbook.createCellStyle();
				totalStyle.setFont(boldFont);
				totalStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
				totalStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
				totalStyle.setBorderBottom(BorderStyle.MEDIUM);
				totalStyle.setBorderTop(BorderStyle.MEDIUM);
				totalStyle.setBorderLeft(BorderStyle.THIN);
				totalStyle.setBorderRight(BorderStyle.THIN);

				// Sheet 1: API Verification Summary
				Sheet summarySheet = workbook.createSheet("API Verification Summary");
				summarySheet.setDisplayGridlines(true);

				String[] summaryHeaders = {"#", "Scenario Name", "Target Output Document", "PDFs Checked", "Fields Evaluated", "Matched", "Mismatched", "Match Score", "Status"};
				Row sumHeaderRow = summarySheet.createRow(0);
				for (int c = 0; c < summaryHeaders.length; c++) {
					Cell hc = sumHeaderRow.createCell(c);
					hc.setCellValue(summaryHeaders[c]);
					hc.setCellStyle(headerStyle);
				}

				int sumRowIdx = 1;
				int grandPdfs = 0;
				int grandEvaluated = 0;
				int grandMatched = 0;
				int grandMismatched = 0;

				synchronized (SCENARIO_RESULTS) {
					for (ScenarioResultRecord rec : SCENARIO_RESULTS.values()) {
						Row r = summarySheet.createRow(sumRowIdx);
						Cell c0 = r.createCell(0); c0.setCellValue(sumRowIdx); c0.setCellStyle(borderStyle);
						Cell c1 = r.createCell(1); c1.setCellValue(rec.scenarioName); c1.setCellStyle(borderStyle);
						Cell c2 = r.createCell(2); c2.setCellValue(rec.targetFile != null ? rec.targetFile.getFileName().toString() : "N/A"); c2.setCellStyle(borderStyle);
						Cell c3 = r.createCell(3); c3.setCellValue(rec.pdfCount); c3.setCellStyle(borderStyle);
						Cell c4 = r.createCell(4); c4.setCellValue(rec.totalFields); c4.setCellStyle(borderStyle);
						Cell c5 = r.createCell(5); c5.setCellValue(rec.matchedFields); c5.setCellStyle(borderStyle);
						Cell c6 = r.createCell(6); c6.setCellValue(rec.mismatchedFields); c6.setCellStyle(borderStyle);
						Cell c7 = r.createCell(7); c7.setCellValue(String.format("%.2f%%", rec.matchPct)); c7.setCellStyle(borderStyle);
						Cell c8 = r.createCell(8); c8.setCellValue(rec.passed ? "PASSED" : "FAILED");
						c8.setCellStyle(rec.passed ? passStyle : failStyle);

						grandPdfs += rec.pdfCount;
						grandEvaluated += rec.totalFields;
						grandMatched += rec.matchedFields;
						grandMismatched += rec.mismatchedFields;
						sumRowIdx++;
					}
				}

				// Grand Total Row
				Row totalRow = summarySheet.createRow(sumRowIdx);
				Cell t0 = totalRow.createCell(0); t0.setCellValue(""); t0.setCellStyle(totalStyle);
				Cell t1 = totalRow.createCell(1); t1.setCellValue("TOTAL"); t1.setCellStyle(totalStyle);
				Cell t2 = totalRow.createCell(2); t2.setCellValue(String.format("%d Scenarios", SCENARIO_RESULTS.size())); t2.setCellStyle(totalStyle);
				Cell t3 = totalRow.createCell(3); t3.setCellValue(grandPdfs); t3.setCellStyle(totalStyle);
				Cell t4 = totalRow.createCell(4); t4.setCellValue(grandEvaluated); t4.setCellStyle(totalStyle);
				Cell t5 = totalRow.createCell(5); t5.setCellValue(grandMatched); t5.setCellStyle(totalStyle);
				Cell t6 = totalRow.createCell(6); t6.setCellValue(grandMismatched); t6.setCellStyle(totalStyle);
				double grandPct = grandEvaluated > 0 ? (grandMatched * 100.0) / grandEvaluated : 100.0;
				Cell t7 = totalRow.createCell(7); t7.setCellValue(String.format("%.2f%%", grandPct)); t7.setCellStyle(totalStyle);
				Cell t8 = totalRow.createCell(8); t8.setCellValue(grandMismatched == 0 && grandEvaluated > 0 ? "PASSED" : (grandEvaluated == 0 ? "N/A" : "FAILED"));
				t8.setCellStyle(grandMismatched == 0 && grandEvaluated > 0 ? passStyle : failStyle);

				for (int c = 0; c < summaryHeaders.length; c++) {
					summarySheet.autoSizeColumn(c);
				}

				// Sheet 2: Field Comparison Details
				Sheet detailsSheet = workbook.createSheet("Field Comparison Details");
				detailsSheet.setDisplayGridlines(true);

				String[] detailHeaders = {"#", "Scenario Name", "Application Number", "PDF File Name", "Field Name", "Live USPTO API Value", "Output PDF Form Value", "Status", "Details"};
				Row detHeaderRow = detailsSheet.createRow(0);
				for (int c = 0; c < detailHeaders.length; c++) {
					Cell hc = detHeaderRow.createCell(c);
					hc.setCellValue(detailHeaders[c]);
					hc.setCellStyle(headerStyle);
				}

				int detRowIdx = 1;
				synchronized (SCENARIO_RESULTS) {
					for (ScenarioResultRecord rec : SCENARIO_RESULTS.values()) {
						for (FieldComparison fc : rec.comparisons) {
							Row row = detailsSheet.createRow(detRowIdx);
							Cell c0 = row.createCell(0); c0.setCellValue(detRowIdx); c0.setCellStyle(borderStyle);
							Cell c1 = row.createCell(1); c1.setCellValue(fc.scenarioName); c1.setCellStyle(borderStyle);
							Cell c2 = row.createCell(2); c2.setCellValue(fc.appNumber); c2.setCellStyle(borderStyle);
							Cell c3 = row.createCell(3); c3.setCellValue(fc.fileName); c3.setCellStyle(borderStyle);
							Cell c4 = row.createCell(4); c4.setCellValue(fc.fieldName); c4.setCellStyle(borderStyle);
							Cell c5 = row.createCell(5); c5.setCellValue(fc.apiValue); c5.setCellStyle(borderStyle);
							Cell c6 = row.createCell(6); c6.setCellValue(fc.pdfValue); c6.setCellStyle(borderStyle);
							Cell c7 = row.createCell(7); c7.setCellValue(fc.matched ? "MATCH" : "MISMATCH");
							c7.setCellStyle(fc.matched ? passStyle : failStyle);
							Cell c8 = row.createCell(8); c8.setCellValue(fc.details); c8.setCellStyle(borderStyle);
							detRowIdx++;
						}
					}
				}

				for (int c = 0; c < detailHeaders.length; c++) {
					detailsSheet.autoSizeColumn(c);
				}

				try (FileOutputStream fos = new FileOutputStream(reportFile.toFile())) {
					workbook.write(fos);
				}
				Log.info("[AttorneyWithdrawalApiComparator] Consolidated Excel comparison report saved: " + reportFile.toAbsolutePath());

				// Copy to run directory if active
				if (ExecutionRunManager.isRunSpecificEnabled()) {
					Path runApiDir = ExecutionRunManager.getApiComparisonDir();
					if (runApiDir != null) {
						Files.createDirectories(runApiDir);
						Path runReport = runApiDir.resolve("Attorney_Withdrawal_API_Comparison_Report.xlsx");
						Files.copy(reportFile, runReport, StandardCopyOption.REPLACE_EXISTING);
						Log.info("[AttorneyWithdrawalApiComparator] Copied report to run directory: " + runReport.toAbsolutePath());
						return runReport;
					}
				}
			}
			return reportFile;
		} catch (Exception e) {
			Log.warn("[AttorneyWithdrawalApiComparator] Could not generate Excel report: " + e.getMessage());
			return null;
		}
	}

	public static class FieldComparison {
		public final String scenarioName;
		public final String appNumber;
		public final String fileName;
		public final String fieldName;
		public final String apiValue;
		public final String pdfValue;
		public final boolean matched;
		public final String details;

		public FieldComparison(String scenarioName, String appNumber, String fileName, String fieldName,
				String apiValue, String pdfValue, boolean matched, String details) {
			this.scenarioName = scenarioName;
			this.appNumber = appNumber;
			this.fileName = fileName;
			this.fieldName = fieldName;
			this.apiValue = apiValue;
			this.pdfValue = pdfValue;
			this.matched = matched;
			this.details = details;
		}
	}

	public static class AttorneyWithdrawalApiResult {
		private final String scenarioName;
		private final Path targetFile;
		private final int pdfCount;
		private final int totalEvaluated;
		private final int matchedCount;
		private final int mismatchedCount;
		private final double matchPercentage;
		private final boolean passed;
		private final List<String> discrepancies;
		private final Path reportPath;

		public AttorneyWithdrawalApiResult(String scenarioName, Path targetFile, int pdfCount,
				int totalEvaluated, int matchedCount, int mismatchedCount,
				double matchPercentage, boolean passed, List<String> discrepancies, Path reportPath) {
			this.scenarioName = scenarioName;
			this.targetFile = targetFile;
			this.pdfCount = pdfCount;
			this.totalEvaluated = totalEvaluated;
			this.matchedCount = matchedCount;
			this.mismatchedCount = mismatchedCount;
			this.matchPercentage = matchPercentage;
			this.passed = passed;
			this.discrepancies = discrepancies != null ? new ArrayList<>(discrepancies) : Collections.emptyList();
			this.reportPath = reportPath;
		}

		public String getScenarioName() { return scenarioName; }
		public Path getTargetFile() { return targetFile; }
		public int getPdfCount() { return pdfCount; }
		public int getTotalEvaluated() { return totalEvaluated; }
		public int getMatchedCount() { return matchedCount; }
		public int getMismatchedCount() { return mismatchedCount; }
		public double getMatchPercentage() { return matchPercentage; }
		public boolean isPassed() { return passed; }
		public List<String> getDiscrepancies() { return discrepancies; }
		public Path getReportPath() { return reportPath; }

		public String getFormattedSummary() {
			StringBuilder sb = new StringBuilder();
			sb.append("====================================================================\n");
			sb.append(String.format(" ATTORNEY WITHDRAWAL LIVE API DATA VERIFICATION: %s\n", passed ? "PASSED [✓]" : "FAILED [✗]"));
			sb.append("====================================================================\n");
			sb.append(String.format(" Intent         : Attorney Withdrawal & Address Change Request\n"));
			sb.append(String.format(" Scenario       : %s\n", scenarioName));
			sb.append(String.format(" Target File    : %s\n", targetFile != null ? targetFile.getFileName() : "N/A"));
			sb.append(String.format(" PDF Documents  : %d\n", pdfCount));
			sb.append(String.format(" Fields Checked : %d (Matched: %d | Mismatched: %d)\n", totalEvaluated, matchedCount, mismatchedCount));
			sb.append(String.format(" Match Score    : %.2f%%\n", matchPercentage));
			if (reportPath != null) {
				sb.append(String.format(" Excel Report   : %s\n", reportPath.toAbsolutePath()));
			}
			sb.append("====================================================================");
			return sb.toString();
		}
	}
}
