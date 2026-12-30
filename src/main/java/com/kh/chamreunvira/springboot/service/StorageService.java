package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface StorageService {

    String upload(MultipartFile file, UploadCategory category) throws IOException;
}
