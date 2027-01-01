package com.kh.chamreunvira.springboot.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallInviteRequest {

    @NotEmpty(message = "At least one participant is required.")
    private List<Long> participantIds;
}
