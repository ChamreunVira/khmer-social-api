package com.kh.chamreunvira.springboot.utils;

import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.enumz.UploadFileType;
import com.kh.chamreunvira.springboot.mapper.exception.UploadValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadValidatorTest {

    private final UploadValidator validator = new UploadValidator();

    @Test
    void detectsSupportedFileTypesFromContent() {
        assertThat(detect("image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}))
                .isEqualTo(UploadFileType.JPEG);
        assertThat(detect("image/png", pngHeader())).isEqualTo(UploadFileType.PNG);
        assertThat(detect("image/gif", "GIF89a".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(UploadFileType.GIF);
        assertThat(detect("image/webp", concat("RIFF".getBytes(StandardCharsets.US_ASCII), new byte[]{0, 0, 0, 0},
                "WEBP".getBytes(StandardCharsets.US_ASCII)))).isEqualTo(UploadFileType.WEBP);
        assertThat(detect("image/avif", ftypHeader("avif"))).isEqualTo(UploadFileType.AVIF);
        assertThat(detect("video/mp4", ftypHeader("mp42"))).isEqualTo(UploadFileType.MP4);
        assertThat(detect("audio/mp4", ftypHeader("M4A "))).isEqualTo(UploadFileType.M4A);
        assertThat(detect("video/webm", new byte[]{0x1A, 0x45, (byte) 0xDF, (byte) 0xA3}))
                .isEqualTo(UploadFileType.WEBM);
        assertThat(detect("audio/mpeg", "ID3".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(UploadFileType.MP3);
        assertThat(detect("audio/wav", concat("RIFF".getBytes(StandardCharsets.US_ASCII), new byte[]{0, 0, 0, 0},
                "WAVE".getBytes(StandardCharsets.US_ASCII)))).isEqualTo(UploadFileType.WAV);
        assertThat(detect("audio/ogg", "OggS".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(UploadFileType.OGG);
    }

    @Test
    void validatesCategoryAndSize() {
        MockMultipartFile png = new MockMultipartFile("file", "photo.png", "image/png", pngHeader());
        assertThat(validator.validate(png, UploadCategory.POST_IMAGE)).isEqualTo(UploadFileType.PNG);

        assertThatThrownBy(() -> validator.validate(png, UploadCategory.POST_VIDEO))
                .isInstanceOf(UploadValidationException.class)
                .hasMessageContaining("Post video must be");

        assertThatThrownBy(() -> validator.validate(png, UploadCategory.STORY_AUDIO))
                .isInstanceOf(UploadValidationException.class)
                .hasMessageContaining("Story audio must be");

        MockMultipartFile oversizedAvatar = new MockMultipartFile(
                "profile",
                "avatar.png",
                "image/png",
                new byte[5 * 1024 * 1024 + 1]
        );
        assertThatThrownBy(() -> validator.validate(oversizedAvatar, UploadCategory.AVATAR))
                .isInstanceOf(UploadValidationException.class)
                .hasMessageContaining("5 MB or smaller");
    }

    @Test
    void rejectsUnknownContentEvenWhenContentTypeClaimsImage() {
        MockMultipartFile disguised = new MockMultipartFile(
                "file",
                "photo.png",
                "image/png",
                "not actually an image".getBytes(StandardCharsets.UTF_8)
        );
        assertThatThrownBy(() -> validator.validate(disguised, UploadCategory.POST_IMAGE))
                .isInstanceOf(UploadValidationException.class)
                .hasMessage("Unsupported file type.");
    }

    private UploadFileType detect(String contentType, byte[] content) {
        MockMultipartFile file = new MockMultipartFile("file", "upload", contentType, content);
        return validator.detect(file);
    }

    private byte[] pngHeader() {
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        };
    }

    private byte[] ftypHeader(String brand) {
        return concat(new byte[]{0, 0, 0, 0x18}, "ftyp".getBytes(StandardCharsets.US_ASCII),
                brand.getBytes(StandardCharsets.US_ASCII));
    }

    private byte[] concat(byte[]... parts) {
        int length = 0;
        for (byte[] part : parts) length += part.length;
        byte[] result = new byte[length];
        int offset = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, result, offset, part.length);
            offset += part.length;
        }
        return result;
    }
}
