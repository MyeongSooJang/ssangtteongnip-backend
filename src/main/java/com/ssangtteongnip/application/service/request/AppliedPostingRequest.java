package com.ssangtteongnip.application.service.request;

import com.ssangtteongnip.domain.jobapplication.AppliedPosting;
import com.ssangtteongnip.domain.jobapplication.JobSite;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record AppliedPostingRequest(
        @NotBlank @Size(max = 255) String companyName,
        @NotBlank @Size(max = 255) String position,
        @NotNull LocalDate appliedDate,
        @NotNull JobSite jobSite,
        @NotBlank @Size(max = 100) String postingId
) {
    public AppliedPosting toAppliedPosting() {
        return new AppliedPosting(companyName, position, appliedDate, jobSite, postingId);
    }
}
