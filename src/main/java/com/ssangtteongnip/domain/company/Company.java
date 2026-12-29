package com.ssangtteongnip.domain.company;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "companies",
        uniqueConstraints = @UniqueConstraint(name = Company.UNIQUE_NAME_KEY_CONSTRAINT, columnNames = "name_key"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Company {

    public static final String UNIQUE_NAME_KEY_CONSTRAINT = "uk_companies_name_key";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    // 표기만 다른 같은 이름을 동시에 등록하지 못하게 막는 값. 도입 전에 등록한 회사는 null이다.
    private String nameKey;

    private String industry;

    private String website;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public static Company create(String name, String industry, String website) {
        Company company = new Company();
        company.reviseInfo(name, industry, website);
        return company;
    }

    public void reviseInfo(String name, String industry, String website) {
        this.name = name;
        this.nameKey = CompanyCatalogEntry.normalizeSearchText(name);
        this.industry = industry;
        this.website = website;
    }

    // 업종을 적지 않았으면 카탈로그의 업종을 쓴다. 직접 적은 업종은 바꾸지 않는다.
    public void fillBlankIndustry(CompanyCatalogEntry entry) {
        if (industry == null || industry.isBlank()) {
            industry = entry.getIndustry();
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
