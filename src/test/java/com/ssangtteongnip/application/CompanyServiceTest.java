package com.ssangtteongnip.application;

import com.ssangtteongnip.application.service.CompanyService;
import com.ssangtteongnip.application.service.dto.CompanyResponse;
import com.ssangtteongnip.application.service.dto.CompanyReviewResponse;
import com.ssangtteongnip.application.service.request.CompanyRequest;
import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.company.CompanyCatalogEntry;
import com.ssangtteongnip.domain.company.CompanyCatalogRepository;
import com.ssangtteongnip.domain.company.CompanyRepository;
import com.ssangtteongnip.domain.jobapplication.JobApplication;
import com.ssangtteongnip.domain.jobapplication.JobApplicationStatus;
import com.ssangtteongnip.domain.review.ApplyRoute;
import com.ssangtteongnip.domain.review.CompanyReviewRating;
import com.ssangtteongnip.domain.review.InterviewAtmosphere;
import com.ssangtteongnip.domain.review.Review;
import com.ssangtteongnip.domain.review.ReviewRepository;
import com.ssangtteongnip.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static com.ssangtteongnip.support.ErrorCodeAssertions.assertErrorCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock CompanyRepository companyRepository;
    @Mock ReviewRepository reviewRepository;
    @Mock CompanyCatalogRepository catalogRepository;
    @InjectMocks CompanyService companyService;

    private JobApplication applicationOf(Company company) {
        return JobApplication.create(1L, company, "백엔드 개발자", LocalDate.of(2026, 10, 1));
    }

    private Review writtenReview(JobApplication application, String content, int rating) {
        Review review = Review.create(application);
        review.write(content, rating);
        return review;
    }

    @Test
    void 새로운_회사는_입력한_정보로_등록된다() {
        given(companyRepository.save(any(Company.class))).willAnswer(i -> i.getArgument(0));

        CompanyResponse registered = companyService.register(new CompanyRequest("카카오", "IT", "https://kakao.com"));

        assertThat(registered.name()).isEqualTo("카카오");
        assertThat(registered.industry()).isEqualTo("IT");
        assertThat(registered.website()).isEqualTo("https://kakao.com");
        assertThat(registered.reviewCount()).isZero();
        assertThat(registered.averageRating()).isNull();
    }

    @Test
    void 업종_없이_등록하면_카탈로그의_업종이_채워진다() {
        given(catalogRepository.findBySearchName("카카오"))
                .willReturn(Optional.of(CompanyCatalogEntry.create("카카오", "정보 제공업", 10, true)));
        given(companyRepository.save(any(Company.class))).willAnswer(i -> i.getArgument(0));

        CompanyResponse registered = companyService.register(new CompanyRequest("(주)카카오", null, null));

        assertThat(registered.industry()).isEqualTo("정보 제공업");
    }

    @Test
    void 다른_요청이_같은_이름을_먼저_저장했으면_중복_오류다() {
        given(companyRepository.save(any(Company.class))).willThrow(new DataIntegrityViolationException("Unique index violation"));

        assertErrorCode(
                () -> companyService.register(new CompanyRequest("카카오", "IT", null)),
                ErrorCode.COMPANY_ALREADY_EXISTS);
    }

    @Test
    void 중복이_아닌_제약_위반은_중복_오류로_바꾸지_않는다() {
        given(companyRepository.save(any(Company.class)))
                .willThrow(new DataIntegrityViolationException("value too long"));

        assertThatThrownBy(() -> companyService.register(new CompanyRequest("카카오", "IT", null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 표기만_다른_이름의_회사는_다시_등록할_수_없다() {
        given(companyRepository.findAll()).willReturn(List.of(Company.create("(주)카카오", null, null)));

        assertErrorCode(
                () -> companyService.register(new CompanyRequest("카카오", "IT", "https://kakao.com")),
                ErrorCode.COMPANY_ALREADY_EXISTS);
        verify(companyRepository, never()).save(any());
    }

    @Test
    void 존재하는_회사는_id로_조회할_수_있다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        given(companyRepository.findById(1L)).willReturn(Optional.of(company));

        assertThat(companyService.findById(1L)).isSameAs(company);
    }

    @Test
    void 존재하지_않는_회사는_조회할_수_없다() {
        given(companyRepository.findById(1L)).willReturn(Optional.empty());

        assertErrorCode(() -> companyService.findById(1L), ErrorCode.COMPANY_NOT_FOUND);
    }

    @Test
    void 회사_목록은_회사별_후기_수와_평균_평점을_함께_준다() {
        Company kakao = Company.create("카카오", "IT", "https://kakao.com");
        Company naver = Company.create("네이버", "IT", "https://naver.com");
        ReflectionTestUtils.setField(kakao, "id", 1L);
        ReflectionTestUtils.setField(naver, "id", 2L);
        given(companyRepository.findAll()).willReturn(List.of(kakao, naver));
        given(reviewRepository.findRatings())
                .willReturn(List.of(new CompanyReviewRating(1L, 2, 4.5)));

        List<CompanyResponse> responses = companyService.findAll();

        assertThat(responses).extracting(CompanyResponse::name, CompanyResponse::reviewCount,
                        CompanyResponse::averageRating)
                .containsExactly(
                        tuple("카카오", 2L, 4.5),
                        tuple("네이버", 0L, null));
    }

    @Test
    void 회사_상세는_후기_수와_평균_평점을_함께_준다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        given(companyRepository.findById(1L)).willReturn(Optional.of(company));
        given(reviewRepository.findRating(1L))
                .willReturn(Optional.of(new CompanyReviewRating(1L, 3, 4.0)));

        CompanyResponse response = companyService.findDetail(1L);

        assertThat(response.name()).isEqualTo("카카오");
        assertThat(response.reviewCount()).isEqualTo(3);
        assertThat(response.averageRating()).isEqualTo(4.0);
    }

    @Test
    void 후기가_없는_회사_상세는_평균_평점이_없다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        given(companyRepository.findById(1L)).willReturn(Optional.of(company));
        given(reviewRepository.findRating(1L)).willReturn(Optional.empty());

        CompanyResponse response = companyService.findDetail(1L);

        assertThat(response.reviewCount()).isZero();
        assertThat(response.averageRating()).isNull();
    }

    @Test
    void 존재하지_않는_회사의_상세는_조회할_수_없다() {
        given(companyRepository.findById(1L)).willReturn(Optional.empty());

        assertErrorCode(() -> companyService.findDetail(1L), ErrorCode.COMPANY_NOT_FOUND);
    }

    @Test
    void 업종을_바꾸면_바뀐_회사_정보를_반환한다() {
        Company company = Company.create("카카오", "정보 제공업", null);
        given(companyRepository.findById(1L)).willReturn(Optional.of(company));
        given(reviewRepository.findRating(1L)).willReturn(Optional.empty());

        CompanyResponse response = companyService.changeIndustry(1L, "메신저 운영");

        assertThat(response.industry()).isEqualTo("메신저 운영");
    }

    @Test
    void 존재하지_않는_회사의_업종은_바꿀_수_없다() {
        given(companyRepository.findById(1L)).willReturn(Optional.empty());

        assertErrorCode(() -> companyService.changeIndustry(1L, "메신저"), ErrorCode.COMPANY_NOT_FOUND);
    }

    @Test
    void 회사의_후기는_직무와_지원_결과를_담아_작성자_정보_없이_준다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        JobApplication application = applicationOf(company);
        application.startInterview(java.time.LocalDateTime.of(2026, 11, 5, 10, 0));
        application.accept();
        given(companyRepository.findById(1L)).willReturn(Optional.of(company));
        given(reviewRepository.findNewestRatedReviews(1L))
                .willReturn(List.of(writtenReview(application, "면접관이 친절했어요", 5)));

        List<CompanyReviewResponse> reviews = companyService.findReviews(1L);

        assertThat(reviews).singleElement().satisfies(review -> {
            assertThat(review.rating()).isEqualTo(5);
            assertThat(review.content()).isEqualTo("면접관이 친절했어요");
            assertThat(review.position()).isEqualTo("백엔드 개발자");
            assertThat(review.stage()).isEqualTo(JobApplicationStatus.ACCEPTED);
        });
    }

    @Test
    void 회사의_후기에는_면접_상세가_함께_담긴다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        JobApplication application = applicationOf(company);
        Review review = writtenReview(application, "면접관이 친절했어요", 5);
        review.describeInterview(4, InterviewAtmosphere.TENSE, ApplyRoute.RECRUITER, List.of("자기소개", "프로젝트 경험"));
        given(companyRepository.findById(1L)).willReturn(Optional.of(company));
        given(reviewRepository.findNewestRatedReviews(1L)).willReturn(List.of(review));

        List<CompanyReviewResponse> reviews = companyService.findReviews(1L);

        assertThat(reviews).singleElement().satisfies(response -> {
            assertThat(response.difficulty()).isEqualTo(4);
            assertThat(response.atmosphere()).isEqualTo(InterviewAtmosphere.TENSE);
            assertThat(response.route()).isEqualTo(ApplyRoute.RECRUITER);
            assertThat(response.questions()).containsExactly("자기소개", "프로젝트 경험");
        });
    }

    @Test
    void 존재하지_않는_회사의_후기는_조회할_수_없다() {
        given(companyRepository.findById(1L)).willReturn(Optional.empty());

        assertErrorCode(() -> companyService.findReviews(1L), ErrorCode.COMPANY_NOT_FOUND);
    }

    @Test
    void 표기만_다른_회사가_있으면_새로_등록하지_않고_그_회사를_쓴다() {
        Company kakao = Company.create("카카오", "IT", null);
        given(companyRepository.findAll()).willReturn(List.of(kakao));

        assertThat(companyService.findOrRegister("(주)카카오")).isSameAs(kakao);
        verify(companyRepository, never()).save(any());
    }

    @Test
    void 없는_회사는_이름과_카탈로그_업종으로_새로_등록한다() {
        given(catalogRepository.findBySearchName("카카오"))
                .willReturn(Optional.of(CompanyCatalogEntry.create("카카오", "정보 제공업", 10, true)));
        given(companyRepository.save(any(Company.class))).willAnswer(i -> i.getArgument(0));

        Company registered = companyService.findOrRegister("(주)카카오");

        assertThat(registered.getName()).isEqualTo("(주)카카오");
        assertThat(registered.getIndustry()).isEqualTo("정보 제공업");
    }
}
