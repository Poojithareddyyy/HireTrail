package com.hiretrail.service;

import com.hiretrail.dto.*;
import com.hiretrail.entity.Source;
import com.hiretrail.exception.Problem;
import com.hiretrail.util.Text;
import jakarta.validation.Validator;
import java.io.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.apache.commons.csv.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CsvApplications {
    private static final List<String> REQUIRED = List.of("company", "role", "source", "applied_date");
    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true)
        .setIgnoreHeaderCase(true).setTrim(true).setIgnoreEmptyLines(true).setDuplicateHeaderMode(DuplicateHeaderMode.DISALLOW).get();
    private final Validator validation;
    private final Applications applications;
    private final Accounts accounts;

    public CsvApplications(Validator validation, Applications applications, Accounts accounts) {
        this.validation = validation;
        this.applications = applications;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public Views.CsvPreview preview(long userId, String text) {
        LocalDate today = LocalDate.now(ZoneId.of(accounts.get(userId).timezone()));
        List<Views.CsvRow> rows = new ArrayList<>();
        Set<Identity> seen = new HashSet<>();
        try (CSVParser parser = FORMAT.parse(new StringReader(text.replaceFirst("^\\uFEFF", "")))) {
            if (!parser.getHeaderMap().keySet().stream().map(key -> key.toLowerCase(Locale.ROOT)).toList()
                .containsAll(REQUIRED)) throw Problem.field("text", "Include company, role, source and applied_date columns.");
            for (CSVRecord record : parser) {
                if (rows.size() == 100) throw Problem.field("text", "Import at most 100 rows at a time.");
                rows.add(readRow(userId, record, today, seen));
            }
        } catch (IOException | UncheckedIOException | IllegalArgumentException ex) {
            throw Problem.field("text", "Check the CSV format, including quotes and header names.");
        }
        if (rows.isEmpty()) throw Problem.field("text", "Add at least one application row.");
        return new Views.CsvPreview(rows);
    }

    private Views.CsvRow readRow(long owner, CSVRecord row, LocalDate today, Set<Identity> seen) {
        int number = Math.toIntExact(row.getRecordNumber() + 1);
        if (!row.isConsistent()) return new Views.CsvRow(number, null, List.of("Column count does not match the header."), false);
        List<String> errors = new ArrayList<>();
        Source source = null;
        LocalDate date = null;
        LocalDate followUp = null;
        BigDecimal salary = null;
        String sourceText = read(row, "source");
        if (sourceText != null) {
            try { source = Source.valueOf(sourceText.toUpperCase(Locale.ROOT).replace(' ', '_')); }
            catch (IllegalArgumentException ex) { errors.add("Source is not recognized."); }
        }
        try {
            String applied = read(row, "applied_date");
            if (applied != null) {
                date = LocalDate.parse(applied);
                Applications.validateDate(date, today);
            }
        } catch (DateTimeException | Problem ex) { errors.add("Applied date must be a valid ISO date through today."); }
        try {
            String follow = read(row, "follow_up_date");
            if (follow != null) followUp = LocalDate.parse(follow);
        } catch (DateTimeException ex) { errors.add("Follow-up date must use YYYY-MM-DD."); }
        try {
            String expected = read(row, "expected_salary");
            if (expected != null) salary = new BigDecimal(expected);
        } catch (NumberFormatException ex) { errors.add("Expected salary must be a decimal number."); }

        Inputs.ApplicationForm form = new Inputs.ApplicationForm(read(row, "company"), read(row, "role"), source, date,
            read(row, "job_url"), read(row, "jd_text"), read(row, "location"), salary, read(row, "notes"), null,
            read(row, "referral_name"), read(row, "referral_contact"), followUp, false);
        validation.validate(form).stream().map(error -> error.getPropertyPath() + " " + error.getMessage()).sorted()
            .forEach(errors::add);
        try { Text.webUrl(form.jobUrl()); }
        catch (Problem ex) { errors.add(ex.getMessage()); }

        boolean duplicate = false;
        if (errors.isEmpty()) {
            var key = new Identity(Text.normalized(form.company()), Text.normalized(form.role()), form.appliedDate());
            boolean inFile = !seen.add(key);
            duplicate = inFile || applications.duplicate(owner, form, null);
        }
        return new Views.CsvRow(number, form, errors, duplicate);
    }

    @Transactional
    public List<Views.ApplicationRow> save(long userId, Inputs.CsvImport data) {
        List<Views.ApplicationRow> saved = new ArrayList<>();
        for (Inputs.ApplicationForm row : data.rows()) saved.add(applications.create(userId, row));
        return saved;
    }

    private static String read(CSVRecord row, String key) {
        return row.isMapped(key) ? Text.clean(row.get(key)) : null;
    }

    private record Identity(String company, String role, LocalDate date) {}
}
