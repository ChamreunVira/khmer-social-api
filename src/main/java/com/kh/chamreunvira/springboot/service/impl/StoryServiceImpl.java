package com.kh.chamreunvira.springboot.service.impl;

import com.kh.chamreunvira.springboot.dto.AuthorResponse;
import com.kh.chamreunvira.springboot.dto.StoryRequest;
import com.kh.chamreunvira.springboot.dto.StoryResponse;
import com.kh.chamreunvira.springboot.model.Story;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.StoryRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.CloudinaryService;
import com.kh.chamreunvira.springboot.service.StoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StoryServiceImpl implements StoryService {

    private static final long MAX_AUDIO_SIZE_BYTES = 10L * 1024 * 1024;
    private static final Set<String> AUDIO_EXTENSIONS = Set.of(
            "mp3", "wav", "ogg", "m4a", "aac", "flac", "webm"
    );

    private final StoryRepository storyRepository;
    private final AuthService authService;
    private final CloudinaryService cloudinaryService;

    @Override
    public StoryResponse create(StoryRequest request) throws Exception {
        User currentUser = authService.getCurrentUser();
        String type = (request.getType() != null && request.getType().equalsIgnoreCase("text"))
                ? "text"
                : "image";

        MultipartFile audio = request.getAudio();
        validateStoryAudio(audio);

        String mediaUrl = null;
        if ("image".equals(type)) {
            if (request.getFile() == null || request.getFile().isEmpty()) {
                throw new IllegalArgumentException("Image file is required for photo stories.");
            }
            mediaUrl = cloudinaryService.upload(request.getFile());
        } else if (request.getCaption() == null || request.getCaption().trim().isEmpty()) {
            throw new IllegalArgumentException("Text content is required for text stories.");
        }

        String audioUrl = uploadStoryAudio(audio);

        LocalDateTime now = LocalDateTime.now();
        Story story = Story.builder()
                .user(currentUser)
                .type(type)
                .mediaUrl(mediaUrl)
                .caption(request.getCaption() != null ? request.getCaption().trim() : null)
                .bgColor("text".equals(type) ? request.getBgColor() : null)
                .audioUrl(audioUrl)
                .createdAt(now)
                .expiresAt(now.plusHours(24))
                .build();

        Story saved = storyRepository.save(story);
        return toResponse(saved);
    }

    @Override
    public List<StoryResponse> getActiveStories() {
        return storyRepository.findActiveStories(LocalDateTime.now())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public void delete(Long id) {
        User currentUser = authService.getCurrentUser();
        Story story = storyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Story not found with id: " + id));
        if (!story.getUser().getId().equals(currentUser.getId())) {
            throw new SecurityException("You can only delete your own stories.");
        }
        storyRepository.delete(story);
    }

    private StoryResponse toResponse(Story story) {
        User user = story.getUser();
        AuthorResponse author = new AuthorResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getProfile(),
                user.isVerified()
        );
        return StoryResponse.builder()
                .id(story.getId())
                .type(story.getType())
                .mediaUrl(story.getMediaUrl())
                .caption(story.getCaption())
                .bgColor(story.getBgColor())
                .audioUrl(story.getAudioUrl())
                .createdAt(story.getCreatedAt())
                .expiresAt(story.getExpiresAt())
                .author(author)
                .build();
    }

    private void validateStoryAudio(MultipartFile audio) {
        if (audio == null || audio.isEmpty()) {
            return;
        }
        if (audio.getSize() > MAX_AUDIO_SIZE_BYTES) {
            throw new IllegalArgumentException("Story audio must be 10 MB or smaller.");
        }
        if (!isAudioFile(audio)) {
            throw new IllegalArgumentException("Only audio files are allowed for story background audio.");
        }
    }

    private String uploadStoryAudio(MultipartFile audio) throws Exception {
        if (audio == null || audio.isEmpty()) {
            return null;
        }
        return cloudinaryService.uploadAudio(audio);
    }

    private boolean isAudioFile(MultipartFile audio) {
        String contentType = audio.getContentType();
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("audio/")) {
            return true;
        }
        String filename = audio.getOriginalFilename();
        if (filename == null) {
            return false;
        }
        int extensionIndex = filename.lastIndexOf('.');
        if (extensionIndex < 0 || extensionIndex == filename.length() - 1) {
            return false;
        }
        String extension = filename.substring(extensionIndex + 1).toLowerCase(Locale.ROOT);
        boolean genericType = contentType == null
                || contentType.equalsIgnoreCase("application/octet-stream");
        return genericType && AUDIO_EXTENSIONS.contains(extension);
    }
}
