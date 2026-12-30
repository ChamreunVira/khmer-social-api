package com.kh.chamreunvira.springboot.service.impl;

import com.cloudinary.Cloudinary;
import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.service.StorageService;
import com.kh.chamreunvira.springboot.utils.UploadValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CloudinaryStorageService implements StorageService {

    private final Cloudinary cloudinary;
    private final UploadValidator uploadValidator;

    @Override
    public String upload(MultipartFile file, UploadCategory category) throws IOException {
        uploadValidator.validate(file, category);

        Map<String, Object> options = new HashMap<>();
        options.put("folder", category.getFolder());
        options.put("resource_type", category.getResourceType());
        options.put("use_filename", true);
        options.put("unique_filename", true);

        Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), options);
        Object secureUrl = result.get("secure_url");
        if (secureUrl == null) {
            throw new IOException("Storage provider did not return a file URL.");
        }
        return secureUrl.toString();
    }
}
