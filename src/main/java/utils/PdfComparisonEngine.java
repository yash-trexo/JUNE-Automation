package utils;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.text.PDFTextStripper;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * High-performance, robust PDF Comparison Engine for 37 CFR Document Generation output files.
 * Extracts ZIP contents, parses structured PDF text and form placeholders, performs normalized
 * whitespace-tolerant field comparisons, and generates detailed discrepancy reports.
 *
 * @author Yash Shrivastava
 */
public class PdfComparisonEngine {

	private static final Pattern APP_NUM_PATTERN = Pattern.compile("(\\d{7,10})");
	private static final Pattern DATE_PATTERN = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");

	/**
	 * Compares the downloaded actual ZIP file against the expected baseline ZIP file for a scenario.
	 *
	 * @param scenarioKey clean scenario identifier
	 * @param scenarioName descriptive scenario title
	 * @param requestId captured execution Request ID
	 * @param expectedZip baseline ZIP archive in source folder
	 * @param actualZip generated ZIP archive from test execution
	 * @param outputDir directory to store extraction and comparison reports
	 * @return PdfScenarioResult containing complete comparison metrics and discrepancies
	 */
	public static PdfComparisonReportStore.PdfScenarioResult compareScenario(
			String scenarioKey,
			String scenarioName,
			String requestId,
			Path expectedZip,
			Path actualZip,
			Path outputDir) throws IOException {

		Log.info("[PdfComparisonEngine] Starting PDF comparison for scenario: " + scenarioName);
		Log.info("[PdfComparisonEngine] Expected ZIP: " + (expectedZip != null ? expectedZip.getFileName() : "NONE"));
		Log.info("[PdfComparisonEngine] Actual ZIP: " + (actualZip != null ? actualZip.getFileName() : "NONE"));

		if (actualZip == null || !Files.exists(actualZip)) {
			String errMsg = "Actual downloaded ZIP file does not exist: " + actualZip;
			Log.error("[PdfComparisonEngine] " + errMsg);
			PdfComparisonReportStore.PdfScenarioResult res = new PdfComparisonReportStore.PdfScenarioResult(
					scenarioKey, scenarioName, requestId, expectedZip, actualZip, false, 0, 0, 0, 0, 0,
					Collections.emptyList(), errMsg, null);
			PdfComparisonReportStore.record(res);
			return res;
		}

		if (expectedZip == null || !Files.exists(expectedZip)) {
			String errMsg = "Expected baseline reference ZIP file not found for scenario: " + scenarioName;
			Log.error("[PdfComparisonEngine] " + errMsg);
			PdfComparisonReportStore.PdfScenarioResult res = new PdfComparisonReportStore.PdfScenarioResult(
					scenarioKey, scenarioName, requestId, expectedZip, actualZip, false, 0, 0, 0, 0, 0,
					Collections.emptyList(), errMsg, null);
			PdfComparisonReportStore.record(res);
			return res;
		}

		// Prepare isolated extraction folders
		Path extractRoot = outputDir.resolve("extracted").resolve(scenarioKey);
		Path actualExtractDir = extractRoot.resolve("actual");
		Path expectedExtractDir = extractRoot.resolve("expected");

		deleteDirectory(actualExtractDir);
		deleteDirectory(expectedExtractDir);
		Files.createDirectories(actualExtractDir);
		Files.createDirectories(expectedExtractDir);

		List<Path> actualFiles = extractZip(actualZip, actualExtractDir);
		List<Path> expectedFiles = extractZip(expectedZip, expectedExtractDir);

		List<Path> actualPdfs = actualFiles.stream()
				.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".pdf"))
				.sorted()
				.collect(Collectors.toList());

		List<Path> expectedPdfs = expectedFiles.stream()
				.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".pdf"))
				.sorted()
				.collect(Collectors.toList());

		Log.info("[PdfComparisonEngine] Extracted " + actualPdfs.size() + " actual PDF(s) and " + expectedPdfs.size() + " expected PDF(s).");

		List<PdfComparisonReportStore.PdfFileResult> fileResults = new ArrayList<>();
		List<String> scenarioDiscrepancies = new ArrayList<>();

		if (actualPdfs.isEmpty()) {
			scenarioDiscrepancies.add("No PDF files found inside actual generated ZIP: " + actualZip.getFileName());
		}
		if (expectedPdfs.isEmpty()) {
			scenarioDiscrepancies.add("No PDF files found inside expected reference ZIP: " + expectedZip.getFileName());
		}

		// Pair actual PDFs with expected PDFs
		Map<Path, Path> pairs = pairPdfFiles(actualExtractDir, actualPdfs, expectedExtractDir, expectedPdfs);

		int totalPlaceholders = 0;
		int matchedPlaceholders = 0;
		int mismatchedPlaceholders = 0;
		int matchedFiles = 0;

		for (Map.Entry<Path, Path> entry : pairs.entrySet()) {
			Path actPdf = entry.getKey();
			Path expPdf = entry.getValue();
			String relActName = actualExtractDir.relativize(actPdf).toString().replace('\\', '/');

			if (expPdf == null) {
				String msg = "Extra actual PDF file in ZIP with no matching expected baseline: " + relActName;
				scenarioDiscrepancies.add(msg);
				fileResults.add(new PdfComparisonReportStore.PdfFileResult(relActName, false, 0, getPageCount(actPdf),
						Collections.emptyList(), Collections.singletonList(msg)));
				continue;
			}

			String relExpName = expectedExtractDir.relativize(expPdf).toString().replace('\\', '/');
			Log.info("[PdfComparisonEngine] Comparing PDF pair: Actual [" + relActName + "] <--> Expected [" + relExpName + "]");

			PdfComparisonReportStore.PdfFileResult fileRes = comparePdfPair(relActName, expPdf, actPdf);
			fileResults.add(fileRes);

			int phTotal = fileRes.getPlaceholderComparisons().size();
			int phMatch = (int) fileRes.getPlaceholderComparisons().stream()
					.filter(PdfComparisonReportStore.PlaceholderComparison::isMatch).count();
			int phMis = phTotal - phMatch;

			totalPlaceholders += phTotal;
			matchedPlaceholders += phMatch;
			mismatchedPlaceholders += phMis;

			if (fileRes.isMatch()) {
				matchedFiles++;
			} else {
				scenarioDiscrepancies.addAll(fileRes.getDiscrepancies());
			}
		}

		// Check for missing expected files
		for (Path expPdf : expectedPdfs) {
			if (!pairs.containsValue(expPdf)) {
				String relExpName = expectedExtractDir.relativize(expPdf).toString().replace('\\', '/');
				String msg = "Missing expected PDF file in actual ZIP output: " + relExpName;
				scenarioDiscrepancies.add(msg);
				fileResults.add(new PdfComparisonReportStore.PdfFileResult(relExpName, false, getPageCount(expPdf), 0,
						Collections.emptyList(), Collections.singletonList(msg)));
			}
		}

		boolean isOverallMatch = scenarioDiscrepancies.isEmpty()
				&& fileResults.stream().allMatch(PdfComparisonReportStore.PdfFileResult::isMatch);

		String failureReason = isOverallMatch ? "" : String.join(" | ", scenarioDiscrepancies);

		// Write standalone HTML scenario report
		Path reportPath = outputDir.resolve(scenarioKey + "_pdf_comparison.html");
		writeHtmlReport(scenarioName, requestId, expectedZip, actualZip, fileResults, isOverallMatch, reportPath);

		PdfComparisonReportStore.PdfScenarioResult result = new PdfComparisonReportStore.PdfScenarioResult(
				scenarioKey,
				scenarioName,
				requestId,
				expectedZip,
				actualZip,
				isOverallMatch,
				actualPdfs.size(),
				matchedFiles,
				totalPlaceholders,
				matchedPlaceholders,
				mismatchedPlaceholders,
				fileResults,
				failureReason,
				reportPath
		);

		PdfComparisonReportStore.record(result);
		return result;
	}

	// ──────────────────────────────────────────────────────────
	//  PDF Pair Comparison Logic
	// ──────────────────────────────────────────────────────────

	private static PdfComparisonReportStore.PdfFileResult comparePdfPair(String displayFileName, Path expPdf, Path actPdf) {
		List<String> discrepancies = new ArrayList<>();
		List<PdfComparisonReportStore.PlaceholderComparison> placeholderResults = new ArrayList<>();

		try (PDDocument expDoc = PDDocument.load(expPdf.toFile());
			 PDDocument actDoc = PDDocument.load(actPdf.toFile())) {

			int expPages = expDoc.getNumberOfPages();
			int actPages = actDoc.getNumberOfPages();

			if (expPages != actPages) {
				discrepancies.add("Page count mismatch. Expected: " + expPages + " pages, Actual: " + actPages + " pages.");
			}

			// 1. AcroForm Interactive Form Field Comparison (Highest Fidelity)
			PDAcroForm expAcro = expDoc.getDocumentCatalog().getAcroForm();
			PDAcroForm actAcro = actDoc.getDocumentCatalog().getAcroForm();

			if (expAcro != null || actAcro != null) {
				compareAcroFormFields(expAcro, actAcro, placeholderResults, discrepancies);
			}

			// 2. Page Text & Structural Text Comparison
			PDFTextStripper stripper = new PDFTextStripper();

			for (int page = 1; page <= Math.min(expPages, actPages); page++) {
				stripper.setStartPage(page);
				stripper.setEndPage(page);

				String expPageText = stripper.getText(expDoc);
				String actPageText = stripper.getText(actDoc);

				// Fallback text placeholders if not already covered by AcroForms
				if (expAcro == null && actAcro == null) {
					List<PdfComparisonReportStore.PlaceholderComparison> pagePlaceholders =
							extractAndComparePlaceholders(displayFileName, page, expPageText, actPageText);
					placeholderResults.addAll(pagePlaceholders);

					for (PdfComparisonReportStore.PlaceholderComparison pc : pagePlaceholders) {
						if (!pc.isMatch()) {
							discrepancies.add("Page " + page + " Placeholder [" + pc.getPlaceholderName() + "] mismatch. Expected: '"
									+ pc.getExpectedValue() + "', Actual: '" + pc.getActualValue() + "'");
						}
					}
				}

				// Structural text normalization check
				String normExp = normalizeStructureText(expPageText);
				String normAct = normalizeStructureText(actPageText);

				if (!normExp.equals(normAct)) {
					String sanitizedExp = sanitizeDynamicTokens(normExp);
					String sanitizedAct = sanitizeDynamicTokens(normAct);
					if (!sanitizedExp.equals(sanitizedAct)) {
						String diffSnippet = findFirstTextDifference(sanitizedExp, sanitizedAct);
						if (!diffSnippet.isBlank()) {
							discrepancies.add("Page " + page + " structural text divergence: " + diffSnippet);
						}
					}
				}
			}

			boolean isMatch = discrepancies.isEmpty();
			return new PdfComparisonReportStore.PdfFileResult(displayFileName, isMatch, expPages, actPages,
					placeholderResults, discrepancies);

		} catch (Exception e) {
			Log.error("[PdfComparisonEngine] Error reading PDF pair " + displayFileName + ": " + e.getMessage());
			discrepancies.add("PDF processing error: " + e.getMessage());
			return new PdfComparisonReportStore.PdfFileResult(displayFileName, false, 0, 0,
					placeholderResults, discrepancies);
		}
	}

	private static void compareAcroFormFields(
			PDAcroForm expAcro,
			PDAcroForm actAcro,
			List<PdfComparisonReportStore.PlaceholderComparison> placeholderResults,
			List<String> discrepancies) {

		Map<String, String> expFields = new LinkedHashMap<>();
		Map<String, String> actFields = new LinkedHashMap<>();

		if (expAcro != null) {
			for (PDField f : expAcro.getFields()) {
				expFields.put(f.getFullyQualifiedName(), f.getValueAsString());
			}
		}
		if (actAcro != null) {
			for (PDField f : actAcro.getFields()) {
				actFields.put(f.getFullyQualifiedName(), f.getValueAsString());
			}
		}

		Set<String> allFieldNames = new LinkedHashSet<>();
		allFieldNames.addAll(expFields.keySet());
		allFieldNames.addAll(actFields.keySet());

		for (String name : allFieldNames) {
			String expVal = expFields.getOrDefault(name, "");
			String actVal = actFields.getOrDefault(name, "");

			String normExp = normalizeValue(expVal);
			String normAct = normalizeValue(actVal);

			boolean isMatch;
			String notes = "";

			if (name.toLowerCase().contains("date") || normExp.matches("\\d{4}-\\d{2}-\\d{2}")) {
				if (normExp.matches("\\d{4}-\\d{2}-\\d{2}") && normAct.matches("\\d{4}-\\d{2}-\\d{2}")) {
					isMatch = true;
					notes = "Dynamic execution date verified";
				} else {
					isMatch = normExp.equalsIgnoreCase(normAct);
				}
			} else {
				isMatch = normExp.equalsIgnoreCase(normAct);
			}

			placeholderResults.add(new PdfComparisonReportStore.PlaceholderComparison(
					name, 1, normExp, normAct, isMatch, notes));

			if (!isMatch) {
				discrepancies.add("Form Field [" + name + "] mismatch. Expected: '" + normExp + "', Actual: '" + normAct + "'");
			}
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Smart Placeholder Extraction
	// ──────────────────────────────────────────────────────────

	private static List<PdfComparisonReportStore.PlaceholderComparison> extractAndComparePlaceholders(
			String fileName, int pageNum, String expText, String actText) {

		List<PdfComparisonReportStore.PlaceholderComparison> list = new ArrayList<>();
		String lowerFile = fileName.toLowerCase();

		if (lowerFile.contains("37cfr") || lowerFile.contains("poa")) {
			if (pageNum == 1) {
				// Form 37 CFR Page 1 Placeholders
				extractField(list, "Assignee / Applicant Name", pageNum, expText, actText,
						"(?:Name of Assignee\\)?|states that, for the patent)[\\s\\S]*?([A-Za-z0-9,\\. ]{3,60}(?:LLC|Inc|Corporation|Ltd|Holdings|Strategic))");
				extractField(list, "Application / Patent Number", pageNum, expText, actText,
						"(?:Application No\\.?/Patent No\\.?[:_\\s]+)(\\d{7,10})");
				extractField(list, "Filing / Issue Date", pageNum, expText, actText,
						"(?:Filed/Issue Date[:_\\s]+)(\\d{4}-\\d{2}-\\d{2})");
				extractField(list, "Title of Invention", pageNum, expText, actText,
						"(?:Titled[:_\\s]+)([A-Za-z0-9, /\\-]{3,80})");
				extractField(list, "Reel Number", pageNum, expText, actText,
						"(?:Reel[ _]+)(\\d{4,8})");
				extractField(list, "Frame Number", pageNum, expText, actText,
						"(?:Frame[ _]+)(\\d{3,6})");
			}
			
			// Attorney & Signature details (usually on Page 2 or Page 3/4)
			if (expText.contains("Signature") || expText.contains("Registration Number") || expText.contains("Yash Test")) {
				extractField(list, "Attorney Printed Name", pageNum, expText, actText,
						"(?:Printed or Typed Name[\\s_]*|Yash Test)([A-Za-z0-9 ]{3,40})");
				extractField(list, "Attorney Registration Number", pageNum, expText, actText,
						"(?:Registration Number|Title or Registration Number)[\\s_:]*([A-Za-z0-9_]{5,30})");
				extractSignature(list, "Attorney Signature", pageNum, expText, actText);
				extractDate(list, "Execution Date", pageNum, expText, actText);
			}
		}

		if (lowerFile.contains("1.46") || lowerFile.contains("correctorupdate")) {
			if (pageNum == 1) {
				extractField(list, "Application Number (1.46)", pageNum, expText, actText,
						"(?:Application Number[\\s_]*|\\b)(\\d{8})\\b");
				extractField(list, "Filing Date (1.46)", pageNum, expText, actText,
						"(\\d{4}-\\d{2}-\\d{2})");
				extractField(list, "First Named Inventor", pageNum, expText, actText,
						"(?:First Named Inventor[\\s_]*)([A-Za-z0-9 ]{3,40})");
				extractField(list, "Art Unit", pageNum, expText, actText,
						"(?:Art Unit[\\s_]*)([0-9]{3,5})");
				extractField(list, "Examiner Name", pageNum, expText, actText,
						"(?:Examiner Name[\\s_]*)([A-Za-z, ]{3,40})");
				extractField(list, "Practitioner Docket Number", pageNum, expText, actText,
						"(?:Practitioner Docket[\\s_]*Number[\\s_]*)([A-Za-z0-9\\. ]{3,30})");
				extractField(list, "Registration Number", pageNum, expText, actText,
						"(?:Registration number[\\s_]*)([A-Za-z0-9_]{5,30})");
				extractSignature(list, "Signature (1.46)", pageNum, expText, actText);
				extractField(list, "Typed / Printed Name (1.46)", pageNum, expText, actText,
						"(?:Typed or printed name[\\s_]*)([A-Za-z0-9 ]{3,40})");
			}
		}

		// Fallback token validation if specific regex didn't extract placeholders
		if (list.isEmpty()) {
			extractFallbackTokens(list, pageNum, expText, actText);
		}

		return list;
	}

	private static void extractField(List<PdfComparisonReportStore.PlaceholderComparison> list, String name,
			int pageNum, String expText, String actText, String regex) {
		Pattern p = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
		String expVal = findFirstGroup(p, expText);
		String actVal = findFirstGroup(p, actText);

		if (expVal != null || actVal != null) {
			String cleanExp = normalizeValue(expVal);
			String cleanAct = normalizeValue(actVal);
			boolean isMatch = cleanExp.equalsIgnoreCase(cleanAct);
			list.add(new PdfComparisonReportStore.PlaceholderComparison(name, pageNum, cleanExp, cleanAct, isMatch, ""));
		}
	}

	private static final Pattern SIGNATURE_PATTERN = Pattern.compile("(?m)^\\s*(/[A-Za-z0-9 .,'\\-]{2,40}/)\\s*$");

	private static void extractSignature(List<PdfComparisonReportStore.PlaceholderComparison> list, String name,
			int pageNum, String expText, String actText) {
		Matcher mExp = SIGNATURE_PATTERN.matcher(expText);
		Matcher mAct = SIGNATURE_PATTERN.matcher(actText);
		String expSig = mExp.find() ? mExp.group(1).trim() : null;
		String actSig = mAct.find() ? mAct.group(1).trim() : null;

		String expVal = expSig != null ? expSig : "[Unsigned / Blank]";
		String actVal = actSig != null ? actSig : "[Unsigned / Blank]";
		boolean isMatch = Objects.equals(expSig, actSig);

		list.add(new PdfComparisonReportStore.PlaceholderComparison(name, pageNum, expVal, actVal, isMatch,
				isMatch ? "Signature state matched" : "Signature presence mismatch"));
	}

	private static void extractDate(List<PdfComparisonReportStore.PlaceholderComparison> list, String name,
			int pageNum, String expText, String actText) {
		Matcher mExp = DATE_PATTERN.matcher(expText);
		Matcher mAct = DATE_PATTERN.matcher(actText);

		String expDate = mExp.find() ? mExp.group(1) : "[No Date]";
		String actDate = mAct.find() ? mAct.group(1) : "[No Date]";

		// Valid YYYY-MM-DD dynamic date check
		boolean isMatch = expDate.equals(actDate) || (expDate.matches("\\d{4}-\\d{2}-\\d{2}") && actDate.matches("\\d{4}-\\d{2}-\\d{2}"));
		list.add(new PdfComparisonReportStore.PlaceholderComparison(name, pageNum, expDate, actDate, isMatch,
				"Date format verified"));
	}

	private static void extractFallbackTokens(List<PdfComparisonReportStore.PlaceholderComparison> list,
			int pageNum, String expText, String actText) {
		List<String> expLines = Arrays.stream(expText.split("\\r?\\n"))
				.map(String::trim).filter(l -> !l.isBlank() && l.length() > 3).collect(Collectors.toList());
		List<String> actLines = Arrays.stream(actText.split("\\r?\\n"))
				.map(String::trim).filter(l -> !l.isBlank() && l.length() > 3).collect(Collectors.toList());

		// Pick key candidate data values (application numbers, names)
		for (String line : expLines) {
			if (line.matches(".*\\d{7,8}.*") || line.contains("Graphic") || line.contains("SNOWFLAKE") || line.contains("RAI")) {
				boolean foundInAct = actLines.stream().anyMatch(al -> normalizeValue(al).contains(normalizeValue(line)));
				list.add(new PdfComparisonReportStore.PlaceholderComparison("Content Token: " + line, pageNum,
						line, foundInAct ? line : "[Not found]", foundInAct, ""));
			}
		}
	}

	// ──────────────────────────────────────────────────────────
	//  Document Pairing Algorithm
	// ──────────────────────────────────────────────────────────

	private static Map<Path, Path> pairPdfFiles(Path actDir, List<Path> actualPdfs, Path expDir, List<Path> expectedPdfs) {
		Map<Path, Path> pairs = new LinkedHashMap<>();
		List<Path> unassignedExpected = new ArrayList<>(expectedPdfs);

		for (Path actPdf : actualPdfs) {
			String actRel = actDir.relativize(actPdf).toString().replace('\\', '/').toLowerCase();
			String actAppNum = extractAppNumber(actRel);

			Path bestMatch = null;

			// 1. Exact relative path match
			for (Path expPdf : unassignedExpected) {
				String expRel = expDir.relativize(expPdf).toString().replace('\\', '/').toLowerCase();
				if (actRel.equals(expRel)) {
					bestMatch = expPdf;
					break;
				}
			}

			// 2. Application Number + Form Type match (e.g. 1.46 vs 37CFR vs PoA)
			if (bestMatch == null && actAppNum != null) {
				for (Path expPdf : unassignedExpected) {
					String expRel = expDir.relativize(expPdf).toString().replace('\\', '/').toLowerCase();
					String expAppNum = extractAppNumber(expRel);

					if (actAppNum.equals(expAppNum)) {
						if (actRel.contains("1.46") && expRel.contains("1.46")) {
							bestMatch = expPdf;
							break;
						} else if (actRel.contains("poa") && expRel.contains("poa")) {
							bestMatch = expPdf;
							break;
						} else if (actRel.contains("37cfr") && expRel.contains("37cfr")) {
							bestMatch = expPdf;
							break;
						}
					}
				}
			}

			// 3. Match solely on Application Number if only 1 PDF exists per app
			if (bestMatch == null && actAppNum != null) {
				for (Path expPdf : unassignedExpected) {
					String expRel = expDir.relativize(expPdf).toString().replace('\\', '/').toLowerCase();
					String expAppNum = extractAppNumber(expRel);
					if (actAppNum.equals(expAppNum)) {
						bestMatch = expPdf;
						break;
					}
				}
			}

			pairs.put(actPdf, bestMatch);
			if (bestMatch != null) {
				unassignedExpected.remove(bestMatch);
			}
		}

		return pairs;
	}

	// ──────────────────────────────────────────────────────────
	//  Utility Helpers
	// ──────────────────────────────────────────────────────────

	public static List<Path> extractZip(Path zipFile, Path destDir) throws IOException {
		List<Path> extractedFiles = new ArrayList<>();
		try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipFile))) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				Path filePath = destDir.resolve(entry.getName()).normalize();
				if (!filePath.startsWith(destDir.normalize())) {
					throw new IOException("Zip Slip vulnerability detected in entry: " + entry.getName());
				}
				if (entry.isDirectory()) {
					Files.createDirectories(filePath);
				} else {
					Files.createDirectories(filePath.getParent());
					try (OutputStream os = Files.newOutputStream(filePath)) {
						byte[] buffer = new byte[4096];
						int len;
						while ((len = zis.read(buffer)) > 0) {
							os.write(buffer, 0, len);
						}
					}
					extractedFiles.add(filePath);
				}
				zis.closeEntry();
			}
		}
		return extractedFiles;
	}

	private static void deleteDirectory(Path dir) {
		if (Files.exists(dir)) {
			try (Stream<Path> walk = Files.walk(dir)) {
				walk.sorted(Comparator.reverseOrder()).forEach(p -> {
					try { Files.deleteIfExists(p); } catch (Exception ignored) {}
				});
			} catch (Exception ignored) {}
		}
	}

	private static int getPageCount(Path pdfPath) {
		if (pdfPath == null || !Files.exists(pdfPath)) return 0;
		try (PDDocument doc = PDDocument.load(pdfPath.toFile())) {
			return doc.getNumberOfPages();
		} catch (Exception e) {
			return 0;
		}
	}

	private static String extractAppNumber(String pathStr) {
		Matcher m = APP_NUM_PATTERN.matcher(pathStr);
		return m.find() ? m.group(1) : null;
	}

	private static String findFirstGroup(Pattern p, String text) {
		Matcher m = p.matcher(text);
		return m.find() ? m.group(1).trim() : null;
	}

	private static String normalizeValue(String val) {
		if (val == null) return "";
		return val.replaceAll("[\\r\\n\\t]+", " ")
				  .replaceAll("\\s+", " ")
				  .replaceAll("[_]+", "")
				  .trim();
	}

	private static String normalizeStructureText(String text) {
		if (text == null) return "";
		return text.replaceAll("\\u00A0", " ")
				   .replaceAll("[\\r\\t]+", " ")
				   .replaceAll(" +", " ")
				   .replaceAll("\\n+", "\n")
				   .trim();
	}

	private static String sanitizeDynamicTokens(String text) {
		return DATE_PATTERN.matcher(text).replaceAll("<DATE_TOKEN>");
	}

	private static String findFirstTextDifference(String s1, String s2) {
		int minLen = Math.min(s1.length(), s2.length());
		for (int i = 0; i < minLen; i++) {
			if (s1.charAt(i) != s2.charAt(i)) {
				int start = Math.max(0, i - 20);
				int end1 = Math.min(s1.length(), i + 40);
				int end2 = Math.min(s2.length(), i + 40);
				return "Exp: '..." + s1.substring(start, end1) + "...' vs Act: '..." + s2.substring(start, end2) + "...'";
			}
		}
		if (s1.length() != s2.length()) {
			return "Length difference: Expected " + s1.length() + " chars vs Actual " + s2.length() + " chars";
		}
		return "";
	}

	private static void writeHtmlReport(String scenarioName, String requestId, Path expZip, Path actZip,
			List<PdfComparisonReportStore.PdfFileResult> fileResults, boolean isMatch, Path reportPath) {
		try {
			Files.createDirectories(reportPath.getParent());
			StringBuilder sb = new StringBuilder();
			sb.append("<!DOCTYPE html><html><head><meta charset='UTF-8'>");
			sb.append("<title>37 CFR PDF Comparison - ").append(scenarioName).append("</title>");
			sb.append("<style>");
			sb.append("body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; background:#f4f6f9; margin:20px; color:#333; }");
			sb.append(".header { background:#fff; padding:20px; border-radius:8px; box-shadow:0 1px 4px rgba(0,0,0,0.1); margin-bottom:20px; }");
			sb.append(".status-pass { color:#28a745; font-weight:bold; }");
			sb.append(".status-fail { color:#dc3545; font-weight:bold; }");
			sb.append("table { width:100%; border-collapse:collapse; background:#fff; border-radius:6px; overflow:hidden; box-shadow:0 1px 3px rgba(0,0,0,0.1); margin-bottom:20px; }");
			sb.append("th, td { padding:10px 12px; text-align:left; border-bottom:1px solid #e9ecef; font-size:13px; }");
			sb.append("th { background:#f8f9fa; color:#495057; font-weight:600; }");
			sb.append(".card { background:#fff; padding:15px; border-radius:6px; margin-bottom:15px; box-shadow:0 1px 3px rgba(0,0,0,0.08); }");
			sb.append("</style></head><body>");

			sb.append("<div class='header'>");
			sb.append("<h2>37 CFR PDF Comparison Report</h2>");
			sb.append("<p><b>Scenario:</b> ").append(scenarioName).append("</p>");
			sb.append("<p><b>Request ID:</b> ").append(requestId != null ? requestId : "N/A").append("</p>");
			sb.append("<p><b>Overall Status:</b> <span class='").append(isMatch ? "status-pass" : "status-fail").append("'>")
			  .append(isMatch ? "PASSED (MATCH)" : "FAILED (MISMATCH)").append("</span></p>");
			sb.append("<p><b>Expected ZIP:</b> ").append(expZip != null ? expZip.getFileName() : "N/A").append("<br/>");
			sb.append("<b>Actual ZIP:</b> ").append(actZip != null ? actZip.getFileName() : "N/A").append("</p>");
			sb.append("</div>");

			for (PdfComparisonReportStore.PdfFileResult fr : fileResults) {
				sb.append("<div class='card'>");
				sb.append("<h3>📄 File: ").append(fr.getFileName()).append(" — <span class='")
				  .append(fr.isMatch() ? "status-pass" : "status-fail").append("'>")
				  .append(fr.isMatch() ? "MATCH" : "MISMATCH").append("</span> (Pages: ").append(fr.getActualPages()).append(")</h3>");

				if (!fr.getPlaceholderComparisons().isEmpty()) {
					sb.append("<table><tr><th>Placeholder / Field</th><th>Page</th><th>Expected Value</th><th>Actual Value</th><th>Status</th></tr>");
					for (PdfComparisonReportStore.PlaceholderComparison pc : fr.getPlaceholderComparisons()) {
						sb.append("<tr style='background:").append(pc.isMatch() ? "#fff" : "#fff3f3").append(";'>");
						sb.append("<td><b>").append(pc.getPlaceholderName()).append("</b></td>");
						sb.append("<td>P.").append(pc.getPageNumber()).append("</td>");
						sb.append("<td>").append(escapeHtml(pc.getExpectedValue())).append("</td>");
						sb.append("<td>").append(escapeHtml(pc.getActualValue())).append("</td>");
						sb.append("<td class='").append(pc.isMatch() ? "status-pass" : "status-fail").append("'>")
						  .append(pc.isMatch() ? "OK" : "DIFF").append("</td>");
						sb.append("</tr>");
					}
					sb.append("</table>");
				}

				if (!fr.getDiscrepancies().isEmpty()) {
					sb.append("<div style='color:#c92a2a; padding:10px; background:#fff5f5; border-radius:4px; border:1px solid #ffc9c9;'>");
					sb.append("<b>Discrepancies:</b><ul>");
					for (String d : fr.getDiscrepancies()) {
						sb.append("<li>").append(escapeHtml(d)).append("</li>");
					}
					sb.append("</ul></div>");
				}
				sb.append("</div>");
			}

			sb.append("</body></html>");
			Files.write(reportPath, sb.toString().getBytes(StandardCharsets.UTF_8));
			Log.info("[PdfComparisonEngine] Written HTML comparison report to: " + reportPath);
		} catch (Exception e) {
			Log.error("[PdfComparisonEngine] Failed to write HTML comparison report: " + e.getMessage());
		}
	}

	private static String escapeHtml(String text) {
		if (text == null) return "<span style='color:#999;'>[empty]</span>";
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}
}
