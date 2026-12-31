package com.ssangtteongnip.domain.jobapplication;

// 구직 사이트의 지원 내역을 기존 지원 건과 비교한 결과.
public enum PostingMatchType {
    // 같은 공고가 이미 등록되어 있다.
    REGISTERED,
    // 직접 입력한 지원 건과 회사, 지원일이 같다. 그 지원 건에 공고를 연결하면 된다.
    LINKABLE,
    // 비슷한 지원 건이 있지만 같은 지원인지 확실하지 않아 사용자가 정해야 한다.
    REVIEW,
    NEW
}
