package com.kh.chamreunvira.springboot.enumz;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Set;

@Getter
@RequiredArgsConstructor
public enum UploadCategory {
    AVATAR(
            "social/avatars",
            "image",
            AllowedTypes.MEGABYTE * 5,
            AllowedTypes.IMAGE,
            "JPEG, PNG, WebP, GIF, or AVIF"
    ),
    POST_IMAGE(
            "social/posts/images",
            "image",
            AllowedTypes.MEGABYTE * 10,
            AllowedTypes.IMAGE,
            "JPEG, PNG, WebP, GIF, or AVIF"
    ),
    POST_VIDEO(
            "social/posts/videos",
            "video",
            AllowedTypes.MEGABYTE * 100,
            AllowedTypes.VIDEO,
            "MP4, WebM, or OGG"
    ),
    STORY_IMAGE(
            "social/stories/images",
            "image",
            AllowedTypes.MEGABYTE * 10,
            AllowedTypes.IMAGE,
            "JPEG, PNG, WebP, GIF, or AVIF"
    ),
    STORY_AUDIO(
            "social/stories/audio",
            "auto",
            AllowedTypes.MEGABYTE * 10,
            AllowedTypes.AUDIO,
            "MP3, WAV, OGG, M4A, AAC, FLAC, or WebM"
    ),
    COMPANY_LOGO(
            "social/jobs/logos",
            "image",
            AllowedTypes.MEGABYTE * 5,
            AllowedTypes.IMAGE,
            "JPEG, PNG, WebP, GIF, or AVIF"
    ),
    MARKETPLACE_IMAGE(
            "social/marketplace/images",
            "image",
            AllowedTypes.MEGABYTE * 10,
            AllowedTypes.IMAGE,
            "JPEG, PNG, WebP, GIF, or AVIF"
    ),
    CHAT_ATTACHMENT(
            "social/chats/attachments",
            "auto",
            AllowedTypes.MEGABYTE * 25,
            AllowedTypes.CHAT,
            "an image, audio, or video file"
    );

    private final String folder;
    private final String resourceType;
    private final long maxBytes;
    private final Set<UploadFileType> allowedTypes;
    private final String allowedTypesLabel;

    public String label() {
        return switch (this) {
            case AVATAR -> "Profile photo";
            case POST_IMAGE -> "Post image";
            case POST_VIDEO -> "Post video";
            case STORY_IMAGE -> "Story image";
            case STORY_AUDIO -> "Story audio";
            case COMPANY_LOGO -> "Company logo";
            case MARKETPLACE_IMAGE -> "Marketplace photo";
            case CHAT_ATTACHMENT -> "Chat attachment";
        };
    }

    private static final class AllowedTypes {
        private static final long MEGABYTE = 1024L * 1024L;
        private static final Set<UploadFileType> IMAGE = Set.of(
                UploadFileType.JPEG,
                UploadFileType.PNG,
                UploadFileType.GIF,
                UploadFileType.WEBP,
                UploadFileType.AVIF
        );
        private static final Set<UploadFileType> VIDEO = Set.of(
                UploadFileType.MP4,
                UploadFileType.WEBM,
                UploadFileType.OGG
        );
        private static final Set<UploadFileType> AUDIO = Set.of(
                UploadFileType.MP3,
                UploadFileType.WAV,
                UploadFileType.OGG,
                UploadFileType.M4A,
                UploadFileType.AAC,
                UploadFileType.FLAC,
                UploadFileType.WEBM
        );
        private static final Set<UploadFileType> CHAT = Set.of(
                UploadFileType.JPEG,
                UploadFileType.PNG,
                UploadFileType.GIF,
                UploadFileType.WEBP,
                UploadFileType.AVIF,
                UploadFileType.MP4,
                UploadFileType.WEBM,
                UploadFileType.OGG,
                UploadFileType.MP3,
                UploadFileType.WAV,
                UploadFileType.FLAC,
                UploadFileType.M4A,
                UploadFileType.AAC
        );
    }
}
