package com.ssangtteongnip.application.service.request;

import com.ssangtteongnip.domain.jobapplication.JobSite;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PostingApplicationRequest(
        @NotBlank @Size(max = 255) String companyName,
        @NotBlank @Size(max = 255) String position,
        @NotNull LocalDate appliedDate,
        @NotNull JobSite jobSite,
        @NotBlank @Size(max = 100) String postingId,
        LocalDate deadline
) {}
