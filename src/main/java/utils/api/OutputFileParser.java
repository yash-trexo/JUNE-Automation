package utils.api;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import utils.Log;

/**
 * Universal Output File Parser.
 * Extracts structured data records (List of Map<ColumnName, CellValue>)
 * from Excel (.xlsx, .xls), CSV, JSON, and PDF files.
 *
 * @author Yash Shrivastava
 */
public class OutputFileParser {

	private static final DataFormatter FORMATTER = new DataFormatter();
	private static final Gson GSON = new Gson();

	/**
	 * Automatically inspects the file extension and parses into a list of row maps.
	 */
	public static List<Map<String, String>> parse(Path filePath) throws IOException {
		if (filePath == null || !Files.exists(filePath)) {
			throw new IllegalArgumentException("File path does not exist: " + filePath);
		}

		String fileName = filePath.getFileName().toString().toLowerCase();
		if (fileName.endsWith(".xlsx") || fileName.endsWith(".xls")) {
			return parseExcel(filePath, 0, 0);
		} else if (fileName.endsWith(".csv")) {
			return parseCsv(filePath, ",");
		} else if (fileName.endsWith(".tsv") || fileName.endsWith(".txt")) {
			return parseCsv(filePath, "\t");
		} else if (fileName.endsWith(".json")) {
			return parseJson(filePath);
		} else if (fileName.endsWith(".pdf")) {
			return parsePdf(filePath);
		} else {
			throw new UnsupportedOperationException("Unsupported file type for tabular parsing: " + fileName);
		}
	}

	// ─── Excel Parsing ──────────────────────────────────────────

	/**
	 * Parses an Excel sheet into a list of map records keyed by header row names.
	 *
	 * @param filePath       Path to the excel file
	 * @param sheetIndex     0-based sheet index
	 * @param headerRowIndex 0-based index of the row containing column headers
	 * @return List of Row Maps (Header -> Value)
	 */
	public static List<Map<String, String>> parseExcel(Path filePath, int sheetIndex, int headerRowIndex)
			throws IOException {
		Log.info(String.format("[OutputFileParser] Parsing Excel: %s (Sheet %d, Header Row %d)",
				filePath.getFileName(), sheetIndex, headerRowIndex));

		try (InputStream is = Files.newInputStream(filePath); Workbook workbook = WorkbookFactory.create(is)) {
			if (sheetIndex >= workbook.getNumberOfSheets()) {
				throw new IllegalArgumentException(String.format("Sheet index %d out of bounds (Workbook has %d sheets)",
						sheetIndex, workbook.getNumberOfSheets()));
			}

			Sheet sheet = workbook.getSheetAt(sheetIndex);
			FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();

			Row headerRow = sheet.getRow(headerRowIndex);
			if (headerRow == null) {
				throw new IllegalArgumentException("Header row " + headerRowIndex + " is empty in " + filePath);
			}

			// Read headers
			List<String> headers = new ArrayList<>();
			short lastCell = headerRow.getLastCellNum();
			for (int i = 0; i < lastCell; i++) {
				Cell cell = headerRow.getCell(i);
				String headerVal = cell == null ? "" : FORMATTER.formatCellValue(cell, evaluator).trim();
				headers.add(headerVal);
			}

			List<Map<String, String>> rows = new ArrayList<>();
			int lastRowNum = sheet.getLastRowNum();

			for (int r = headerRowIndex + 1; r <= lastRowNum; r++) {
				Row row = sheet.getRow(r);
				if (row == null) {
					continue;
				}

				Map<String, String> rowMap = new LinkedHashMap<>();
				boolean hasData = false;

				for (int c = 0; c < headers.size(); c++) {
					String header = headers.get(c);
					if (header.isEmpty()) {
						header = "Column_" + (c + 1);
					}

					Cell cell = row.getCell(c);
					String cellValue = cell == null ? "" : FORMATTER.formatCellValue(cell, evaluator).trim();
					rowMap.put(header, cellValue);

					if (!cellValue.isEmpty()) {
						hasData = true;
					}
				}

				if (hasData) {
					rows.add(rowMap);
				}
			}

			Log.info(String.format("[OutputFileParser] Successfully extracted %d rows with %d columns from Excel",
					rows.size(), headers.size()));
			return rows;
		}
	}

	// ─── CSV Parsing ────────────────────────────────────────────

	public static List<Map<String, String>> parseCsv(Path filePath, String delimiter) throws IOException {
		Log.info(String.format("[OutputFileParser] Parsing CSV: %s (Delimiter: '%s')", filePath.getFileName(), delimiter));
		List<Map<String, String>> records = new ArrayList<>();

		try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
			String headerLine = reader.readLine();
			if (headerLine == null || headerLine.trim().isEmpty()) {
				return records;
			}

			String[] headers = splitCsvLine(headerLine, delimiter);
			String line;
			while ((line = reader.readLine()) != null) {
				line = line.trim();
				if (line.isEmpty()) {
					continue;
				}

				String[] values = splitCsvLine(line, delimiter);
				Map<String, String> rowMap = new LinkedHashMap<>();
				for (int i = 0; i < headers.length; i++) {
					String header = headers[i].trim();
					String val = (i < values.length) ? values[i].trim() : "";
					rowMap.put(header, val);
				}
				records.add(rowMap);
			}
		}

		Log.info(String.format("[OutputFileParser] Successfully extracted %d rows from CSV", records.size()));
		return records;
	}

	private static String[] splitCsvLine(String line, String delimiter) {
		// Basic CSV splitter with quote-handling
		if (",".equals(delimiter)) {
			return line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1);
		}
		return line.split(delimiter, -1);
	}

	// ─── JSON File Parsing ──────────────────────────────────────

	public static List<Map<String, String>> parseJson(Path filePath) throws IOException {
		String jsonContent = Files.readString(filePath, StandardCharsets.UTF_8);
		JsonElement root = JsonParser.parseString(jsonContent);

		List<Map<String, String>> result = new ArrayList<>();
		if (root.isJsonArray()) {
			for (JsonElement el : root.getAsJsonArray()) {
				if (el.isJsonObject()) {
					Map<String, Object> raw = GSON.fromJson(el, new TypeToken<Map<String, Object>>() {}.getType());
					result.add(convertToStringMap(raw));
				}
			}
		} else if (root.isJsonObject()) {
			Map<String, Object> raw = GSON.fromJson(root, new TypeToken<Map<String, Object>>() {}.getType());
			result.add(convertToStringMap(raw));
		}
		return result;
	}

	// ─── PDF Parsing ────────────────────────────────────────────

	public static List<Map<String, String>> parsePdf(Path filePath) throws IOException {
		Log.info("[OutputFileParser] Extracting text content from PDF: " + filePath.getFileName());
		List<Map<String, String>> records = new ArrayList<>();

		try (PDDocument document = PDDocument.load(filePath.toFile())) {
			PDFTextStripper stripper = new PDFTextStripper();
			String text = stripper.getText(document);

			Map<String, String> docRecord = new LinkedHashMap<>();
			docRecord.put("TotalPages", String.valueOf(document.getNumberOfPages()));
			docRecord.put("FullText", text);
			docRecord.put("FileName", filePath.getFileName().toString());
			records.add(docRecord);
		}

		return records;
	}

	private static Map<String, String> convertToStringMap(Map<String, Object> rawMap) {
		Map<String, String> stringMap = new LinkedHashMap<>();
		for (Map.Entry<String, Object> entry : rawMap.entrySet()) {
			stringMap.put(entry.getKey(), entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
		}
		return stringMap;
	}
}
