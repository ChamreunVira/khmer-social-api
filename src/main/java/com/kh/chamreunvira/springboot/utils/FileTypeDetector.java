package com.kh.chamreunvira.springboot.utils;

import com.kh.chamreunvira.springboot.enumz.UploadFileType;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

/**
 * Detects upload file types from their leading bytes so client-provided
 * filenames and MIME types are not trusted.
 */
public final class FileTypeDetector {

    private static final int HEADER_SIZE = 64;
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final byte[] EBML_SIGNATURE = {
            0x1A, 0x45, (byte) 0xDF, (byte) 0xA3
    };
    private static final Set<String> MP4_BRANDS = Set.of(
            "isom", "iso2", "iso3", "iso4", "iso5", "iso6",
            "mp41", "mp42", "M4V ", "qt  ", "avc1", "dash",
            "MSNV", "3gp4", "3gp5", "3g2a", "mmp4"
    );
    private static final Set<String> M4A_BRANDS = Set.of("M4A ", "M4B ", "F4A ");

    private FileTypeDetector() {
    }

    public static int headerSize() {
        return HEADER_SIZE;
    }

    public static Optional<UploadFileType> detect(byte[] header) {
        if (header == null) return Optional.empty();

        if (startsWith(header, (byte) 0xFF, (byte) 0xD8, (byte) 0xFF)) return Optional.of(UploadFileType.JPEG);
        if (startsWith(header, PNG_SIGNATURE)) return Optional.of(UploadFileType.PNG);
        if (startsWithAscii(header, 0, "GIF87a") || startsWithAscii(header, 0, "GIF89a")) {
            return Optional.of(UploadFileType.GIF);
        }
        if (startsWithAscii(header, 0, "RIFF") && startsWithAscii(header, 8, "WEBP")) {
            return Optional.of(UploadFileType.WEBP);
        }
        if (startsWithAscii(header, 0, "RIFF") && startsWithAscii(header, 8, "WAVE")) {
            return Optional.of(UploadFileType.WAV);
        }
        if (startsWithAscii(header, 0, "OggS")) return Optional.of(UploadFileType.OGG);
        if (startsWithAscii(header, 0, "fLaC")) return Optional.of(UploadFileType.FLAC);
        if (startsWith(header, EBML_SIGNATURE)) return Optional.of(UploadFileType.WEBM);

        if (startsWithAscii(header, 4, "ftyp")) {
            String brand = ascii(header, 8, 12);
            if (brand == null) return Optional.empty();
            if (isAvifBrand(header, brand)) return Optional.of(UploadFileType.AVIF);
            if (M4A_BRANDS.contains(brand)) return Optional.of(UploadFileType.M4A);
            if (MP4_BRANDS.contains(brand)) return Optional.of(UploadFileType.MP4);
            return Optional.empty();
        }

        if (startsWithAscii(header, 0, "ID3")) return Optional.of(UploadFileType.MP3);
        if (header.length >= 2 && (header[0] & 0xFF) == 0xFF) {
            int second = header[1] & 0xFF;
            if ((second & 0xF6) == 0xF0) return Optional.of(UploadFileType.AAC);
            if ((second & 0xE0) == 0xE0 && (second & 0x06) != 0) {
                return Optional.of(UploadFileType.MP3);
            }
        }

        return Optional.empty();
    }

    private static boolean isAvifBrand(byte[] header, String majorBrand) {
        if ("avif".equals(majorBrand) || "avis".equals(majorBrand)) return true;
        String headerText = ascii(header, 0, header.length);
        if (headerText == null) return false;
        return headerText.contains("avif") || headerText.contains("avis");
    }

    private static boolean startsWith(byte[] header, byte... prefix) {
        if (header.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (header[i] != prefix[i]) return false;
        }
        return true;
    }

    private static boolean startsWithAscii(byte[] header, int offset, String value) {
        byte[] expected = value.getBytes(StandardCharsets.US_ASCII);
        if (header.length < offset + expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if (header[offset + i] != expected[i]) return false;
        }
        return true;
    }

    private static String ascii(byte[] header, int start, int end) {
        if (header.length < end || start < 0 || start >= end) return null;
        return new String(header, start, end - start, StandardCharsets.US_ASCII);
    }
}
