package pages.oashelldraft.helpers;

import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.testng.Assert;
import utils.Log;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class OAShellZipValidator {

    private static final String SHELL_RESPONSE_MARKER = "Shell Response to NFOA";
    private static final String CLAIMS_ENTRY = "Claims.docx";
    private static final String REFERENCES_FOLDER = "References/";
    private static final String DOCX_SUFFIX = ".docx";
    private static final String PDF_SUFFIX = ".pdf";

    // Observed live: the draft says "of which claim is independent" (blank) without claims
    // and "of which claim 1 is independent" once claims are supplied.
    private static final String INDEPENDENT_BLANK = "of which claim is independent";
    private static final String INDEPENDENT_FILLED_TEMPLATE = "of which claim %s is independent";

    private static final Pattern CLAIM_START = Pattern.compile("^(\\d+)\\.\\s");
    private static final Pattern DEPENDENT_CLAIM = Pattern.compile("(?i)\\b(of|to|in|with) claims?\\s+\\d+");

    private OAShellZipValidator() {
        // static utility - no instances
    }

    public static void assertPackageWithoutClaims(Path zipFile, String appNumber, Path claimsFixture) throws IOException {
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            String shellText = assertCommonContent(zip, appNumber);

            Assert.assertNull(zip.getEntry(CLAIMS_ENTRY),
                    "Package for a no-claims request must not contain " + CLAIMS_ENTRY);

            for (String claim : claimParagraphs(claimsFixture)) {
                Assert.assertFalse(shellText.contains(claim),
                        "Shell Response contains claim text although no claims were uploaded: " + claim);
            }
            Assert.assertTrue(shellText.contains(INDEPENDENT_BLANK),
                    "Shell Response without claims should still read '" + INDEPENDENT_BLANK + "'");
            Log.pass("No-claims package verified - no Claims.docx, claim text absent from the Shell Response");
        }
    }

    public static void assertPackageWithClaims(Path zipFile, String appNumber, Path claimsFixture) throws IOException {
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            String shellText = assertCommonContent(zip, appNumber);

            ZipEntry claimsEntry = zip.getEntry(CLAIMS_ENTRY);
            Assert.assertNotNull(claimsEntry, "Package for a with-claims request must contain " + CLAIMS_ENTRY);
            Assert.assertTrue(claimsEntry.getSize() > 0, CLAIMS_ENTRY + " is empty");

            String uploadedText = normalize(docxText(claimsFixture));
            String bundledText = normalize(docxText(zip, claimsEntry));
            Assert.assertEquals(bundledText, uploadedText,
                    CLAIMS_ENTRY + " in the package does not match the uploaded claims file");

            List<String> claims = claimParagraphs(claimsFixture);
            Assert.assertFalse(claims.isEmpty(), "No numbered claims found in fixture " + claimsFixture);
            for (String claim : claims) {
                Assert.assertTrue(shellText.contains(claim),
                        "Shell Response is missing uploaded claim text: " + claim);
            }

            List<String> independent = independentClaimNumbers(claims);
            if (independent.size() == 1) {
                String expected = String.format(INDEPENDENT_FILLED_TEMPLATE, independent.get(0));
                Assert.assertTrue(shellText.contains(expected),
                        "Shell Response should read '" + expected + "' once claims are uploaded");
            }
            Log.pass("With-claims package verified - Claims.docx matches the upload, {} claim(s) present in the Shell Response",
                    claims.size());
        }
    }

    // Shared checks. Returns the normalized Shell Response text for scenario-specific assertions.
    private static String assertCommonContent(ZipFile zip, String appNumber) throws IOException {
        List<ZipEntry> files = new ArrayList<>();
        zip.stream().filter(e -> !e.isDirectory()).forEach(files::add);
        Assert.assertFalse(files.isEmpty(), "Package zip has no files");

        for (ZipEntry entry : files) {
            Assert.assertTrue(entry.getSize() > 0, "Zero-byte entry in package: " + entry.getName());
        }

        List<ZipEntry> shells = topLevel(files, e -> e.contains(SHELL_RESPONSE_MARKER) && e.endsWith(DOCX_SUFFIX));
        Assert.assertEquals(shells.size(), 1,
                "Expected exactly one '" + SHELL_RESPONSE_MARKER + "' DOCX at the top level but found " + names(shells));

        Assert.assertNotNull(zip.getEntry("rejection_" + appNumber + DOCX_SUFFIX),
                "Package is missing rejection_" + appNumber + DOCX_SUFFIX);

        List<ZipEntry> rejectionPdfs = topLevel(files,
                e -> e.toLowerCase().contains("rejection") && e.toLowerCase().endsWith(PDF_SUFFIX));
        Assert.assertEquals(rejectionPdfs.size(), 1,
                "Expected exactly one rejection PDF at the top level but found " + names(rejectionPdfs));
        assertPdfHeader(zip, rejectionPdfs.get(0));

        List<ZipEntry> references = new ArrayList<>();
        for (ZipEntry entry : files) {
            if (entry.getName().startsWith(REFERENCES_FOLDER) && entry.getName().toLowerCase().endsWith(PDF_SUFFIX)) {
                references.add(entry);
            }
        }
        Assert.assertFalse(references.isEmpty(), "References/ folder has no PDF files");
        for (ZipEntry reference : references) {
            assertPdfHeader(zip, reference);
        }

        Log.info("Package content OK for {}: shell=[{}], rejection pdf=[{}], {} reference PDF(s)",
                appNumber, shells.get(0).getName(), rejectionPdfs.get(0).getName(), references.size());
        return normalize(docxText(zip, shells.get(0)));
    }

    private static List<ZipEntry> topLevel(List<ZipEntry> files, java.util.function.Predicate<String> nameFilter) {
        List<ZipEntry> matches = new ArrayList<>();
        for (ZipEntry entry : files) {
            String name = entry.getName();
            if (name.indexOf('/') < 0 && nameFilter.test(name)) {
                matches.add(entry);
            }
        }
        return matches;
    }

    private static List<String> names(List<ZipEntry> entries) {
        List<String> names = new ArrayList<>();
        entries.forEach(e -> names.add(e.getName()));
        return names;
    }

    private static void assertPdfHeader(ZipFile zip, ZipEntry entry) throws IOException {
        try (InputStream in = zip.getInputStream(entry)) {
            byte[] header = new byte[5];
            Assert.assertEquals(in.read(header), 5, "Could not read the PDF header of " + entry.getName());
            Assert.assertEquals(new String(header, StandardCharsets.US_ASCII), "%PDF-",
                    "Not a PDF (bad header): " + entry.getName());
        }
    }

    // ── DOCX helpers ─────────────────────────────────────────────────────────

    private static String docxText(ZipFile zip, ZipEntry entry) throws IOException {
        try (InputStream in = zip.getInputStream(entry);
             XWPFDocument doc = new XWPFDocument(in);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        }
    }

    private static String docxText(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file);
             XWPFDocument doc = new XWPFDocument(in);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        }
    }

    // Each numbered claim in the fixture, as normalized single-line text.
    private static List<String> claimParagraphs(Path claimsFixture) throws IOException {
        List<String> claims = new ArrayList<>();
        StringBuilder current = null;
        for (String line : docxText(claimsFixture).split("\\R")) {
            String text = normalize(line);
            if (text.isEmpty()) {
                continue;
            }
            if (CLAIM_START.matcher(text).find()) {
                if (current != null) {
                    claims.add(current.toString());
                }
                current = new StringBuilder(text);
            } else if (current != null) {
                current.append(' ').append(text);
            }
        }
        if (current != null) {
            claims.add(current.toString());
        }
        return claims;
    }

    private static List<String> independentClaimNumbers(List<String> claims) {
        List<String> numbers = new ArrayList<>();
        for (String claim : claims) {
            Matcher start = CLAIM_START.matcher(claim);
            if (start.find() && !DEPENDENT_CLAIM.matcher(claim).find()) {
                numbers.add(start.group(1));
            }
        }
        return numbers;
    }

    // Collapses all whitespace (incl. non-breaking) and strips the BOM so Word layout never breaks a match.
    private static String normalize(String text) {
        return text.replace(' ', ' ').replace("﻿", "").replaceAll("\\s+", " ").trim();
    }
}
