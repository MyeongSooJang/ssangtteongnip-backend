package com.ssangtteongnip.domain.jobapplication;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// 한 사용자가 이미 등록한 지원 건 모음. 구직 사이트의 지원 내역과 비교한다.
public class RegisteredApplications {

    private final List<JobApplication> applications;

    public RegisteredApplications(List<JobApplication> applications) {
        this.applications = List.copyOf(applications);
    }

    // 결과는 postings와 같은 순서다. 지원 건 하나는 공고 하나에만 연결할 수 있다.
    public List<PostingMatch> matchPostings(List<AppliedPosting> postings) {
        Map<AppliedPosting, PostingMatch> certainMatches = new HashMap<>();
        List<JobApplication> unlinked = new ArrayList<>(applications);
        // 확실한 것부터 모두 짝지어야, 남은 지원 건만 확인 대상으로 보여 줄 수 있다.
        for (AppliedPosting posting : postings) {
            findCertainMatch(posting, unlinked).ifPresent(match -> {
                certainMatches.put(posting, match);
                unlinked.remove(match.application());
            });
        }
        return postings.stream()
                .map(posting -> certainMatches.containsKey(posting)
                        ? certainMatches.get(posting)
                        : findUncertainMatch(posting, unlinked))
                .toList();
    }

    private Optional<PostingMatch> findCertainMatch(AppliedPosting posting, List<JobApplication> unlinked) {
        Optional<JobApplication> registered = applications.stream()
                .filter(application -> application.isFromPosting(posting))
                .findFirst();
        if (registered.isPresent()) {
            return registered.map(application ->
                    new PostingMatch(posting, PostingMatchType.REGISTERED, application));
        }
        return unlinked.stream()
                .filter(application -> application.isSameApplication(posting))
                // 같은 날 같은 회사에 여러 건 지원했으면 공고명이 같은 지원 건을 먼저 고른다.
                .min(Comparator.comparing(application -> !application.hasSamePosition(posting)))
                .map(application -> new PostingMatch(posting, PostingMatchType.LINKABLE, application));
    }

    private PostingMatch findUncertainMatch(AppliedPosting posting, List<JobApplication> unlinked) {
        return unlinked.stream()
                .filter(application -> application.isSimilarApplication(posting))
                .min(Comparator.comparing(application -> !application.isAppliedOnSameDate(posting)))
                .map(application -> new PostingMatch(posting, PostingMatchType.REVIEW, application))
                .orElseGet(() -> new PostingMatch(posting, PostingMatchType.NEW, null));
    }
}
