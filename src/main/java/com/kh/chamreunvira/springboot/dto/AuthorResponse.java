package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthorResponse {

    private Long userId;
    private String username;
    private String nickname;
    private String profile;
    private boolean verified;

    public AuthorResponse(Long userId, String username, String nickname, String profile) {
        this(userId, username, nickname, profile, false);
    }
}
