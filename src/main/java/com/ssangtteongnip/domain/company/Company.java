package com.ssangtteongnip.domain.company;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

@Entity
@Table(name = "companies",
        uniqueConstraints = @UniqueConstraint(name = Company.UNIQUE_NAME_KEY_CONSTRAINT, columnNames = "name_key"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Company {

    public static final String UNIQUE_NAME_KEY_CONSTRAINT = "uk_companies_name_key";
    private static final Pattern CORPORATE_FORM_AND_SPACE = Pattern.compile("\\(주\\)|주식회사|\\s");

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
        this.nameKey = toNameKey(name);
        this.industry = industry;
        this.website = website;
    }

    // 업종 칸에는 업종명이나 무엇을 하는 회사인지 적는다. 비워서 보내면 지운다.
    public void changeIndustry(String industry) {
        this.industry = industry.isBlank() ? null : industry.strip();
    }

    // 같은 회사인지 판단하는 값이다. 법인 형태, 공백, 대소문자, 전각·반각 차이만 무시한다.
    // 검색용 정규화와 달리 기호와 다른 문자는 남겨서 'C&C'와 'CC'처럼 다른 회사를 구분한다.
    public static String toNameKey(String name) {
        String compatible = Normalizer.normalize(name, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        String key = CORPORATE_FORM_AND_SPACE.matcher(compatible).replaceAll("");
        return key.isEmpty() ? name : key;
    }

    public boolean hasSameName(String otherName) {
        return toNameKey(name).equals(toNameKey(otherName));
    }

    // 한쪽 이름이 다른 쪽으로 시작하면 비슷한 이름이다. '버터소프트'와 '버터소프트(Buttersoft)'가 해당한다.
    public boolean hasSimilarName(String otherName) {
        if (hasSameName(otherName)) {
            return true;
        }
        String searchName = CompanyCatalogEntry.normalizeSearchText(name);
        String otherSearchName = CompanyCatalogEntry.normalizeSearchText(otherName);
        if (searchName == null || otherSearchName == null) {
            return false;
        }
        return searchName.startsWith(otherSearchName) || otherSearchName.startsWith(searchName);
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
