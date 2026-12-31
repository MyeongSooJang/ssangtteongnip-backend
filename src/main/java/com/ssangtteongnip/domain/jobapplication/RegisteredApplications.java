package com.ssangtteongnip.domain.jobapplication;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

// 한 사용자가 이미 등록한 지원 건 모음. 구직 사이트의 지원 내역과 비교한다.
public class RegisteredApplications {

    private final List<JobApplication> applications;

    public RegisteredApplications(List<JobApplication> applications) {
        this.applications = List.copyOf(applications);
    }

    // 결과는 postings와 같은 순서다. 연결 가능한 지원 건 하나는 공고 하나에만 짝짓는다.
    // 확인이 필요한 지원 건은 여러 공고에 함께 나올 수 있다. 어느 공고가 맞는지는 사용자가 정한다.
    public List<PostingMatch> matchPostings(List<AppliedPosting> postings) {
        Map<String, PostingMatch> certainMatches = new HashMap<>();
        List<JobApplication> unlinked = new ArrayList<>(applications);
        // 확실한 조건부터 모든 공고를 짝지어야, 덜 확실한 공고가 지원 건을 먼저 차지하지 않는다.
        addMatches(certainMatches, postings, unlinked, PostingMatchType.REGISTERED, JobApplication::isFromPosting);
        addMatches(certainMatches, postings, unlinked, PostingMatchType.LINKABLE,
                (application, posting) -> application.isSameApplication(posting) && application.hasSamePosition(posting));
        addMatches(certainMatches, postings, unlinked, PostingMatchType.LINKABLE, JobApplication::isSameApplication);
        return postings.stream()
                .map(posting -> {
                    PostingMatch certainMatch = certainMatches.get(posting.toPostingKey());
                    return certainMatch != null ? certainMatch : findUncertainMatch(posting, unlinked);
                })
                .toList();
    }

    private void addMatches(Map<String, PostingMatch> matches, List<AppliedPosting> postings,
                            List<JobApplication> unlinked, PostingMatchType type,
                            BiPredicate<JobApplication, AppliedPosting> condition) {
        for (AppliedPosting posting : postings) {
            if (matches.containsKey(posting.toPostingKey())) {
                continue;
            }
            unlinked.stream()
                    .filter(application -> condition.test(application, posting))
                    .findFirst()
                    .ifPresent(application -> {
                        matches.put(posting.toPostingKey(), new PostingMatch(posting, type, application));
                        unlinked.remove(application);
                    });
        }
    }

    // 회사 이름이 같은 지원 건, 지원일이 가까운 지원 건 순으로 고른다.
    private PostingMatch findUncertainMatch(AppliedPosting posting, List<JobApplication> unlinked) {
        Comparator<JobApplication> closestFirst = Comparator
                .comparing((JobApplication application) -> !application.hasSameCompany(posting))
                .thenComparingLong(application -> application.countDaysApart(posting));
        return unlinked.stream()
                .filter(application -> application.isSimilarApplication(posting))
                .min(closestFirst)
                .map(application -> new PostingMatch(posting, PostingMatchType.REVIEW, application))
                .orElseGet(() -> new PostingMatch(posting, PostingMatchType.NEW, null));
    }
}
