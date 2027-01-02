package com.ssangtteongnip.web.jobapplication;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssangtteongnip.application.service.JobApplicationService;
import com.ssangtteongnip.application.service.dto.JobApplicationResponse;
import com.ssangtteongnip.application.service.dto.JobSiteStatisticsResponse;
import com.ssangtteongnip.application.service.dto.PostingMatchResponse;
import com.ssangtteongnip.application.service.request.JobApplicationRequest;
import com.ssangtteongnip.application.service.request.PostingApplicationRequest;
import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.jobapplication.JobApplication;
import com.ssangtteongnip.domain.jobapplication.JobApplicationStatus;
import com.ssangtteongnip.domain.jobapplication.JobSite;
import com.ssangtteongnip.domain.jobapplication.PostingMatchType;
import com.ssangtteongnip.domain.jobapplication.ResumeView;
import com.ssangtteongnip.domain.user.TokenProvider;
import com.ssangtteongnip.global.config.SecurityConfig;
import com.ssangtteongnip.global.exception.BusinessException;
import com.ssangtteongnip.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(JobApplicationController.class)
@Import(SecurityConfig.class)
class JobApplicationControllerTest {

    private static final String BEARER = "Bearer valid-token";

    @Autowired MockMvc mockMvc;
    @MockitoBean TokenProvider tokenProvider;
    @Autowired ObjectMapper objectMapper;
    @MockitoBean JobApplicationService jobApplicationService;

    @BeforeEach
    void setUp() {
        given(tokenProvider.parseUserId("valid-token")).willReturn(1L);
    }

