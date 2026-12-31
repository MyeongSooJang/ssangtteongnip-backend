package com.ssangtteongnip.application.service.dto;

import com.ssangtteongnip.domain.jobapplication.JobSite;
import com.ssangtteongnip.domain.jobapplication.PostingMatch;
import com.ssangtteongnip.domain.jobapplication.PostingMatchType;

// application은 비교된 기존 지원 건이며, type이 NEW면 null이다.
public record PostingMatchResponse(
        JobSite jobSite,
        String postingId,
        PostingMatchType type,
        JobApplicationResponse application) {

    public static PostingMatchResponse convert(PostingMatch match) {
        JobApplicationResponse application = match.application() == null
                ? null
                : JobApplicationResponse.convert(match.application());
        return new PostingMatchResponse(match.posting().jobSite(), match.posting().postingId(), match.type(), application);
    }
}
