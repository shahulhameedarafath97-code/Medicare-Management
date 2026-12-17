package com.mednexus.healthcare.records;

import com.mednexus.healthcare.common.BusinessException;
import com.mednexus.healthcare.config.AppProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

@Service
public class DocumentStorageService {

    private final Path rootPath;

    public DocumentStorageService(AppProperties properties) {
        this.rootPath = Paths.get(properties.storage().rootDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootPath);
        } catch (IOException e) {
            throw new IllegalStateException("Could not initialize document storage root", e);
        }
    }

    public String store(UUID hospitalId, UUID patientId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Uploaded file is empty");
        }
        String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.bin";
        String safeName = original.replaceAll("[^a-zA-Z0-9._-]", "_");
        String relativeKey = hospitalId + "/" + patientId + "/" + UUID.randomUUID() + "_" + safeName;
        Path target = rootPath.resolve(relativeKey).normalize();
        if (!target.startsWith(rootPath)) {
            throw new BusinessException("Invalid storage path");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return relativeKey;
        } catch (IOException e) {
            throw new BusinessException("Failed to store medical document: " + e.getMessage());
        }
    }

    public byte[] load(String storageKey) {
        Path target = rootPath.resolve(storageKey).normalize();
        if (!target.startsWith(rootPath) || !Files.exists(target)) {
            throw new BusinessException("Stored medical file not found");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new BusinessException("Failed to read stored medical file");
        }
    }
}