    private JobApplication sampleApplication() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        return JobApplication.create(1L, company, "백엔드 개발자", LocalDate.now());
    }

    @Test
    void POST_applications_지원_건을_등록한다() throws Exception {
        given(jobApplicationService.register(eq(1L), any())).willReturn(JobApplicationResponse.convert(sampleApplication()));

        mockMvc.perform(post("/api/applications")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("companyId", 1, "position", "백엔드 개발자", "appliedDate", LocalDate.now().toString(),
                                        "jobSite", "OTHER"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("RESUME_SUBMITTED"));
    }

    @Test
    void POST_applications_본문_필드를_구분해_서비스에_전달한다() throws Exception {
        given(jobApplicationService.register(eq(1L), any())).willReturn(JobApplicationResponse.convert(sampleApplication()));

        mockMvc.perform(post("/api/applications")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("companyId", 1, "position", "백엔드 개발자", "appliedDate", "2026-11-01",
                                        "jobSite", "OTHER", "deadline", "2026-11-30", "resumeView", "VIEWED"))))
                .andExpect(status().isCreated());

        verify(jobApplicationService).register(1L, new JobApplicationRequest(
                1L, "백엔드 개발자", LocalDate.of(2026, 11, 1), JobSite.OTHER,
                LocalDate.of(2026, 11, 30), ResumeView.VIEWED));
    }

    @Test
    void 구직_사이트가_없으면_지원_건_등록은_400을_반환한다() throws Exception {
        mockMvc.perform(post("/api/applications")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("companyId", 1, "position", "백엔드 개발자", "appliedDate", LocalDate.now().toString()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 지원_건을_삭제하면_200을_반환한다() throws Exception {
        mockMvc.perform(delete("/api/applications/7").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(jobApplicationService).delete(1L, 7L);
    }

    @Test
    void 없는_지원_건을_삭제하면_404를_반환한다() throws Exception {
        willThrow(new BusinessException(ErrorCode.APPLICATION_NOT_FOUND)).given(jobApplicationService).delete(1L, 7L);

        mockMvc.perform(delete("/api/applications/7").header("Authorization", BEARER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("APPLICATION_NOT_FOUND"));
    }

    @Test
    void 토큰이_없으면_지원_건_삭제는_401을_반환한다() throws Exception {
        mockMvc.perform(delete("/api/applications/7"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void PATCH_applications_job_site_구직_사이트를_변경한다() throws Exception {
        JobApplication app = sampleApplication();
        app.changeJobSite(JobSite.WANTED);
        given(jobApplicationService.changeJobSite(eq(1L), eq(1L), any())).willReturn(JobApplicationResponse.convert(app));

        mockMvc.perform(patch("/api/applications/1/job-site")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("jobSite", "WANTED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobSite").value("WANTED"));
    }

    @Test
    void 구직_사이트가_없으면_구직_사이트_변경은_400을_반환한다() throws Exception {
        mockMvc.perform(patch("/api/applications/1/job-site")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 토큰이_없으면_구직_사이트_변경은_401을_반환한다() throws Exception {
        mockMvc.perform(patch("/api/applications/1/job-site")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("jobSite", "WANTED"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void PATCH_applications_status_상태를_전이한다() throws Exception {
        JobApplication app = sampleApplication();
        app.startInterview(java.time.LocalDateTime.of(2026, 11, 5, 10, 0));
        given(jobApplicationService.decideResult(eq(1L), eq(1L), any())).willReturn(JobApplicationResponse.convert(app));

        mockMvc.perform(patch("/api/applications/1/status")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "INTERVIEW"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("INTERVIEW"));
    }

    @Test
    void GET_applications_status를_주지_않으면_상태를_가리지_않고_조회한다() throws Exception {
        given(jobApplicationService.findAll(1L, null)).willReturn(java.util.List.of(JobApplicationResponse.convert(sampleApplication())));

        mockMvc.perform(get("/api/applications")
                        .header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("RESUME_SUBMITTED"));
    }

    @Test
    void GET_applications_status로_면접_단계_지원_건만_조회한다() throws Exception {
        JobApplication app = sampleApplication();
        app.startInterview(java.time.LocalDateTime.of(2026, 11, 5, 10, 0));
        given(jobApplicationService.findAll(1L, JobApplicationStatus.INTERVIEW)).willReturn(java.util.List.of(JobApplicationResponse.convert(app)));

        mockMvc.perform(get("/api/applications")
                        .header("Authorization", BEARER).param("status", "INTERVIEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].status").value("INTERVIEW"));
    }

    @Test
    void 지원_건_등록_시_필수값이_없으면_400을_반환한다() throws Exception {
        mockMvc.perform(post("/api/applications")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("position", "백엔드 개발자"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 상태_전이_요청에_상태가_없으면_400을_반환한다() throws Exception {
        mockMvc.perform(patch("/api/applications/1/status")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 허용되지_않는_상태_전이는_400과_에러_코드를_반환한다() throws Exception {
        given(jobApplicationService.decideResult(eq(1L), eq(1L), any()))
                .willThrow(new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION));

        mockMvc.perform(patch("/api/applications/1/status")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "ACCEPTED"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void 단건_조회한_지원_건의_상태와_직무를_반환한다() throws Exception {
        given(jobApplicationService.findDetail(1L, 1L)).willReturn(JobApplicationResponse.convert(sampleApplication()));

        mockMvc.perform(get("/api/applications/1").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.position").value("백엔드 개발자"))
                .andExpect(jsonPath("$.data.status").value("RESUME_SUBMITTED"));
    }

    @Test
    void 지원_건_응답은_회사를_담고_소유자_식별값은_담지_않는다() throws Exception {
        given(jobApplicationService.findDetail(1L, 1L)).willReturn(JobApplicationResponse.convert(sampleApplication()));

        mockMvc.perform(get("/api/applications/1").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.company.name").value("카카오"))
                .andExpect(jsonPath("$.data.userId").doesNotExist());
    }

    @Test
    void GET_applications_stats_job_site_사이트별_서류_통과율을_반환한다() throws Exception {
        given(jobApplicationService.summarizeByJobSite(1L)).willReturn(java.util.List.of(
                new JobSiteStatisticsResponse(JobSite.SARAMIN, 10, 3, 0.3)));

        mockMvc.perform(get("/api/applications/stats/job-site").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].jobSite").value("SARAMIN"))
                .andExpect(jsonPath("$.data[0].applicationCount").value(10))
                .andExpect(jsonPath("$.data[0].documentPassedCount").value(3))
                .andExpect(jsonPath("$.data[0].documentPassRate").value(0.3));
    }

    @Test
    void 토큰이_없으면_사이트별_집계는_401을_반환한다() throws Exception {
        mockMvc.perform(get("/api/applications/stats/job-site"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 지원_건_응답에_서류_통과_시점이_담긴다() throws Exception {
        JobApplication app = sampleApplication();
        app.startInterview(java.time.LocalDateTime.of(2026, 11, 5, 10, 0));
        given(jobApplicationService.findDetail(1L, 1L)).willReturn(JobApplicationResponse.convert(app));

        mockMvc.perform(get("/api/applications/1").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.documentPassed").value(true))
                .andExpect(jsonPath("$.data.documentPassedAt").value("2026-11-05T10:00:00"));
    }

    @Test
    void 존재하지_않거나_남의_지원_건은_404를_반환한다() throws Exception {
        given(jobApplicationService.findDetail(1L, 1L)).willThrow(new BusinessException(ErrorCode.APPLICATION_NOT_FOUND));

        mockMvc.perform(get("/api/applications/1").header("Authorization", BEARER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("APPLICATION_NOT_FOUND"));
    }

    @Test
    void GET_applications_토큰이_없으면_401을_반환한다() throws Exception {
        mockMvc.perform(get("/api/applications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
    }

    @Test
    void PATCH_applications_deadline_공고_마감일을_변경한다() throws Exception {
        JobApplication app = sampleApplication();
        app.changeDeadline(LocalDate.of(2026, 11, 30));
        given(jobApplicationService.changeDeadline(eq(1L), eq(1L),
                eq(LocalDate.of(2026, 11, 30)))).willReturn(JobApplicationResponse.convert(app));

        mockMvc.perform(patch("/api/applications/1/deadline")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("deadline", "2026-11-30"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.deadline").value("2026-11-30"));
    }

    @Test
    void 마감일이_없으면_마감일_변경은_400을_반환한다() throws Exception {
        mockMvc.perform(patch("/api/applications/1/deadline")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 토큰이_없으면_마감일_변경은_401을_반환한다() throws Exception {
        mockMvc.perform(patch("/api/applications/1/deadline")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("deadline", "2026-11-30"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void PATCH_applications_resume_view_열람_여부를_변경한다() throws Exception {
        JobApplication app = sampleApplication();
        app.changeResumeView(ResumeView.VIEWED);
        given(jobApplicationService.changeResumeView(eq(1L), eq(1L),
                eq(ResumeView.VIEWED))).willReturn(JobApplicationResponse.convert(app));

        mockMvc.perform(patch("/api/applications/1/resume-view")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("resumeView", "VIEWED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.resumeView").value("VIEWED"));
    }

    @Test
    void 열람_여부가_없으면_열람_여부_변경은_400을_반환한다() throws Exception {
        mockMvc.perform(patch("/api/applications/1/resume-view")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 지원_건_응답에_마감일과_열람_여부와_자동_불합격_시각이_담긴다() throws Exception {
        JobApplication app = JobApplication.create(1L, Company.create("카카오", "IT", "https://kakao.com"), "백엔드 개발자",
                LocalDate.of(2026, 10, 1), JobSite.SARAMIN, LocalDate.of(2026, 10, 10), ResumeView.NOT_VIEWED);
        app.rejectIfExpired(LocalDateTime.of(2026, 11, 11, 7, 0));
        given(jobApplicationService.findDetail(1L, 1L)).willReturn(JobApplicationResponse.convert(app));

        mockMvc.perform(get("/api/applications/1").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.deadline").value("2026-10-10"))
                .andExpect(jsonPath("$.data.resumeView").value("NOT_VIEWED"))
                .andExpect(jsonPath("$.data.autoRejectedAt").value("2026-11-11T07:00:00"));
    }

    private Map<String, String> postingBody(String postingId) {
        return Map.of("companyName", "(주)카카오", "position", "백엔드 개발자", "appliedDate", "2026-11-01",
                "jobSite", "SARAMIN", "postingId", postingId, "deadline", "2026-11-30");
    }

    @Test
    void 공고에서_읽은_지원을_등록하면_201과_지원_건을_반환한다() throws Exception {
        PostingApplicationRequest expected = new PostingApplicationRequest("(주)카카오", "백엔드 개발자",
                LocalDate.of(2026, 11, 1), JobSite.SARAMIN, "55886795", LocalDate.of(2026, 11, 30), ResumeView.NOT_VIEWED);
        given(jobApplicationService.registerFromPosting(1L, expected))
                .willReturn(JobApplicationResponse.convert(sampleApplication()));

        mockMvc.perform(post("/api/applications/from-posting")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(postingBody("55886795"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.company.name").value("카카오"));
    }

    @Test
    void 이미_등록된_공고면_409와_구분되는_오류_코드를_반환한다() throws Exception {
        given(jobApplicationService.registerFromPosting(eq(1L), any()))
                .willThrow(new BusinessException(ErrorCode.APPLICATION_ALREADY_EXISTS));

        mockMvc.perform(post("/api/applications/from-posting")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(postingBody("55886795"))))
                .andExpect(status().isConflict())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("APPLICATION_ALREADY_EXISTS")));
    }

    @Test
    void 공고_번호가_비어_있으면_400을_반환한다() throws Exception {
        mockMvc.perform(post("/api/applications/from-posting")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(postingBody(" "))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 토큰_없이_공고에서_지원을_등록하면_401을_반환한다() throws Exception {
        mockMvc.perform(post("/api/applications/from-posting")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(postingBody("55886795"))))
                .andExpect(status().isUnauthorized());
    }

    private String matchesBody(String postingId) {
        return """
                {"postings": [{"companyName": "카카오", "position": "백엔드", "appliedDate": "2026-10-02",
                               "jobSite": "SARAMIN", "postingId": "%s"}]}
                """.formatted(postingId);
    }

    @Test
    void 지원_내역을_비교하면_분류_결과를_반환한다() throws Exception {
        given(jobApplicationService.matchPostings(eq(1L), any())).willReturn(java.util.List.of(
                new PostingMatchResponse(JobSite.SARAMIN, "100", PostingMatchType.NEW, null)));

        mockMvc.perform(post("/api/applications/from-posting/matches").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content(matchesBody("100")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].postingId").value("100"))
                .andExpect(jsonPath("$.data[0].type").value("NEW"));
    }

    @Test
    void 비교할_내역_중_하나라도_공고_번호가_없으면_400을_반환한다() throws Exception {
        mockMvc.perform(post("/api/applications/from-posting/matches").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content(matchesBody(" ")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 이미_공고가_연결된_지원이면_409를_반환한다() throws Exception {
        given(jobApplicationService.linkPosting(eq(1L), eq(10L), any()))
                .willThrow(new BusinessException(ErrorCode.POSTING_NOT_LINKABLE));

        mockMvc.perform(patch("/api/applications/10/posting").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobSite\": \"SARAMIN\", \"postingId\": \"100\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("POSTING_NOT_LINKABLE")));
    }

    @Test
    void 서류_통과를_표시하면_200과_통과_시점을_반환한다() throws Exception {
        JobApplication app = sampleApplication();
        app.passDocument(LocalDateTime.of(2026, 11, 5, 10, 0));
        given(jobApplicationService.passDocument(1L, 1L)).willReturn(JobApplicationResponse.convert(app));

        mockMvc.perform(post("/api/applications/1/document-pass").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.documentPassedAt").value("2026-11-05T10:00:00"));
    }

    @Test
    void 서류_통과를_취소하면_200과_지원_건을_반환한다() throws Exception {
        given(jobApplicationService.cancelDocumentPass(1L, 1L))
                .willReturn(JobApplicationResponse.convert(sampleApplication()));

        mockMvc.perform(delete("/api/applications/1/document-pass").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.position").value("백엔드 개발자"));
    }

    @Test
    void 취소할_수_없는_서류_통과면_400을_반환한다() throws Exception {
        given(jobApplicationService.cancelDocumentPass(1L, 1L))
                .willThrow(new BusinessException(ErrorCode.DOCUMENT_PASS_NOT_CANCELABLE));

        mockMvc.perform(delete("/api/applications/1/document-pass").header("Authorization", BEARER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOCUMENT_PASS_NOT_CANCELABLE"));
    }

    @Test
    void 토큰이_없으면_서류_통과_표시는_401을_반환한다() throws Exception {
        mockMvc.perform(post("/api/applications/1/document-pass"))
                .andExpect(status().isUnauthorized());
    }
}
