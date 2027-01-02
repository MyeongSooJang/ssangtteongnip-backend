package com.ssangtteongnip.infrastructure;

import com.ssangtteongnip.application.service.CompanyService;
import com.ssangtteongnip.application.service.JobApplicationService;
import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.company.CompanyRepository;
import com.ssangtteongnip.domain.interview.Interview;
import com.ssangtteongnip.domain.interview.InterviewRepository;
import com.ssangtteongnip.domain.jobapplication.JobApplication;
import com.ssangtteongnip.domain.jobapplication.JobApplicationRepository;
import com.ssangtteongnip.domain.review.Review;
import com.ssangtteongnip.domain.review.ReviewRepository;
import com.ssangtteongnip.domain.schedule.Schedule;
import com.ssangtteongnip.domain.schedule.ScheduleRepository;
import com.ssangtteongnip.domain.schedule.ScheduleType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 딸린 기록이 남아 있으면 외래 키가 지원 삭제를 막으므로 실제 DB 제약으로 확인한다.
@DataJpaTest
@Import(JobApplicationService.class)
class JobApplicationDeletionTest {

    private static final Long USER_ID = 1L;
    private static final LocalDateTime INTERVIEW_AT = LocalDateTime.of(2026, 11, 10, 10, 0);

    @Autowired JobApplicationService jobApplicationService;
    @Autowired CompanyRepository companyRepository;
    @Autowired JobApplicationRepository jobApplicationRepository;
    @Autowired ScheduleRepository scheduleRepository;
    @Autowired ReviewRepository reviewRepository;
    @Autowired InterviewRepository interviewRepository;
    @Autowired EntityManager em;
    @MockitoBean CompanyService companyService;
    @MockitoBean Clock clock;

    private Company company;
    private Long deletedId;
    private Long remainingId;

    @BeforeEach
    void setUp() {
        company = companyRepository.save(Company.create("카카오", "IT", "https://kakao.com"));
        deletedId = saveWithRecords();
        remainingId = saveWithRecords();
        em.flush();
        em.clear();

        jobApplicationService.delete(USER_ID, deletedId);
        em.flush();
        em.clear();
    }

    private Long saveWithRecords() {
        JobApplication application = jobApplicationRepository.save(
                JobApplication.create(USER_ID, company, "백엔드 개발자", LocalDate.of(2026, 11, 1)));
        scheduleRepository.save(Schedule.create(application, "1차 면접", INTERVIEW_AT, ScheduleType.INTERVIEW, "판교", ""));
        Review review = Review.create(application);
        review.compose("분위기가 좋았다", 4, 3, null, null, List.of("자기소개"));
        reviewRepository.save(review);
        Interview interview = Interview.create(application, 1, INTERVIEW_AT, "판교", "");
        interview.addQuestion("프로세스와 스레드의 차이", "", "");
        interviewRepository.save(interview);
        return application.getId();
    }

    @Test
    void 지원_건을_삭제하면_딸린_일정과_후기와_면접_기록도_지워진다() {
        assertThat(jobApplicationRepository.findById(deletedId)).isEmpty();
        assertThat(reviewRepository.existsByApplicationId(deletedId)).isFalse();
        assertThat(interviewRepository.findByApplicationId(deletedId)).isEmpty();
        assertThat(scheduleRepository.findInPeriod(USER_ID, null, null))
                .extracting(schedule -> schedule.getApplication().getId())
                .containsExactly(remainingId);
    }

    @Test
    void 지원_건을_삭제해도_다른_지원의_기록과_회사는_남는다() {
        assertThat(jobApplicationRepository.findById(remainingId)).isPresent();
        assertThat(reviewRepository.existsByApplicationId(remainingId)).isTrue();
        assertThat(interviewRepository.findByApplicationId(remainingId)).hasSize(1);
        assertThat(companyRepository.findById(company.getId())).isPresent();
    }
}
