package com.kh.chamreunvira.springboot.mapper;

import com.kh.chamreunvira.springboot.dto.*;
import com.kh.chamreunvira.springboot.enumz.UploadCategory;
import com.kh.chamreunvira.springboot.enumz.UploadFileType;
import com.kh.chamreunvira.springboot.mapper.exception.UploadValidationException;
import com.kh.chamreunvira.springboot.model.Comment;
import com.kh.chamreunvira.springboot.model.Post;
import com.kh.chamreunvira.springboot.model.User;
import com.kh.chamreunvira.springboot.repository.LikeRepository;
import com.kh.chamreunvira.springboot.security.AuthService;
import com.kh.chamreunvira.springboot.service.StorageService;
import com.kh.chamreunvira.springboot.utils.UploadValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PostMapper {

    private static final int MAX_POST_FILES = 10;
    private static final long MAX_POST_TOTAL_BYTES = 100L * 1024 * 1024;

    private final AuthService authService;
    private final LikeRepository likeRepository;
    private final StorageService storageService;
    private final UploadValidator uploadValidator;

    public Post mapperToEntity(PostRequest req , Long userId) throws Exception {
        Post post = new Post();
        post.setTitle(req.getTitle());
        post.setContent(req.getContent());
        post.setVisibility(req.getVisibility() == null
                ? com.kh.chamreunvira.springboot.enumz.PostVisibility.PUBLIC
                : req.getVisibility());
        List<MultipartFile> files = new ArrayList<>();
        if (req.getFiles() != null) {
            files.addAll(req.getFiles().stream().filter(file -> file != null && !file.isEmpty()).toList());
        }
        if (files.isEmpty() && req.getFile() != null && !req.getFile().isEmpty()) {
            files.add(req.getFile());
        }
        if (!files.isEmpty()) {
            List<PreparedUpload> preparedUploads = prepareUploads(files);
            List<String> uploadedFiles = new ArrayList<>();
            for (PreparedUpload upload : preparedUploads) {
                uploadedFiles.add(storageService.upload(upload.file(), upload.category()));
            }
            post.setImages(uploadedFiles);
            post.setImage(uploadedFiles.getFirst());
        }
        User user = authService.fetchUserById(userId);
        post.setUser(user);
        return post;
    }

    private List<PreparedUpload> prepareUploads(List<MultipartFile> files) {
        if (files.size() > MAX_POST_FILES) {
            throw new UploadValidationException("You can upload at most " + MAX_POST_FILES + " files per post.");
        }
        long totalBytes = files.stream().mapToLong(MultipartFile::getSize).sum();
        if (totalBytes > MAX_POST_TOTAL_BYTES) {
            throw new UploadValidationException("Total upload size for a post must be 100 MB or smaller.");
        }

        List<PreparedUpload> preparedUploads = new ArrayList<>();
        for (MultipartFile file : files) {
            UploadFileType fileType = uploadValidator.detect(file);
            UploadCategory category = fileType.isImage()
                    ? UploadCategory.POST_IMAGE
                    : fileType.isVideo()
                    ? UploadCategory.POST_VIDEO
                    : null;
            if (category == null) {
                throw new UploadValidationException("Post media must be JPEG, PNG, WebP, GIF, AVIF, MP4, WebM, or OGG.");
            }
            uploadValidator.validate(file, category);
            preparedUploads.add(new PreparedUpload(file, category));
        }
        return preparedUploads;
    }

    private record PreparedUpload(MultipartFile file, UploadCategory category) {
    }

    public List<CommentResponse> mapperToResponseFromComment(List<Comment> comments) {
        if (comments == null) return List.of();
        return comments.stream()
                .map(comment -> CommentResponse.builder()
                        .id(comment.getId())
                        .content(comment.getContent())
                        .userId(comment.getUser().getId())
                        .username(comment.getUser().getFullName())
                        .nickname(comment.getUser().getNickname())
                        .profile(comment.getUser().getProfile())
                        .verified(comment.getUser().isVerified())
                        .createAt(comment.getCreateAt())
                        .parentCommentId(comment.getParentCommentId())
                        .build())
                .toList();
    }

    public PostResponse mapperToResponse(Post post , Long userId) {
        return toPostResponse(post, userId);
    }

    public List<PostResponse> mapperToList(List<Post> posts , Long userId) {
        return posts.stream()
                .map(post -> toPostResponse(post, userId))
                .toList();
    }

    private PostResponse toPostResponse(Post post, Long userId) {
        return PostResponse.builder()
                .id(post.getId())
                .title(post.getTitle())
                .content(post.getContent())
                .image(post.getImage())
                .images(postImages(post))
                .authorResponse(toAuthorResponse(post.getUser()))
                .comments(mapperToResponseFromComment(post.getComments()))
                .likeCount(likeRepository.countByPostId(post.getId()))
                .likeByMe(likeRepository.existsByPostIdAndUserId(post.getId(), userId))
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .visibility(post.getVisibility() == null
                        ? com.kh.chamreunvira.springboot.enumz.PostVisibility.PUBLIC
                        : post.getVisibility())
                .build();
    }

    private AuthorResponse toAuthorResponse(User user) {
        AuthorResponse authorResponse = new AuthorResponse();
        authorResponse.setUserId(user.getId());
        authorResponse.setUsername(user.getFullName());
        authorResponse.setNickname(user.getNickname());
        authorResponse.setProfile(user.getProfile());
        authorResponse.setVerified(user.isVerified());
        return authorResponse;
    }

    private List<String> postImages(Post post) {
        if (post.getImages() != null && !post.getImages().isEmpty()) {
            return post.getImages();
        }
        return post.getImage() == null || post.getImage().isBlank() ? List.of() : List.of(post.getImage());
    }
}
