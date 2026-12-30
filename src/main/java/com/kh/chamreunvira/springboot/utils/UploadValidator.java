package com.kh.chamreunvira.springboot.utils;

import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.enumz.UploadFileType;
import com.kh.chamreunvira.springboot.mapper.exception.UploadValidationException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

@Component
public class UploadValidator {

    public UploadFileType detect(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new UploadValidationException("Please choose a non-empty file to upload.");
        }
        byte[] header = readHeader(file);
        return FileTypeDetector.detect(header)
                .orElseThrow(() -> new UploadValidationException("Unsupported file type."));
    }

    public UploadFileType validate(MultipartFile file, UploadCategory category) {
        if (file == null || file.isEmpty()) {
            throw new UploadValidationException(category.label() + " file is required.");
        }
        if (file.getSize() > category.getMaxBytes()) {
            throw new UploadValidationException(
                    category.label() + " must be " + formatMegabytes(category.getMaxBytes()) + " or smaller."
            );
        }

        UploadFileType fileType = detect(file);
        if (!category.getAllowedTypes().contains(fileType)) {
            throw new UploadValidationException(
                    category.label() + " must be " + category.getAllowedTypesLabel() + "."
            );
        }
        return fileType;
    }

    private byte[] readHeader(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            return inputStream.readNBytes(FileTypeDetector.headerSize());
        } catch (IOException exception) {
            throw new UploadValidationException("Unable to read uploaded file.");
        }
    }

    private String formatMegabytes(long bytes) {
        return (bytes / (1024L * 1024L)) + " MB";
    }
}
