package com.kh.chamreunvira.springboot.controller;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import com.kh.chamreunvira.springboot.dto.UpdateProfileRequest;
import com.kh.chamreunvira.springboot.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.kh.chamreunvira.springboot.dto.ProfileResponse;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> getProfile() {
        return ResponseEntity.ok().body(ApiResponse.success("Success" , userService.getProfile()));
    }

    @GetMapping("/by-nickname/{nickname}")
    public ResponseEntity<ApiResponse<ProfileResponse>> getProfileByNickname(@PathVariable String nickname) {
        return ResponseEntity.ok().body(ApiResponse.success("Success", userService.getByNickname(nickname)));
    }

    @GetMapping("/profile/{nickname}")
    public ResponseEntity<ApiResponse<ProfileResponse>> getProfileByNicknamePath(@PathVariable String nickname) {
        return ResponseEntity.ok().body(ApiResponse.success("Success", userService.getByNickname(nickname)));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        ProfileResponse response = userService.update(request);
        return ResponseEntity.ok().body(ApiResponse.success("Update profile successfully" , response));
    }

    @PutMapping(value = "/profile/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProfileResponse>> updateAvatar(
            @RequestParam("profile") MultipartFile profile
    ) throws Exception {
        ProfileResponse response = userService.updateAvatar(profile);
        return ResponseEntity.ok().body(ApiResponse.success("Update profile photo successfully", response));
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<ProfileResponse>> updateVerification(
            @RequestParam(defaultValue = "true") boolean verified
    ) {
        ProfileResponse response = userService.updateVerification(verified);
        String msg = verified ? "Account verified successfully" : "Verification removed";
        return ResponseEntity.ok().body(ApiResponse.success(msg, response));
    }

}
