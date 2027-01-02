package com.ssangtteongnip.domain.jobapplication;

import java.util.List;
import java.util.Optional;

public interface JobApplicationRepository {
    JobApplication save(JobApplication application);
    Optional<JobApplication> findById(Long id);
    void delete(JobApplication application);

    // 사용자의 지원 건 중 status인 것을 조회한다. status가 null이면 상태를 가리지 않고 모두 조회한다. 정렬은 보장하지 않는다.
    List<JobApplication> findFilteredByStatus(Long userId, JobApplicationStatus status);

    // 아직 공고가 연결되지 않았고 지원 사이트가 같거나 비어 있는 본인의 지원 건에만 공고와 사이트를 기록하고, 바뀐 건 수(0 또는 1)를 돌려준다.
    // 확인과 변경을 한 문장으로 실행해 동시에 두 공고가 연결되지 않게 한다.
    int linkPosting(Long id, Long userId, JobSite jobSite, String postingKey);

    // 사용자의 지원 건을 구직 사이트별로 집계한다. 지원이 없는 사이트는 포함하지 않고,
    // 지원 건 수 내림차순, 같으면 사이트 이름 오름차순으로 정렬한다.
    List<JobSiteStatistics> summarizeByJobSite(Long userId);

    // 서류 제출 상태인 모든 사용자의 지원 건을 조회한다. 정렬은 보장하지 않는다.
    // 자동 불합격 기한이 지났는지는 조회하지 않고 도메인(JobApplication)이 판단한다.
    List<JobApplication> findPending();
}
