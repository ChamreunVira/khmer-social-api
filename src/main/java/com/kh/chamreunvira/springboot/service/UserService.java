package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.ProfileResponse;
import com.kh.chamreunvira.springboot.dto.UpdateProfileRequest;
import org.springframework.web.multipart.MultipartFile;

public interface UserService {

    ProfileResponse getProfile();

    ProfileResponse getByNickname(String nickname);

    ProfileResponse update(UpdateProfileRequest req);

    ProfileResponse updateAvatar(MultipartFile file) throws Exception;

    ProfileResponse updateVerification(boolean verified);

}
