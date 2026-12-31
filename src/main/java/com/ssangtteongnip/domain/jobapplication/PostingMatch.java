package com.ssangtteongnip.domain.jobapplication;

// application은 비교된 기존 지원 건이다. 비교할 지원 건이 없는 NEW면 null이다.
public record PostingMatch(AppliedPosting posting, PostingMatchType type, JobApplication application) {}
