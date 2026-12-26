package com.shriya.backend.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class EnrollmentConfigResponse {
    private boolean paymentRequired;
    private long applicationFeePaise;
    private String sessionName;
}
