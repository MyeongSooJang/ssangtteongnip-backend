package com.ssangtteongnip.application.service;

import com.ssangtteongnip.application.service.dto.JobApplicationResponse;
import com.ssangtteongnip.application.service.dto.JobSiteStatisticsResponse;
import com.ssangtteongnip.application.service.dto.PostingMatchResponse;
import com.ssangtteongnip.application.service.request.AppliedPostingRequest;
import com.ssangtteongnip.application.service.request.JobApplicationRequest;
import com.ssangtteongnip.application.service.request.PostingApplicationRequest;
import com.ssangtteongnip.application.service.request.PostingLinkRequest;
import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.interview.InterviewRepository;
import com.ssangtteongnip.domain.jobapplication.AppliedPosting;
import com.ssangtteongnip.domain.jobapplication.JobApplication;
import com.ssangtteongnip.domain.jobapplication.JobApplicationRepository;
import com.ssangtteongnip.domain.jobapplication.JobApplicationStatus;
import com.ssangtteongnip.domain.jobapplication.JobSite;
import com.ssangtteongnip.domain.jobapplication.RegisteredApplications;
import com.ssangtteongnip.domain.jobapplication.ResumeView;
import com.ssangtteongnip.domain.review.ReviewRepository;
import com.ssangtteongnip.domain.schedule.ScheduleRepository;
import com.ssangtteongnip.global.exception.BusinessException;
import com.ssangtteongnip.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JobApplicationService {

    private final JobApplicationRepository jobApplicationRepository;
    private final ScheduleRepository scheduleRepository;
    private final ReviewRepository reviewRepository;
    private final InterviewRepository interviewRepository;
    private final CompanyService companyService;
    private final Clock clock;

    @Transactional
    public JobApplicationResponse register(Long userId, JobApplicationRequest request) {
        Company company = companyService.findById(request.companyId());
        JobApplication saved = jobApplicationRepository.save(
                JobApplication.create(userId, company, request.position(), request.appliedDate(),
                        request.jobSite(), request.deadline(), request.resumeView())
        );
        return JobApplicationResponse.convert(saved);
    }

    // 브라우저 확장이 구직 사이트의 공고에서 읽은 값으로 등록한다. 회사는 이름으로 찾고 없으면 새로 등록한다.
    @Transactional
    public JobApplicationResponse registerFromPosting(Long userId, PostingApplicationRequest request) {
        Company company = companyService.findOrRegister(request.companyName());
        JobApplication application = JobApplication.createFromPosting(userId, company, request.position(),
                request.appliedDate(), request.jobSite(), request.postingId(), request.deadline(),
                request.resumeView());
        JobApplication saved = executeUnlessPostingTaken(() -> jobApplicationRepository.save(application));
        return JobApplicationResponse.convert(saved);
    }

    // 구직 사이트의 지원 내역을 본인의 기존 지원 건과 비교한다. 아무것도 바꾸지 않는다.
    public List<PostingMatchResponse> matchPostings(Long userId, List<AppliedPostingRequest> requests) {
        List<AppliedPosting> postings = requests.stream()
                .map(AppliedPostingRequest::toAppliedPosting)
                .toList();
        RegisteredApplications registered =
                new RegisteredApplications(jobApplicationRepository.findFilteredByStatus(userId, null));
        return registered.matchPostings(postings).stream()
                .map(PostingMatchResponse::convert)
                .toList();
    }

    // 직접 입력한 지원 건에 공고를 연결해, 같은 공고가 다시 등록되지 않게 한다.
    @Transactional
    public JobApplicationResponse linkPosting(Long userId, Long id, PostingLinkRequest request) {
        findById(userId, id);
        String postingKey = JobApplication.toPostingKey(request.jobSite(), request.postingId());
        int linked = executeUnlessPostingTaken(() -> 
                jobApplicationRepository.linkPosting(id, userId, request.jobSite(), postingKey));
        JobApplication application = findById(userId, id);
        // 응답을 받지 못해 같은 공고를 다시 연결한 요청은 성공으로 본다.
        if (linked == 0 && !application.isLinked(postingKey)) {
            throw new BusinessException(ErrorCode.POSTING_NOT_LINKABLE);
        }
        return JobApplicationResponse.convert(application);
    }

    // 미리 조회하지 않고 저장부터 한다. 동시에 같은 공고가 와도 DB 유니크 제약이 하나만 남긴다.
    private <T> T executeUnlessPostingTaken(Supplier<T> change) {
        try {
            return change.get();
        } catch (DataIntegrityViolationException e) {
            String cause = NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            if (cause != null && cause.toLowerCase(Locale.ROOT).contains(JobApplication.UNIQUE_POSTING_CONSTRAINT)) {
                throw new BusinessException(ErrorCode.APPLICATION_ALREADY_EXISTS);
            }
            throw e;
        }
    }

    // status가 null이면 상태를 가리지 않고 모두 조회한다.
    public List<JobApplicationResponse> findAll(Long userId, JobApplicationStatus status) {
        return jobApplicationRepository.findFilteredByStatus(userId, status).stream()
                .map(JobApplicationResponse::convert)
                .toList();
    }

    public List<JobSiteStatisticsResponse> summarizeByJobSite(Long userId) {
        return jobApplicationRepository.summarizeByJobSite(userId).stream()
                .map(JobSiteStatisticsResponse::convert)
                .toList();
    }

    public JobApplication findById(Long userId, Long id) {
        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.APPLICATION_NOT_FOUND));
        application.validateOwner(userId);
        return application;
    }

    public JobApplicationResponse findDetail(Long userId, Long id) {
        return JobApplicationResponse.convert(findById(userId, id));
    }

    @Transactional
    public JobApplicationResponse changeJobSite(Long userId, Long id, JobSite jobSite) {
        JobApplication application = findById(userId, id);
        application.changeJobSite(jobSite);
        return JobApplicationResponse.convert(application);
    }

    @Transactional
    public JobApplicationResponse changeDeadline(Long userId, Long id, LocalDate deadline) {
        JobApplication application = findById(userId, id);
        application.changeDeadline(deadline);
        return JobApplicationResponse.convert(application);
    }

    @Transactional
    public JobApplicationResponse changeResumeView(Long userId, Long id, ResumeView resumeView) {
        JobApplication application = findById(userId, id);
        application.changeResumeView(resumeView);
        return JobApplicationResponse.convert(application);
    }

    @Transactional
    public JobApplicationResponse decideResult(Long userId, Long id, JobApplicationStatus status) {
        JobApplication application = findById(userId, id);
        status.apply(application);
        return JobApplicationResponse.convert(application);
    }

    @Transactional
    public JobApplicationResponse passDocument(Long userId, Long id) {
        JobApplication application = findById(userId, id);
        application.passDocument(LocalDateTime.now(clock));
        return JobApplicationResponse.convert(application);
    }

    @Transactional
    public JobApplicationResponse cancelDocumentPass(Long userId, Long id) {
        JobApplication application = findById(userId, id);
        application.cancelDocumentPass();
        return JobApplicationResponse.convert(application);
    }

    // 지원에 딸린 일정, 후기, 면접 기록도 함께 지운다. 회사는 다른 사용자와 함께 쓰므로 남긴다.
    @Transactional
    public void delete(Long userId, Long id) {
        JobApplication application = findById(userId, id);
        scheduleRepository.deleteByApplicationId(id);
        reviewRepository.deleteByApplicationId(id);
        interviewRepository.deleteByApplicationId(id);
        jobApplicationRepository.delete(application);
    }

    // 마감일(없으면 지원일) + 1달이 지난 서류 제출 건을 불합격으로 바꾸고, 바꾼 건 수를 돌려준다.
    @Transactional
    public int rejectExpiredApplications(LocalDateTime now) {
        int rejected = 0;
        for (JobApplication application : jobApplicationRepository.findPending()) {
            if (application.rejectIfExpired(now)) {
                rejected++;
            }
        }
        return rejected;
    }
}
