package com.ssangtteongnip.domain.jobapplication;

import java.time.LocalDate;

// 구직 사이트의 지원 내역에서 읽은 한 건.
public record AppliedPosting(
        String companyName,
        String position,
        LocalDate appliedDate,
        JobSite jobSite,
        String postingId
) {
    public String toPostingKey() {
        return JobApplication.toPostingKey(jobSite, postingId);
    }
}
