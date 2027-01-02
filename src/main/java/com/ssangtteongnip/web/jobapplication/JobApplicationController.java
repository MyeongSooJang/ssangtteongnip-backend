package com.ssangtteongnip.web.jobapplication;

import com.ssangtteongnip.application.service.JobApplicationService;
import com.ssangtteongnip.application.service.dto.JobApplicationResponse;
import com.ssangtteongnip.application.service.dto.JobSiteStatisticsResponse;
import com.ssangtteongnip.application.service.dto.PostingMatchResponse;
import com.ssangtteongnip.application.service.request.JobApplicationRequest;
import com.ssangtteongnip.application.service.request.PostingApplicationRequest;
import com.ssangtteongnip.application.service.request.PostingLinkRequest;
import com.ssangtteongnip.domain.jobapplication.JobApplicationStatus;
import com.ssangtteongnip.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<JobApplicationResponse> register(@AuthenticationPrincipal Long userId,
                                                @RequestBody @Valid JobApplicationRequest request) {
        return ApiResponse.ok(jobApplicationService.register(userId, request));
    }

    // 브라우저 확장이 지원 완료를 감지했을 때 부른다. 이미 등록된 공고면 409 APPLICATION_ALREADY_EXISTS다.
    // 409 COMPANY_ALREADY_EXISTS는 같은 회사가 동시에 등록된 충돌이라 다시 보내면 등록된다.
    @PostMapping("/from-posting")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<JobApplicationResponse> registerFromPosting(@AuthenticationPrincipal Long userId,
                                                @RequestBody @Valid PostingApplicationRequest request) {
        return ApiResponse.ok(jobApplicationService.registerFromPosting(userId, request));
    }

    // 브라우저 확장이 지원 내역을 가져오기 전에 기존 지원 건과 비교한다. 저장하지 않는다.
    @PostMapping("/from-posting/matches")
    public ApiResponse<List<PostingMatchResponse>> matchPostings(@AuthenticationPrincipal Long userId,
                                                @RequestBody @Valid PostingMatchesRequest request) {
        return ApiResponse.ok(jobApplicationService.matchPostings(userId, request.postings()));
    }

    @PatchMapping("/{id}/posting")
    public ApiResponse<JobApplicationResponse> linkPosting(@AuthenticationPrincipal Long userId,
                                                   @PathVariable Long id,
                                                   @RequestBody @Valid PostingLinkRequest request) {
        return ApiResponse.ok(jobApplicationService.linkPosting(userId, id, request));
    }

    @GetMapping
    public ApiResponse<List<JobApplicationResponse>> findAll(@AuthenticationPrincipal Long userId,
                                                     @RequestParam(required = false) JobApplicationStatus status) {
        return ApiResponse.ok(jobApplicationService.findAll(userId, status));
    }

    @GetMapping("/stats/job-site")
    public ApiResponse<List<JobSiteStatisticsResponse>> summarizeByJobSite(@AuthenticationPrincipal Long userId) {
        return ApiResponse.ok(jobApplicationService.summarizeByJobSite(userId));
    }

    @GetMapping("/{id}")
    public ApiResponse<JobApplicationResponse> findById(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return ApiResponse.ok(jobApplicationService.findDetail(userId, id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        jobApplicationService.delete(userId, id);
        return ApiResponse.ok();
    }

    @PatchMapping("/{id}/job-site")
    public ApiResponse<JobApplicationResponse> changeJobSite(@AuthenticationPrincipal Long userId,
                                                     @PathVariable Long id,
                                                     @RequestBody @Valid JobApplicationJobSiteRequest request) {
        return ApiResponse.ok(jobApplicationService.changeJobSite(userId, id, request.jobSite()));
    }

    @PatchMapping("/{id}/deadline")
    public ApiResponse<JobApplicationResponse> changeDeadline(@AuthenticationPrincipal Long userId,
                                                      @PathVariable Long id,
                                                      @RequestBody @Valid JobApplicationDeadlineRequest request) {
        return ApiResponse.ok(jobApplicationService.changeDeadline(userId, id, request.deadline()));
    }

    @PatchMapping("/{id}/resume-view")
    public ApiResponse<JobApplicationResponse> changeResumeView(@AuthenticationPrincipal Long userId,
                                                        @PathVariable Long id,
                                                        @RequestBody @Valid JobApplicationResumeViewRequest request) {
        return ApiResponse.ok(jobApplicationService.changeResumeView(userId, id, request.resumeView()));
    }

    // 면접 기록 없이 서류 통과만 표시한다. 면접에서 떨어진 지난 지원처럼 이미 불합격인 건에도 쓸 수 있다.
    @PostMapping("/{id}/document-pass")
    public ApiResponse<JobApplicationResponse> passDocument(@AuthenticationPrincipal Long userId,
                                                    @PathVariable Long id) {
        return ApiResponse.ok(jobApplicationService.passDocument(userId, id));
    }

    @DeleteMapping("/{id}/document-pass")
    public ApiResponse<JobApplicationResponse> cancelDocumentPass(@AuthenticationPrincipal Long userId,
                                                          @PathVariable Long id) {
        return ApiResponse.ok(jobApplicationService.cancelDocumentPass(userId, id));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<JobApplicationResponse> decideResult(@AuthenticationPrincipal Long userId,
                                                    @PathVariable Long id,
                                                    @RequestBody @Valid JobApplicationStatusRequest request) {
        return ApiResponse.ok(jobApplicationService.decideResult(userId, id, request.status()));
    }
}
