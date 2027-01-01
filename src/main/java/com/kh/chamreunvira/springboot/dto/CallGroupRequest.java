package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.CallMediaType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallGroupRequest {

    @NotBlank(message = "Call title is required.")
    @Size(max = 120, message = "Call title must be 120 characters or fewer.")
    private String title;

    @NotEmpty(message = "At least one participant is required.")
    private List<Long> participantIds;

    private CallMediaType callType;
}
