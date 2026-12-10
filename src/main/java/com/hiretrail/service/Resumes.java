package com.hiretrail.service;

import com.hiretrail.dto.Views;
import com.hiretrail.entity.*;
import com.hiretrail.exception.Problem;
import com.hiretrail.repository.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class Resumes {
    private static final int LIMIT = 5 * 1024 * 1024;
    private final ResumeRepository resumes;
    private final AccountRepository accounts;
    private final ApplicationRepository applications;
    private final HistoryRepository history;
    private final Path root;

    public Resumes(ResumeRepository resumes, AccountRepository accounts, ApplicationRepository applications,
                   HistoryRepository history, @Value("${hiretrail.upload-dir}") String storage) {
        this.resumes = resumes;
        this.accounts = accounts;
        this.applications = applications;
        this.history = history;
        this.root = Path.of(storage).toAbsolutePath().normalize();
    }

    public List<Views.ResumeRow> list(long userId) {
        Set<Long> shortlisted = history.findByApplicationUserIdOrderByChangedAtAscIdAsc(userId).stream()
            .filter(h -> h.newStatus == Stage.SHORTLISTED).map(h -> h.application.getId()).collect(Collectors.toSet());
        Map<Long, List<Application>> linked = applications.findAllByUserIdOrderByUpdatedAtDescIdDesc(userId).stream()
            .filter(a -> a.resume != null).collect(Collectors.groupingBy(a -> a.resume.getId()));
        return resumes.findAllByUserIdOrderByCreatedAtDescIdDesc(userId).stream().map(r -> {
            List<Application> usage = linked.getOrDefault(r.id, List.of());
            return row(r, usage.size(), usage.stream().filter(a -> shortlisted.contains(a.id)).count());
        }).toList();
    }

    @Transactional
    public Views.ResumeRow upload(long userId, String label, LocalDate date, MultipartFile file) throws IOException {
        if (label == null || label.isBlank() || label.length() > 100) throw Problem.field("label", "Enter a label up to 100 characters.");
        if (file.isEmpty() || file.getSize() > LIMIT) throw Problem.field("file", "Choose a PDF up to 5 MB.");
        byte[] contents;
        try (InputStream input = file.getInputStream()) {
            contents = input.readNBytes(LIMIT + 1);
        }
        if (contents.length < 8 || contents.length > LIMIT
            || !new String(contents, 0, 8, StandardCharsets.US_ASCII).matches("%PDF-[0-9]\\.[0-9]")) {
            throw Problem.field("file", "Choose a valid PDF file up to 5 MB.");
        }
        Resume resume = new Resume();
        resume.user = accounts.findById(userId).orElseThrow(Problem::missing);
        resume.label = label.strip();
        resume.originalFilename = safeFilename(file.getOriginalFilename());
        resume.storageKey = UUID.randomUUID() + ".pdf";
        resume.contentType = "application/pdf";
        resume.sizeBytes = contents.length;
        resume.createdAt = Instant.now();
        resume.versionDate = date == null ? LocalDate.now(ZoneId.of(resume.user.timezone)) : date;
        Files.createDirectories(root);
        Path path = path(resume.storageKey);
        try {
            Files.write(path, contents, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException failure) {
            if (!(failure instanceof FileAlreadyExistsException)) removeFile(path);
            throw failure;
        }
        cleanup(path, false);
        return row(resumes.saveAndFlush(resume), 0, 0);
    }

    public Download download(long userId, long id) throws IOException {
        Resume r = resumes.findByIdAndUserId(id, userId).orElseThrow(Problem::missing);
        try (InputStream input = Files.newInputStream(path(r.storageKey), LinkOption.NOFOLLOW_LINKS)) {
            byte[] data = input.readNBytes(LIMIT + 1);
            if (data.length != r.sizeBytes || data.length > LIMIT) throw Problem.missing();
            return new Download(r.originalFilename, new ByteArrayResource(data));
        } catch (NoSuchFileException ex) {
            throw Problem.missing();
        }
    }

    @Transactional
    public void delete(long userId, long id) {
        Resume r = resumes.lockOwned(id, userId).orElseThrow(Problem::missing);
        if (applications.existsByUserIdAndResumeId(userId, id)) {
            throw Problem.conflict("Unlink this resume from its applications before deleting it.");
        }
        resumes.delete(r);
        cleanup(path(r.storageKey), true);
    }

    private Path path(String key) {
        if (!key.matches("[0-9a-f-]{36}\\.pdf")) throw Problem.missing();
        return root.resolve(key).normalize();
    }

    private String safeFilename(String filename) {
        if (filename == null) return "resume.pdf";
        String clean = filename.replace('\\', '/');
        clean = clean.substring(clean.lastIndexOf('/') + 1).replaceAll("[^\\p{L}\\p{N}._ -]", "_");
        if (clean.isBlank()) clean = "resume";
        clean = clean.replaceFirst("(?i)\\.pdf$", "");
        if (clean.length() > 160) clean = clean.substring(0, 160);
        return clean + ".pdf";
    }

    private void cleanup(Path path, boolean afterCommit) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (afterCommit ? status == STATUS_COMMITTED : status == STATUS_ROLLED_BACK) removeFile(path);
            }
        });
    }

    private void removeFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            LoggerFactory.getLogger(Resumes.class).warn("Could not clean up a resume file.");
        }
    }

    private Views.ResumeRow row(Resume r, long total, long shortlisted) {
        return new Views.ResumeRow(r.id, r.label, r.originalFilename, r.sizeBytes, r.createdAt, r.versionDate,
            total, shortlisted, Mapping.rate(shortlisted, total));
    }

    public record Download(String filename, ByteArrayResource resource) {}
}
