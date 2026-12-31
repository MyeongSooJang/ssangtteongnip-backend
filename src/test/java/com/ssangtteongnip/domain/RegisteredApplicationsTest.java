package com.ssangtteongnip.domain;

import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.jobapplication.AppliedPosting;
import com.ssangtteongnip.domain.jobapplication.JobApplication;
import com.ssangtteongnip.domain.jobapplication.JobSite;
import com.ssangtteongnip.domain.jobapplication.PostingMatch;
import com.ssangtteongnip.domain.jobapplication.PostingMatchType;
import com.ssangtteongnip.domain.jobapplication.RegisteredApplications;
import com.ssangtteongnip.domain.jobapplication.ResumeView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RegisteredApplicationsTest {

    private static final LocalDate APPLIED_DATE = LocalDate.of(2026, 10, 2);

    private JobApplication manual(String companyName, String position, LocalDate appliedDate, JobSite jobSite) {
        return JobApplication.create(1L, Company.create(companyName, null, null), position, appliedDate, jobSite);
    }

    private JobApplication manual(String companyName) {
        return manual(companyName, "백엔드", APPLIED_DATE, JobSite.SARAMIN);
    }

    private AppliedPosting posting(String companyName, String position, LocalDate appliedDate, String postingId) {
        return new AppliedPosting(companyName, position, appliedDate, JobSite.SARAMIN, postingId);
    }

    private PostingMatch match(JobApplication application, AppliedPosting posting) {
        return new RegisteredApplications(List.of(application)).matchPostings(List.of(posting)).getFirst();
    }

    @Test
    void 같은_공고_번호로_등록한_지원이_있으면_등록된_것으로_본다() {
        JobApplication application = JobApplication.createFromPosting(1L, Company.create("카카오", null, null), "백엔드",
                APPLIED_DATE, JobSite.SARAMIN, "100", null, ResumeView.NOT_VIEWED);

        PostingMatch match = match(application, posting("다른 이름", "다른 직무", APPLIED_DATE.plusDays(3), "100"));

        assertThat(match.type()).isEqualTo(PostingMatchType.REGISTERED);
        assertThat(match.application()).isSameAs(application);
    }

    @Test
    void 회사와_지원일이_같으면_직무_표기가_달라도_연결할_수_있다() {
        JobApplication application = manual("카카오");

        PostingMatch match = match(application, posting("(주)카카오", "서버 개발자 채용", APPLIED_DATE, "100"));

        assertThat(match.type()).isEqualTo(PostingMatchType.LINKABLE);
        assertThat(match.application()).isSameAs(application);
    }

    @ParameterizedTest
    @CsvSource({
            "카카오, 카카오, 서버, 2026-10-03",
            "楽天, 楽天, 서버, 2026-10-03",
            "버터소프트(Buttersoft), 버터소프트, 서버, 2026-10-02",
            "오픈서베이, 오픈서, 서버, 2026-10-02",
            "아크로퓨처, 아크로퓨쳐, 백엔드, 2026-10-02"
    })
    void 지원일이나_회사_표기가_다르면_사용자가_확인해야_한다(String registeredName, String postingName, String position,
                                               LocalDate appliedDate) {
        PostingMatch match = match(manual(registeredName), posting(postingName, position, appliedDate, "100"));

        assertThat(match.type()).isEqualTo(PostingMatchType.REVIEW);
    }

    @Test
    void 비슷한_지원이_없으면_새_지원이다() {
        PostingMatch match = match(manual("네이버"), posting("카카오", "서버", APPLIED_DATE, "100"));

        assertThat(match.type()).isEqualTo(PostingMatchType.NEW);
        assertThat(match.application()).isNull();
    }

    @Test
    void 다른_사이트에서_지원한_기록에는_연결하지_않는다() {
        JobApplication application = manual("카카오", "백엔드", APPLIED_DATE, JobSite.WANTED);

        assertThat(match(application, posting("카카오", "백엔드", APPLIED_DATE, "100")).type())
                .isEqualTo(PostingMatchType.NEW);
    }

    @Test
    void 이미_다른_공고가_연결된_지원에는_연결하지_않는다() {
        JobApplication application = JobApplication.createFromPosting(1L, Company.create("카카오", null, null), "백엔드",
                APPLIED_DATE, JobSite.SARAMIN, "100", null, ResumeView.NOT_VIEWED);

        assertThat(match(application, posting("카카오", "백엔드", APPLIED_DATE, "200")).type())
                .isEqualTo(PostingMatchType.NEW);
    }

    @Test
    void 지원_건_하나는_공고_하나에만_연결한다() {
        RegisteredApplications registered = new RegisteredApplications(List.of(manual("카카오")));

        List<PostingMatch> matches = registered.matchPostings(List.of(
                posting("카카오", "백엔드", APPLIED_DATE, "100"), posting("카카오", "프론트엔드", APPLIED_DATE, "200")));

        assertThat(matches).extracting(PostingMatch::type)
                .containsExactly(PostingMatchType.LINKABLE, PostingMatchType.NEW);
    }

    @Test
    void 재지원_기록은_순서와_상관없이_지원일이_같은_공고에_연결한다() {
        JobApplication first = manual("카카오", "백엔드", APPLIED_DATE.minusMonths(1), JobSite.SARAMIN);
        JobApplication second = manual("카카오", "백엔드", APPLIED_DATE, JobSite.SARAMIN);
        RegisteredApplications registered = new RegisteredApplications(List.of(first, second));

        List<PostingMatch> matches = registered.matchPostings(List.of(
                posting("카카오", "백엔드", APPLIED_DATE.plusDays(9), "300"),
                posting("카카오", "백엔드", APPLIED_DATE, "200"),
                posting("카카오", "백엔드", APPLIED_DATE.minusMonths(1), "100")));

        assertThat(matches).extracting(PostingMatch::type)
                .containsExactly(PostingMatchType.NEW, PostingMatchType.LINKABLE, PostingMatchType.LINKABLE);
        assertThat(matches.get(1).application()).isSameAs(second);
        assertThat(matches.get(2).application()).isSameAs(first);
    }

    @Test
    void 직무가_다른_공고가_먼저_와도_직무가_같은_공고에_연결한다() {
        RegisteredApplications registered = new RegisteredApplications(List.of(manual("카카오")));

        List<PostingMatch> matches = registered.matchPostings(List.of(
                posting("카카오", "프론트엔드", APPLIED_DATE, "200"), posting("카카오", "백엔드", APPLIED_DATE, "100")));

        assertThat(matches).extracting(PostingMatch::type)
                .containsExactly(PostingMatchType.NEW, PostingMatchType.LINKABLE);
    }

    @Test
    void 같은_공고가_두_번_있어도_지원_건_하나에만_연결한다() {
        RegisteredApplications registered = new RegisteredApplications(List.of(
                manual("카카오"), manual("카카오", "백엔드", APPLIED_DATE.minusMonths(1), JobSite.SARAMIN)));

        List<PostingMatch> matches = registered.matchPostings(List.of(
                posting("카카오", "백엔드", APPLIED_DATE, "100"),
                posting("카카오", "백엔드", APPLIED_DATE.minusMonths(1), "100")));

        assertThat(matches.get(1).application()).isSameAs(matches.get(0).application());
    }

    @Test
    void 확인할_기록은_회사_이름이_같고_지원일이_가까운_것을_고른다() {
        JobApplication similarName = manual("카카오뱅크", "서버", APPLIED_DATE, JobSite.SARAMIN);
        JobApplication farDate = manual("카카오", "서버", APPLIED_DATE.minusMonths(2), JobSite.SARAMIN);
        JobApplication closeDate = manual("카카오", "서버", APPLIED_DATE.minusDays(1), JobSite.SARAMIN);
        RegisteredApplications registered = new RegisteredApplications(List.of(similarName, farDate, closeDate));

        PostingMatch match = registered.matchPostings(List.of(posting("카카오", "백엔드", APPLIED_DATE, "100"))).getFirst();

        assertThat(match.type()).isEqualTo(PostingMatchType.REVIEW);
        assertThat(match.application()).isSameAs(closeDate);
    }

    @Test
    void 같은_날_같은_회사에_여러_번_지원했으면_직무가_같은_지원에_연결한다() {
        JobApplication frontend = manual("카카오", "프론트엔드", APPLIED_DATE, JobSite.SARAMIN);
        JobApplication backend = manual("카카오", "백엔드", APPLIED_DATE, JobSite.SARAMIN);
        RegisteredApplications registered = new RegisteredApplications(List.of(frontend, backend));

        List<PostingMatch> matches = registered.matchPostings(List.of(posting("카카오", "백엔드", APPLIED_DATE, "100")));

        assertThat(matches.getFirst().application()).isSameAs(backend);
    }
}
