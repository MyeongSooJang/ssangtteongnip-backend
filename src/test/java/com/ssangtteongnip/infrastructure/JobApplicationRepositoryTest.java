package com.ssangtteongnip.infrastructure;

import com.ssangtteongnip.domain.jobapplication.JobApplication;
import com.ssangtteongnip.domain.jobapplication.JobApplicationRepository;
import com.ssangtteongnip.domain.jobapplication.JobApplicationStatus;
import com.ssangtteongnip.domain.jobapplication.JobSite;
import com.ssangtteongnip.domain.jobapplication.ResumeView;
import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.company.CompanyRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class JobApplicationRepositoryTest {

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final LocalDate DEADLINE = LocalDate.of(2026, 10, 10);

    @Autowired CompanyRepository companyRepository;
    @Autowired JobApplicationRepository jobApplicationRepository;
    @Autowired EntityManager em;

    private Company company;

    @BeforeEach
    void setUp() {
        company = companyRepository.save(Company.create("카카오", "IT", "https://kakao.com"));
    }

    private JobApplication save(String position, LocalDate deadline) {
        return save(USER_ID, position, deadline, ResumeView.NOT_VIEWED);
    }

    private JobApplication save(Long userId, String position, LocalDate deadline, ResumeView resumeView) {
        return jobApplicationRepository.save(JobApplication.create(userId, company, position,
                LocalDate.of(2026, 10, 1), JobSite.SARAMIN, deadline, resumeView));
    }

    @Test
    void 저장하면_생성_시각과_수정_시각이_같은_값으로_기록된다() {
        JobApplication saved = save("백엔드 개발자", DEADLINE);
        em.flush();

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isEqualTo(saved.getCreatedAt());
    }

    @Test
    void 수정하면_수정_시각만_다시_기록된다() {
        JobApplication saved = save("백엔드 개발자", DEADLINE);
        em.flush();
        LocalDateTime createdAt = saved.getCreatedAt();
        LocalDateTime longAgo = LocalDateTime.of(2000, 1, 1, 0, 0);
        ReflectionTestUtils.setField(saved, "updatedAt", longAgo);

        saved.changeJobSite(JobSite.WANTED);
        em.flush();

        assertThat(saved.getUpdatedAt()).isAfter(longAgo);
        assertThat(saved.getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    void 서류_제출_상태이고_마감일이_있는_지원만_조회한다() {
        save("대기 중", DEADLINE);
        save(OTHER_USER_ID, "다른 사용자의 대기 중", DEADLINE, ResumeView.NOT_VIEWED);
        save("마감일 없음", null);
        JobApplication interview = save("면접 중", DEADLINE);
        interview.startInterview(LocalDateTime.of(2026, 10, 20, 10, 0));
        JobApplication rejected = save("불합격", DEADLINE);
        rejected.reject();
        em.flush();
        em.clear();

        List<JobApplication> found = jobApplicationRepository.findPendingWithDeadline();

        assertThat(found).extracting(JobApplication::getPosition).containsExactlyInAnyOrder("대기 중", "다른 사용자의 대기 중");
    }

    @Test
    void 상태를_주면_그_상태의_지원만_조회한다() {
        save("서류 제출", DEADLINE);
        save(OTHER_USER_ID, "다른 사용자의 서류 제출", DEADLINE, ResumeView.NOT_VIEWED);
        JobApplication interview = save("면접 중", DEADLINE);
        interview.startInterview(LocalDateTime.of(2026, 10, 20, 10, 0));
        em.flush();
        em.clear();

        List<JobApplication> found = jobApplicationRepository.findFilteredByStatus(USER_ID, JobApplicationStatus.INTERVIEW);

        assertThat(found).extracting(JobApplication::getPosition).containsExactly("면접 중");
    }

    @Test
    void 상태를_주지_않으면_상태와_상관없이_본인의_지원을_모두_조회한다() {
        save("서류 제출", DEADLINE);
        save(OTHER_USER_ID, "다른 사용자의 서류 제출", DEADLINE, ResumeView.NOT_VIEWED);
        JobApplication interview = save("면접 중", DEADLINE);
        interview.startInterview(LocalDateTime.of(2026, 10, 20, 10, 0));
        em.flush();
        em.clear();

        List<JobApplication> found = jobApplicationRepository.findFilteredByStatus(USER_ID, null);

        assertThat(found).extracting(JobApplication::getPosition).containsExactlyInAnyOrder("서류 제출", "면접 중");
    }

    @Test
    void 열람_여부는_저장한_값으로_조회된다() {
        JobApplication saved = save(USER_ID, "백엔드 개발자", DEADLINE, ResumeView.VIEWED);
        em.flush();
        em.clear();

        JobApplication found = jobApplicationRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getResumeView()).isEqualTo(ResumeView.VIEWED);
        assertThat(found.getDeadline()).isEqualTo(DEADLINE);
    }

    private JobApplication saveFromPosting(Long userId, JobSite jobSite, String postingId) {
        return jobApplicationRepository.save(JobApplication.createFromPosting(userId, company, "백엔드 개발자",
                LocalDate.of(2026, 10, 1), jobSite, postingId, DEADLINE, ResumeView.NOT_VIEWED));
    }

    @Test
    void 같은_사용자가_같은_공고를_두_번_저장하면_공고_유니크_제약에_걸린다() {
        saveFromPosting(USER_ID, JobSite.SARAMIN, "100");

        assertThatThrownBy(() -> saveFromPosting(USER_ID, JobSite.SARAMIN, "100"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(JobApplication.UNIQUE_POSTING_CONSTRAINT.toUpperCase(Locale.ROOT));
    }

    @Test
    void 지원_사이트를_바꿔도_처음_읽은_공고는_다시_저장할_수_없다() {
        saveFromPosting(USER_ID, JobSite.SARAMIN, "100").changeJobSite(JobSite.OTHER);
        em.flush();

        assertThatThrownBy(() -> saveFromPosting(USER_ID, JobSite.SARAMIN, "100"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 사용자나_사이트가_다르면_공고_번호가_같아도_저장된다() {
        saveFromPosting(USER_ID, JobSite.SARAMIN, "100");
        saveFromPosting(OTHER_USER_ID, JobSite.SARAMIN, "100");
        saveFromPosting(USER_ID, JobSite.JOBKOREA, "100");

        assertThat(jobApplicationRepository.findFilteredByStatus(USER_ID, null))
                .extracting(JobApplication::getJobSite)
                .containsExactlyInAnyOrder(JobSite.SARAMIN, JobSite.JOBKOREA);
    }

    @Test
    void 공고를_연결하면_같은_공고를_다시_저장할_수_없다() {
        JobApplication manual = save("백엔드 개발자", DEADLINE);

        assertThat(jobApplicationRepository.linkPosting(manual.getId(), USER_ID, JobSite.SARAMIN, "SARAMIN:100")).isEqualTo(1);

        assertThatThrownBy(() -> saveFromPosting(USER_ID, JobSite.SARAMIN, "100"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 다른_요청이_먼저_공고를_연결했으면_바꾸지_않는다() {
        JobApplication manual = save("백엔드 개발자", DEADLINE);
        jobApplicationRepository.linkPosting(manual.getId(), USER_ID, JobSite.SARAMIN, "SARAMIN:100");

        assertThat(jobApplicationRepository.linkPosting(manual.getId(), USER_ID, JobSite.SARAMIN, "SARAMIN:200")).isZero();

        em.clear();
        assertThat(jobApplicationRepository.findById(manual.getId()).orElseThrow().getPostingKey())
                .isEqualTo("SARAMIN:100");
    }

    @Test
    void 다른_사용자의_지원에는_공고를_연결할_수_없다() {
        JobApplication manual = save("백엔드 개발자", DEADLINE);

        assertThat(jobApplicationRepository.linkPosting(manual.getId(), OTHER_USER_ID, JobSite.SARAMIN, "SARAMIN:100")).isZero();
    }

    @Test
    void 다른_사이트에서_지원한_기록에는_공고를_연결할_수_없다() {
        JobApplication manual = save("백엔드 개발자", DEADLINE);

        assertThat(jobApplicationRepository.linkPosting(manual.getId(), USER_ID, JobSite.WANTED, "WANTED:100")).isZero();
    }

    @Test
    void 사이트를_모르던_지원에_공고를_연결하면_사이트도_기록한다() {
        JobApplication manual = jobApplicationRepository.save(
                JobApplication.create(USER_ID, company, "백엔드 개발자", LocalDate.of(2026, 10, 1)));

        jobApplicationRepository.linkPosting(manual.getId(), USER_ID, JobSite.SARAMIN, "SARAMIN:100");

        assertThat(jobApplicationRepository.findById(manual.getId()).orElseThrow().getJobSite())
                .isEqualTo(JobSite.SARAMIN);
    }

    @Test
    void 이미_등록된_공고를_다른_지원에_연결하면_유니크_제약에_걸린다() {
        saveFromPosting(USER_ID, JobSite.SARAMIN, "100");
        JobApplication manual = save("백엔드 개발자", DEADLINE);

        assertThatThrownBy(() -> jobApplicationRepository.linkPosting(manual.getId(), USER_ID, JobSite.SARAMIN, "SARAMIN:100"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 직접_입력한_지원은_공고_번호가_없어_여러_건을_저장할_수_있다() {
        save("백엔드 개발자", DEADLINE);
        save("백엔드 개발자", DEADLINE);

        assertThat(jobApplicationRepository.findFilteredByStatus(USER_ID, null)).hasSize(2);
    }
}
