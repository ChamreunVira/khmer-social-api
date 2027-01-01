package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMuteRequest {

    private Boolean muted = Boolean.TRUE;
}
