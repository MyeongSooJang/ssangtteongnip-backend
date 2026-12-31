package com.ssangtteongnip.domain.jobapplication;

import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.global.exception.BusinessException;
import com.ssangtteongnip.global.exception.ErrorCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

@Entity
@Table(name = "applications",
        uniqueConstraints = @UniqueConstraint(name = JobApplication.UNIQUE_POSTING_CONSTRAINT,
                columnNames = {"user_id", "posting_key"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JobApplication {

    public static final String UNIQUE_POSTING_CONSTRAINT = "uk_applications_posting";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(nullable = false)
    private String position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private JobApplicationStatus status;

    private LocalDate appliedDate;

    // 기존 지원 건은 사이트를 몰라 null일 수 있다.
    @Enumerated(EnumType.STRING)
    private JobSite jobSite;

    // 공고를 읽은 사이트와 그 사이트의 공고 번호(SARAMIN:123). 같은 공고를 두 번 등록하지 못하게 막는다.
    // jobSite는 나중에 바꿀 수 있어 따로 남긴다. 직접 입력한 지원 건은 null이다.
    @Column(updatable = false)
    private String postingKey;

    // 공고 마감일. 모르면 null이고, null이면 지원일을 자동 불합격의 기준일로 쓴다.
    private LocalDate deadline;

    // 기존 지원 건은 컬럼이 추가될 때 NOT_VIEWED로 채워진다.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(255) not null default 'NOT_VIEWED'")
    private ResumeView resumeView;

    // 마감일(없으면 지원일) + 1달이 지나 자동으로 불합격이 된 시점. 직접 불합격 처리했거나 불합격이 아니면 null이다.
    private LocalDateTime autoRejectedAt;

    // 서류 통과(면접 일정·면접 기록이 처음 등록됐거나 사용자가 직접 표시한) 시점.
    // 이후 불합격이 되어도 유지되며, 서류 탈락이면 null이다.
    private LocalDateTime documentPassedAt;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public static JobApplication create(Long userId, Company company, String position, LocalDate appliedDate) {
        return create(userId, company, position, appliedDate, null);
    }

    public static JobApplication create(Long userId, Company company, String position, LocalDate appliedDate,
                                        JobSite jobSite) {
        return create(userId, company, position, appliedDate, jobSite, null, ResumeView.NOT_VIEWED);
    }

    public static JobApplication create(Long userId, Company company, String position, LocalDate appliedDate,
                                        JobSite jobSite, LocalDate deadline, ResumeView resumeView) {
        JobApplication application = new JobApplication();
        application.jobSite = jobSite;
        application.userId = userId;
        application.company = company;
        application.position = position;
        application.status = JobApplicationStatus.RESUME_SUBMITTED;
        application.appliedDate = appliedDate;
        application.deadline = deadline;
        application.resumeView = Objects.requireNonNull(resumeView);
        return application;
    }

    // 구직 사이트의 공고에서 읽은 값으로 만든다.
    public static JobApplication createFromPosting(Long userId, Company company, String position, LocalDate appliedDate,
                                                   JobSite jobSite, String postingId, LocalDate deadline,
                                                   ResumeView resumeView) {
        JobApplication application = create(userId, company, position, appliedDate, jobSite, deadline,
                resumeView);
        application.postingKey = toPostingKey(jobSite, postingId);
        return application;
    }

    public static String toPostingKey(JobSite jobSite, String postingId) {
        return jobSite.name() + ":" + Objects.requireNonNull(postingId);
    }

    public boolean isFromPosting(AppliedPosting posting) {
        return isLinked(posting.toPostingKey());
    }

    public boolean isLinked(String postingKey) {
        return postingKey.equals(this.postingKey);
    }

    // 직접 입력한 이 지원 건이 구직 사이트의 지원 내역과 같은 지원인지 판단한다.
    public boolean isSameApplication(AppliedPosting posting) {
        return canLinkPosting(posting) && hasSameCompany(posting) && isAppliedOnSameDate(posting);
    }

    // 같은 지원일 수 있지만 확실하지 않은 경우다. 지원일을 다르게 적었거나 회사 이름의 표기가 다를 때 해당한다.
    public boolean isSimilarApplication(AppliedPosting posting) {
        if (!canLinkPosting(posting)) {
            return false;
        }
        return company.hasSimilarName(posting.companyName())
                || (isAppliedOnSameDate(posting) && hasSamePosition(posting));
    }

    public boolean hasSameCompany(AppliedPosting posting) {
        return company.hasSameName(posting.companyName());
    }

    // 지원일을 모르면 가장 먼 것으로 본다.
    public long countDaysApart(AppliedPosting posting) {
        return appliedDate == null
                ? Long.MAX_VALUE
                : Math.abs(ChronoUnit.DAYS.between(appliedDate, posting.appliedDate()));
    }

    private boolean isAppliedOnSameDate(AppliedPosting posting) {
        return posting.appliedDate().equals(appliedDate);
    }

    public boolean hasSamePosition(AppliedPosting posting) {
        return position.equals(posting.position());
    }

    private boolean canLinkPosting(AppliedPosting posting) {
        return postingKey == null && (jobSite == null || jobSite == posting.jobSite());
    }

    public boolean isOwnedBy(Long userId) {
        return Objects.equals(this.userId, userId);
    }

    public void validateOwner(Long userId) {
        if (!isOwnedBy(userId)) {
            throw new BusinessException(ErrorCode.APPLICATION_NOT_FOUND);
        }
    }

    public void changeJobSite(JobSite jobSite) {
        this.jobSite = Objects.requireNonNull(jobSite);
    }

    public void changeDeadline(LocalDate deadline) {
        this.deadline = Objects.requireNonNull(deadline);
    }

    public void changeResumeView(ResumeView resumeView) {
        this.resumeView = Objects.requireNonNull(resumeView);
    }

    public boolean isDocumentPassed() {
        return documentPassedAt != null;
    }

    // 면접 일정이나 면접 기록이 등록됐을 때 호출한다. 서류 제출 상태일 때만 면접으로 전이하며 서류 통과 시점을 한 번만 기록한다.
    public void startInterview(LocalDateTime now) {
        if (this.status.canChangeStatus(JobApplicationStatus.INTERVIEW)) {
            this.status = JobApplicationStatus.INTERVIEW;
            passDocument(now);
        }
    }

    // 서류 통과를 기록한다. 상태는 바꾸지 않으므로 이미 불합격한 지원에도 쓸 수 있다. 이미 통과했으면 처음 시점을 유지한다.
    public void passDocument(LocalDateTime now) {
        if (!isDocumentPassed()) {
            this.documentPassedAt = now;
        }
    }

    // 잘못 표시한 서류 통과를 지운다. 면접 중이거나 합격한 지원은 서류를 통과한 것이 분명해 지울 수 없다.
    public void cancelDocumentPass() {
        if (status.isAfterDocumentPass()) {
            throw new BusinessException(ErrorCode.DOCUMENT_PASS_NOT_CANCELABLE);
        }
        this.documentPassedAt = null;
    }

    // 최종 합격. 면접 중인 지원만 합격할 수 있다.
    public void accept() {
        validateStatusChange(JobApplicationStatus.ACCEPTED);
        this.status = JobApplicationStatus.ACCEPTED;
    }

    // 불합격. 서류 탈락(서류 제출 상태)과 면접 후 불합격(면접 상태) 모두 가능하다.
    public void reject() {
        validateStatusChange(JobApplicationStatus.REJECTED);
        this.status = JobApplicationStatus.REJECTED;
    }

    // 서류 통과 기록 없이 서류 제출 상태로 마감일(없으면 지원일)의 한 달 뒤 날짜가 지난 지원을 자동 불합격으로 바꾼다.
    // 바꿨으면 true, 대상이 아니면 아무것도 바꾸지 않고 false를 돌려준다.
    public boolean rejectIfExpired(LocalDateTime now) {
        if (!isExpired(now.toLocalDate())) {
            return false;
        }
        reject();
        this.autoRejectedAt = now;
        return true;
    }

    private boolean isExpired(LocalDate today) {
        LocalDate waitingStartDate = deadline != null ? deadline : appliedDate;
        return status == JobApplicationStatus.RESUME_SUBMITTED
                && !isDocumentPassed()
                && waitingStartDate != null
                && today.isAfter(waitingStartDate.plusMonths(1));
    }

    private void validateStatusChange(JobApplicationStatus next) {
        if (!this.status.canChangeStatus(next)) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION);
        }
    }

    @PrePersist
    private void recordCreation() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    private void recordModification() {
        this.updatedAt = LocalDateTime.now();
    }
}
