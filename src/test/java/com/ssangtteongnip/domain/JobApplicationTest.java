package com.ssangtteongnip.domain;

import com.ssangtteongnip.domain.jobapplication.JobApplication;
import com.ssangtteongnip.domain.jobapplication.JobApplicationStatus;
import com.ssangtteongnip.domain.jobapplication.JobSite;
import com.ssangtteongnip.domain.jobapplication.ResumeView;
import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.ssangtteongnip.support.ErrorCodeAssertions.assertErrorCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobApplicationTest {

    private static final Long OWNER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final LocalDateTime PASSED_AT = LocalDateTime.of(2026, 11, 5, 10, 0);
    private static final LocalDate DEADLINE = LocalDate.of(2026, 10, 10);

    private JobApplication applicationInResumeSubmitted() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        return JobApplication.create(OWNER_ID, company, "백엔드 개발자", LocalDate.of(2026, 11, 1));
    }

    private JobApplication applicationInInterview() {
        JobApplication app = applicationInResumeSubmitted();
        app.startInterview(PASSED_AT);
        return app;
    }

    private JobApplication applicationWithDeadline(LocalDate deadline) {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        return JobApplication.create(OWNER_ID, company, "백엔드 개발자", LocalDate.of(2026, 10, 1),
                JobSite.SARAMIN, deadline, ResumeView.NOT_VIEWED);
    }

    @Test
    void 지원을_새로_만들면_서류_제출_상태이다() {
        JobApplication app = applicationInResumeSubmitted();

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.RESUME_SUBMITTED);
    }

    @Test
    void 사이트를_모르던_지원도_구직_사이트를_지정할_수_있다() {
        JobApplication app = applicationInResumeSubmitted();

        app.changeJobSite(JobSite.WANTED);

        assertThat(app.getJobSite()).isEqualTo(JobSite.WANTED);
    }

    @Test
    void 지정한_구직_사이트는_다른_사이트로_바꿀_수_있다() {
        JobApplication app = applicationInResumeSubmitted();
        app.changeJobSite(JobSite.WANTED);

        app.changeJobSite(JobSite.OTHER);

        assertThat(app.getJobSite()).isEqualTo(JobSite.OTHER);
    }

    @Test
    void 구직_사이트를_비워서_바꿀_수는_없다() {
        JobApplication app = applicationInResumeSubmitted();
        app.changeJobSite(JobSite.WANTED);

        assertThatThrownBy(() -> app.changeJobSite(null)).isInstanceOf(NullPointerException.class);
        assertThat(app.getJobSite()).isEqualTo(JobSite.WANTED);
    }

    @Test
    void 서류_제출_상태의_지원은_면접으로_전이할_수_있다() {
        JobApplication app = applicationInResumeSubmitted();

        app.startInterview(PASSED_AT);

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.INTERVIEW);
    }

    @Test
    void 면접으로_전이하면_서류_통과_시점이_기록된다() {
        JobApplication app = applicationInResumeSubmitted();

        app.startInterview(PASSED_AT);

        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
        assertThat(app.isDocumentPassed()).isTrue();
    }

    @Test
    void 새로_만든_지원은_서류_통과_전이다() {
        assertThat(applicationInResumeSubmitted().isDocumentPassed()).isFalse();
    }

    @Test
    void 면접_후_불합격이_되어도_서류_통과_기록은_유지된다() {
        JobApplication app = applicationInInterview();

        app.reject();

        assertThat(app.isDocumentPassed()).isTrue();
        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
    }

    @Test
    void 면접_후_합격해도_서류_통과_기록은_유지된다() {
        JobApplication app = applicationInInterview();

        app.accept();

        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
    }

    @Test
    void 서류_단계에서_불합격하면_서류_통과로_기록되지_않는다() {
        JobApplication app = applicationInResumeSubmitted();

        app.reject();

        assertThat(app.isDocumentPassed()).isFalse();
        assertThat(app.getDocumentPassedAt()).isNull();
    }

    @Test
    void 면접_일정이_또_잡혀도_최초_서류_통과_시점을_덮어쓰지_않는다() {
        JobApplication app = applicationInInterview();

        app.startInterview(PASSED_AT.plusDays(3));

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.INTERVIEW);
        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
    }

    @Test
    void 이미_불합격한_지원에_면접_일정이_잡혀도_상태와_기록은_바뀌지_않는다() {
        JobApplication app = applicationInResumeSubmitted();
        app.reject();

        app.startInterview(PASSED_AT);

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.REJECTED);
        assertThat(app.isDocumentPassed()).isFalse();
    }

    @Test
    void 면접_중인_지원은_합격으로_전이할_수_있다() {
        JobApplication app = applicationInInterview();

        app.accept();

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.ACCEPTED);
    }

    @Test
    void 서류_제출_상태의_지원은_불합격으로_전이할_수_있다() {
        JobApplication app = applicationInResumeSubmitted();

        app.reject();

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.REJECTED);
    }

    @Test
    void 면접_중인_지원은_불합격으로_전이할_수_있다() {
        JobApplication app = applicationInInterview();

        app.reject();

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.REJECTED);
    }

    @Test
    void 서류_제출_상태에서_바로_합격으로_전이할_수_없다() {
        JobApplication app = applicationInResumeSubmitted();

        assertErrorCode(() -> app.accept(), ErrorCode.INVALID_STATUS_TRANSITION);
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.RESUME_SUBMITTED);
    }

    @Test
    void 이미_합격한_지원은_다시_전이할_수_없다() {
        JobApplication app = applicationInInterview();
        app.accept();

        assertErrorCode(() -> app.reject(), ErrorCode.INVALID_STATUS_TRANSITION);
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.ACCEPTED);
    }

    @Test
    void 지원한_본인은_소유자로_확인된다() {
        assertThat(applicationInResumeSubmitted().isOwnedBy(OWNER_ID)).isTrue();
    }

    @Test
    void 다른_사용자는_소유자로_확인되지_않는다() {
        assertThat(applicationInResumeSubmitted().isOwnedBy(OTHER_USER_ID)).isFalse();
    }

    @Test
    void 소유자는_소유권_검증을_통과한다() {
        JobApplication app = applicationInResumeSubmitted();

        assertThatCode(() -> app.validateOwner(OWNER_ID)).doesNotThrowAnyException();
    }

    @Test
    void 다른_사용자의_지원은_존재하지_않는_것으로_취급한다() {
        JobApplication app = applicationInResumeSubmitted();

        assertErrorCode(() -> app.validateOwner(OTHER_USER_ID), ErrorCode.APPLICATION_NOT_FOUND);
    }

    @Test
    void 새로_만든_지원은_미열람이고_마감일이_없다() {
        JobApplication app = applicationInResumeSubmitted();

        assertThat(app.getResumeView()).isEqualTo(ResumeView.NOT_VIEWED);
        assertThat(app.getDeadline()).isNull();
    }

    @Test
    void 등록할_때_마감일과_열람_여부를_지정할_수_있다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");

        JobApplication app = JobApplication.create(OWNER_ID, company, "백엔드 개발자", LocalDate.of(2026, 11, 1),
                JobSite.SARAMIN, LocalDate.of(2026, 11, 30), ResumeView.VIEWED);

        assertThat(app.getDeadline()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(app.getResumeView()).isEqualTo(ResumeView.VIEWED);
    }

    @Test
    void 등록할_때_열람_여부를_비울_수는_없다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");

        assertThatThrownBy(() -> JobApplication.create(OWNER_ID, company, "백엔드 개발자", LocalDate.of(2026, 11, 1),
                JobSite.SARAMIN, null, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void 열람_여부를_바꿀_수_있다() {
        JobApplication app = applicationInResumeSubmitted();

        app.changeResumeView(ResumeView.VIEWED);

        assertThat(app.getResumeView()).isEqualTo(ResumeView.VIEWED);
    }

    @Test
    void 열람_여부를_비워서_바꿀_수는_없다() {
        JobApplication app = applicationInResumeSubmitted();

        assertThatThrownBy(() -> app.changeResumeView(null)).isInstanceOf(NullPointerException.class);
        assertThat(app.getResumeView()).isEqualTo(ResumeView.NOT_VIEWED);
    }

    @Test
    void 마감일을_지정하고_다른_날짜로_바꿀_수_있다() {
        JobApplication app = applicationInResumeSubmitted();
        app.changeDeadline(LocalDate.of(2026, 11, 30));

        app.changeDeadline(LocalDate.of(2026, 12, 15));

        assertThat(app.getDeadline()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    void 마감일을_비워서_바꿀_수는_없다() {
        JobApplication app = applicationInResumeSubmitted();
        app.changeDeadline(LocalDate.of(2026, 11, 30));

        assertThatThrownBy(() -> app.changeDeadline(null)).isInstanceOf(NullPointerException.class);
        assertThat(app.getDeadline()).isEqualTo(LocalDate.of(2026, 11, 30));
    }

    @Test
    void 마감일의_한_달_뒤_당일까지는_자동_불합격되지_않는다() {
        JobApplication app = applicationWithDeadline(DEADLINE);

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2026, 11, 10, 23, 59));

        assertThat(rejected).isFalse();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.RESUME_SUBMITTED);
        assertThat(app.getAutoRejectedAt()).isNull();
    }

    @Test
    void 마감일의_한_달_뒤_다음_날부터_자동_불합격되고_시각이_기록된다() {
        JobApplication app = applicationWithDeadline(DEADLINE);
        LocalDateTime now = LocalDateTime.of(2026, 11, 11, 7, 0);

        boolean rejected = app.rejectIfExpired(now);

        assertThat(rejected).isTrue();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.REJECTED);
        assertThat(app.getAutoRejectedAt()).isEqualTo(now);
    }

    @Test
    void 마감일이_월말이면_다음_달_말일까지는_자동_불합격되지_않는다() {
        JobApplication app = applicationWithDeadline(LocalDate.of(2026, 1, 31));

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2026, 2, 28, 7, 0));

        assertThat(rejected).isFalse();
    }

    @Test
    void 마감일이_월말이면_다음_달_말일의_다음_날부터_자동_불합격된다() {
        JobApplication app = applicationWithDeadline(LocalDate.of(2026, 1, 31));

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2026, 3, 1, 7, 0));

        assertThat(rejected).isTrue();
    }

    @Test
    void 마감일이_없으면_지원일의_한_달_뒤_당일까지는_자동_불합격되지_않는다() {
        JobApplication app = applicationInResumeSubmitted();

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2026, 12, 1, 23, 59));

        assertThat(rejected).isFalse();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.RESUME_SUBMITTED);
        assertThat(app.getAutoRejectedAt()).isNull();
    }

    @Test
    void 마감일이_없으면_지원일의_한_달_뒤_다음_날부터_자동_불합격되고_시각이_기록된다() {
        JobApplication app = applicationInResumeSubmitted();
        LocalDateTime now = LocalDateTime.of(2026, 12, 2, 7, 0);

        boolean rejected = app.rejectIfExpired(now);

        assertThat(rejected).isTrue();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.REJECTED);
        assertThat(app.getAutoRejectedAt()).isEqualTo(now);
    }

    @Test
    void 지원일에서_한_달이_지나도_마감일_기준으로_기한이_남았으면_자동_불합격되지_않는다() {
        JobApplication app = applicationWithDeadline(LocalDate.of(2026, 10, 31));

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2026, 11, 15, 7, 0));

        assertThat(rejected).isFalse();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.RESUME_SUBMITTED);
    }

    @Test
    void 마감일과_지원일을_모두_모르는_지원은_자동_불합격되지_않는다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        JobApplication app = JobApplication.create(OWNER_ID, company, "백엔드 개발자", null);

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2027, 1, 1, 7, 0));

        assertThat(rejected).isFalse();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.RESUME_SUBMITTED);
    }

    @Test
    void 면접_중인_지원은_마감일이_지나도_자동_불합격되지_않는다() {
        JobApplication app = applicationWithDeadline(DEADLINE);
        app.startInterview(PASSED_AT);

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2026, 12, 1, 7, 0));

        assertThat(rejected).isFalse();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.INTERVIEW);
    }

    @Test
    void 이미_불합격한_지원은_자동_불합격_시각을_남기지_않는다() {
        JobApplication app = applicationWithDeadline(DEADLINE);
        app.reject();

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2026, 12, 1, 7, 0));

        assertThat(rejected).isFalse();
        assertThat(app.getAutoRejectedAt()).isNull();
    }

    @Test
    void 직접_불합격_처리한_지원은_자동_불합격_시각이_비어_있다() {
        JobApplication app = applicationWithDeadline(DEADLINE);

        app.reject();

        assertThat(app.getAutoRejectedAt()).isNull();
    }

    @Test
    void 자동_불합격은_서류_통과로_기록되지_않는다() {
        JobApplication app = applicationWithDeadline(DEADLINE);

        app.rejectIfExpired(LocalDateTime.of(2026, 11, 11, 7, 0));

        assertThat(app.isDocumentPassed()).isFalse();
    }

    @Test
    void 불합격한_지원에_서류_통과를_표시하면_불합격은_유지되고_통과_시점이_기록된다() {
        JobApplication app = applicationInResumeSubmitted();
        app.reject();

        app.passDocument(PASSED_AT);

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.REJECTED);
        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
    }

    @Test
    void 서류_통과를_다시_표시해도_처음_시점을_유지한다() {
        JobApplication app = applicationInResumeSubmitted();
        app.passDocument(PASSED_AT);

        app.passDocument(PASSED_AT.plusDays(3));

        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
    }

    @Test
    void 서류_통과를_표시한_지원에_면접이_잡히면_면접으로_전이하고_처음_통과_시점을_유지한다() {
        JobApplication app = applicationInResumeSubmitted();
        app.passDocument(PASSED_AT);

        app.startInterview(PASSED_AT.plusDays(3));

        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.INTERVIEW);
        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
    }

    @Test
    void 서류_통과를_표시한_지원은_마감일이_지나도_자동_불합격되지_않는다() {
        JobApplication app = applicationWithDeadline(DEADLINE);
        app.passDocument(PASSED_AT);

        boolean rejected = app.rejectIfExpired(LocalDateTime.of(2026, 12, 1, 7, 0));

        assertThat(rejected).isFalse();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.RESUME_SUBMITTED);
    }

    @Test
    void 불합격한_지원에_잘못_표시한_서류_통과는_취소할_수_있다() {
        JobApplication app = applicationInResumeSubmitted();
        app.reject();
        app.passDocument(PASSED_AT);

        app.cancelDocumentPass();

        assertThat(app.isDocumentPassed()).isFalse();
        assertThat(app.getStatus()).isEqualTo(JobApplicationStatus.REJECTED);
    }

    @Test
    void 면접_중인_지원은_서류_통과를_취소할_수_없다() {
        JobApplication app = applicationInInterview();

        assertErrorCode(() -> app.cancelDocumentPass(), ErrorCode.DOCUMENT_PASS_NOT_CANCELABLE);
        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
    }

    @Test
    void 합격한_지원은_서류_통과를_취소할_수_없다() {
        JobApplication app = applicationInInterview();
        app.accept();

        assertErrorCode(() -> app.cancelDocumentPass(), ErrorCode.DOCUMENT_PASS_NOT_CANCELABLE);
        assertThat(app.getDocumentPassedAt()).isEqualTo(PASSED_AT);
    }
}
