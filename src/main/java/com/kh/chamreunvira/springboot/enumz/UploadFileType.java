package com.kh.chamreunvira.springboot.enumz;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum UploadFileType {
    JPEG("image"),
    PNG("image"),
    GIF("image"),
    WEBP("image"),
    AVIF("image"),
    MP4("video"),
    WEBM("video"),
    OGG("video"),
    MP3("audio"),
    WAV("audio"),
    FLAC("audio"),
    M4A("audio"),
    AAC("audio");

    private final String family;

    public boolean isImage() {
        return "image".equals(family);
    }

    public boolean isVideo() {
        return "video".equals(family);
    }

    public boolean isAudio() {
        return "audio".equals(family);
    }
}
