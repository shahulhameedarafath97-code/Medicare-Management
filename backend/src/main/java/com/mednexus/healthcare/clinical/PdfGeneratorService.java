package com.mednexus.healthcare.clinical;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.mednexus.healthcare.hospital.Doctor;
import com.mednexus.healthcare.hospital.Hospital;
import com.mednexus.healthcare.lab.LabReport;
import com.mednexus.healthcare.lab.LabReportResult;
import com.mednexus.healthcare.patient.Patient;
import com.mednexus.healthcare.scan.ScanReport;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;

@Service
public class PdfGeneratorService {

    public byte[] generatePrescriptionPdf(Hospital hospital, Patient patient, Doctor doctor, Prescription rx) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            addHeader(doc, hospital, "DIGITAL PRESCRIPTION", rx.getPrescriptionCode());
            addPatientMeta(doc, patient, "Prescribed Date: " + rx.getPrescribedDate() + " | Doctor: Dr. " + doctor.getFullName() + " (" + doctor.getSpecialization() + ")");

            doc.add(new Paragraph("Diagnosis: " + safe(rx.getDiagnosis()), boldFont(11)));
            if (rx.getSymptoms() != null && !rx.getSymptoms().isBlank()) {
                doc.add(new Paragraph("Symptoms: " + rx.getSymptoms(), regularFont(10)));
            }
            doc.add(Chunk.NEWLINE);

            PdfPTable table = new PdfPTable(new float[]{3f, 1.5f, 1.8f, 1.5f, 2.2f});
            table.setWidthPercentage(100);
            addTableHeader(table, "Medicine", "Dosage", "Frequency", "Duration", "Instructions");
            for (PrescriptionItem item : rx.getItems()) {
                table.addCell(cell(item.getMedicineName()));
                table.addCell(cell(item.getDosage()));
                table.addCell(cell(item.getFrequency()));
                table.addCell(cell(item.getDuration()));
                table.addCell(cell(safe(item.getInstructions())));
            }
            doc.add(table);

            if (rx.getInstructions() != null && !rx.getInstructions().isBlank()) {
                doc.add(Chunk.NEWLINE);
                doc.add(new Paragraph("General Instructions: " + rx.getInstructions(), regularFont(10)));
            }
            if (rx.getFollowUpDate() != null) {
                doc.add(new Paragraph("Follow-up Date: " + rx.getFollowUpDate(), boldFont(10)));
            }
            doc.add(Chunk.NEWLINE);
            doc.add(new Paragraph("Digitally Verified & Signed by: " + safe(rx.getDoctorSignature()), regularFont(9)));
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate prescription PDF", e);
        }
    }

    public byte[] generateLabReportPdf(Hospital hospital, Patient patient, LabReport report) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            addHeader(doc, hospital, "LABORATORY DIAGNOSTIC REPORT", report.getReportCode());
            addPatientMeta(doc, patient, "Test: " + report.getTestName() + " | Sample: " + safe(report.getSampleType()) + " | Status: " + report.getStatus());

            PdfPTable table = new PdfPTable(new float[]{3f, 1.8f, 1.2f, 2.2f, 1.2f});
            table.setWidthPercentage(100);
            addTableHeader(table, "Parameter", "Result", "Unit", "Reference Range", "Flag");
            for (LabReportResult res : report.getResults()) {
                table.addCell(cell(res.getParameterName()));
                table.addCell(cell(res.getResultValue()));
                table.addCell(cell(safe(res.getUnit())));
                table.addCell(cell(safe(res.getReferenceRange())));
                table.addCell(cell(safe(res.getFlag())));
            }
            doc.add(table);

            if (report.getRemarks() != null && !report.getRemarks().isBlank()) {
                doc.add(Chunk.NEWLINE);
                doc.add(new Paragraph("Pathologist / Clinical Remarks: " + report.getRemarks(), regularFont(10)));
            }
            doc.add(Chunk.NEWLINE);
            doc.add(new Paragraph("Verified At: " + report.getVerifiedAt() + " | Published At: " + report.getPublishedAt(), regularFont(9)));
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate lab report PDF", e);
        }
    }

    public byte[] generateScanReportPdf(Hospital hospital, Patient patient, ScanReport report) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            addHeader(doc, hospital, "RADIOLOGY / SCAN CENTRE REPORT", report.getReportCode());
            addPatientMeta(doc, patient, "Status: " + report.getStatus() + " | DICOM Ref: " + safe(report.getDicomPacsReference()));

            doc.add(new Paragraph("Findings", boldFont(11)));
            doc.add(new Paragraph(safe(report.getFindings()), regularFont(10)));
            doc.add(Chunk.NEWLINE);
            doc.add(new Paragraph("Impression", boldFont(11)));
            doc.add(new Paragraph(safe(report.getImpression()), regularFont(10)));
            doc.add(Chunk.NEWLINE);
            doc.add(new Paragraph("Verified At: " + report.getVerifiedAt() + " | Published At: " + report.getPublishedAt(), regularFont(9)));
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate scan report PDF", e);
        }
    }

    private void addHeader(Document doc, Hospital hospital, String title, String refCode) throws DocumentException {
        Font hFont = new Font(Font.HELVETICA, 15, Font.BOLD, new Color(13, 92, 117));
        doc.add(new Paragraph(hospital.getName() + " (" + hospital.getHospitalCode() + ")", hFont));
        doc.add(new Paragraph(hospital.getAddress() + ", " + hospital.getCity() + " | Tel: " + hospital.getPhone(), regularFont(9)));
        doc.add(Chunk.NEWLINE);
        Paragraph p = new Paragraph(title + " — " + refCode, boldFont(12));
        doc.add(p);
        doc.add(Chunk.NEWLINE);
    }

    private void addPatientMeta(Document doc, Patient patient, String subLine) throws DocumentException {
        doc.add(new Paragraph("Patient: " + patient.getFullName() + " | Global ID: " + patient.getGlobalPatientId()
                + " | DOB: " + patient.getDateOfBirth() + " | Gender: " + patient.getGender(), regularFont(10)));
        doc.add(new Paragraph(subLine, regularFont(9)));
        doc.add(Chunk.NEWLINE);
    }

    private void addTableHeader(PdfPTable table, String... headers) {
        for (String h : headers) {
            PdfPCell c = new PdfPCell(new Phrase(h, boldFont(9)));
            c.setBackgroundColor(new Color(230, 244, 248));
            c.setPadding(6);
            table.addCell(c);
        }
    }

    private PdfPCell cell(String text) {
        PdfPCell c = new PdfPCell(new Phrase(safe(text), regularFont(9)));
        c.setPadding(5);
        return c;
    }

    private Font boldFont(int size) {
        return new Font(Font.HELVETICA, size, Font.BOLD, Color.DARK_GRAY);
    }

    private Font regularFont(int size) {
        return new Font(Font.HELVETICA, size, Font.NORMAL, Color.BLACK);
    }

    private String safe(String s) {
        return s == null ? "-" : s;
    }
}
