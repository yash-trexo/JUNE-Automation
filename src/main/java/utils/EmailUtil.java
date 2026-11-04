package utils;

import jakarta.activation.DataHandler;
import jakarta.activation.DataSource;
import jakarta.activation.FileDataSource;
import jakarta.mail.*;
import jakarta.mail.internet.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Properties;


// mvn test "-Denv=qa" "-Dheadless=false" "-DsuiteXmlFile=testNGQA.xml"


public class EmailUtil {

	public static void sendReportEmail(boolean isBuildFailed) {
		sendReportEmail(isBuildFailed, null);
	}

	public static void sendReportEmail(boolean isBuildFailed, String retryZipPath) {
		// this java utility build for sending Extent Report over the email.
		// Author : Yash Shrivastava

		final String username = "noreply@trexoglobal.com";
		final String password = "q9m{Qz3pVaT[e!4KrELf";

		String reportPath = "test-output/ExtentReport.html";
		String screenshotsDir = "test-output/screenshots";
		String zipPath = null;
		if (isBuildFailed) {
			zipPath = ZipUtil.zipScreenshots(screenshotsDir);
		}

		// SMTP properties
		Properties props = new Properties();
		props.put("mail.smtp.auth", "true");
		props.put("mail.smtp.starttls.enable", "true");
		props.put("mail.smtp.host", "smtp.office365.com");
		props.put("mail.smtp.port", "587");

		Session session = Session.getInstance(props, new Authenticator() {
			protected PasswordAuthentication getPasswordAuthentication() {
				return new PasswordAuthentication(username, password);
			}
		});

		// email To and From
		try {
			Message message = new MimeMessage(session);
			message.setFrom(new InternetAddress(username));
			// message.setRecipients(Message.RecipientType.TO, InternetAddress.parse("shubham.khandelwal@trexoglobal.com,swati.malik@trexoglobal.com"));
			message.setRecipients(Message.RecipientType.TO, InternetAddress.parse("yash.shrivastava@trexoglobal.com"));
			message.setRecipients(Message.RecipientType.CC, InternetAddress.parse("yash.shrivastava@trexoglobal.com"));
			message.setRecipients(Message.RecipientType.BCC, InternetAddress.parse(""));

			String subject;
			if (isBuildFailed) {
				subject = "❌ JUNE Smoke Test Automation Report - BUILD FAILED";
			} else {
				subject = "✅ JUNE Smoke Test Automation Report - BUILD PASSED";
			}
			message.setSubject(subject);

			// Email body
			BodyPart messageBodyPart = new MimeBodyPart();

			String htmlContent;
			try {
				htmlContent = Files.readString(Paths.get("test-output/email_report.html"), StandardCharsets.UTF_8);
			} catch (Exception e) {
				Log.warn("[EmailUtil] Could not read email_report.html template, falling back to basic text. Error: " + e.getMessage());
				StringBuilder fallback = new StringBuilder();
				fallback.append("<h3>JUNE Smoke Test Automation Execution Summary</h3>");
				if (isBuildFailed) {
					fallback.append("<p style='color:#ef4444; font-weight:bold;'>BUILD FAILED: Execution completed with mismatches.</p>");
				} else {
					fallback.append("<p style='color:#047857; font-weight:bold;'>BUILD PASSED: All scenarios matching baseline.</p>");
				}
				fallback.append("<p>Please find full details in the attached ExtentReport.html and discrepancy files.</p>");
				htmlContent = fallback.toString();
			}

			messageBodyPart.setContent(htmlContent, "text/html; charset=utf-8");

			// Report Attachment code.
			MimeBodyPart attachmentPart = new MimeBodyPart();
			DataSource source = new FileDataSource(reportPath);
			attachmentPart.setDataHandler(new DataHandler(source));
			attachmentPart.setFileName("ExtentReport.html");

			Multipart multipart = new MimeMultipart();
			multipart.addBodyPart(messageBodyPart);
			multipart.addBodyPart(attachmentPart);

			// Attach generated Excel Comparison Reports
			for (java.nio.file.Path reportPathObj : utils.DataComparisonReportStore.getComparisonReports()) {
				File file = reportPathObj.toFile();
				if (file.exists()) {
					MimeBodyPart excelAttachment = new MimeBodyPart();
					DataSource excelSource = new FileDataSource(file);
					excelAttachment.setDataHandler(new DataHandler(excelSource));
					excelAttachment.setFileName(file.getName());
					multipart.addBodyPart(excelAttachment);
					Log.info("[EmailUtil] Email attachment added successfully: " + file.getName());
				}
			}

			// Attach generated API Comparison Reports (from API_Comparision folder)
			for (java.nio.file.Path reportPathObj : utils.ApiComparisonReportStore.getApiComparisonReports()) {
				File file = reportPathObj.toFile();
				if (file.exists()) {
					MimeBodyPart apiAttachment = new MimeBodyPart();
					DataSource apiSource = new FileDataSource(file);
					apiAttachment.setDataHandler(new DataHandler(apiSource));
					apiAttachment.setFileName(file.getName());
					multipart.addBodyPart(apiAttachment);
					Log.info("[EmailUtil] Email attachment added successfully (API Comparison): " + file.getName());
				}
			}

			// Attach Screenshots ZIP (only if exists)
			if (isBuildFailed && zipPath != null && new File(zipPath).exists()) {
				MimeBodyPart zipAttachment = new MimeBodyPart();
				DataSource zipSource = new FileDataSource(zipPath);
				zipAttachment.setDataHandler(new DataHandler(zipSource));
				zipAttachment.setFileName("Screenshots.zip");
				multipart.addBodyPart(zipAttachment);
			}

			// Attach image comparison failure artifacts (expected, actual, diff)
			for (File file : utils.ImageComparisonReportStore.getFailedScenarioAttachments()) {
				if (file.exists()) {
					MimeBodyPart imgAttachment = new MimeBodyPart();
					DataSource imgSource = new FileDataSource(file);
					imgAttachment.setDataHandler(new DataHandler(imgSource));
					imgAttachment.setFileName(file.getName());
					multipart.addBodyPart(imgAttachment);
					Log.info("[EmailUtil] Email attachment added successfully: " + file.getName());
				}
			}

			// Attach Retry Recovery ZIP (only if exists)
			if (retryZipPath != null && new File(retryZipPath).exists()) {
				MimeBodyPart retryZipAttachment = new MimeBodyPart();
				DataSource zipSource = new FileDataSource(retryZipPath);
				retryZipAttachment.setDataHandler(new DataHandler(zipSource));
				retryZipAttachment.setFileName("RetryArtifacts.zip");
				multipart.addBodyPart(retryZipAttachment);
				System.out.println("✅ Attached Retry Recovery ZIP to email successfully: " + retryZipPath);
			}

			message.setContent(multipart);
			Transport.send(message);

			System.out.println("✅ Extent Report Email Sent Successfully");

		} catch (MessagingException e) {
			e.printStackTrace();
		}
	}
}