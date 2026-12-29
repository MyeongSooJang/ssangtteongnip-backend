package com.ssangtteongnip.domain.company;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

// 회사 이름 자동완성을 위한 국민연금 가입 사업장 목록의 한 줄이다. 사용자가 등록한 회사(Company)와는 별개다.
// 행은 앱이 만들지 않고 scripts/build_company_directory.py가 만든 SQL로 적재한다.
@Entity
@Table(name = "company_directory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CompanyCatalogEntry {

    public static final int NO_MATCH = 3;

    private static final Pattern CORPORATE_FORM = Pattern.compile("\\(주\\)|㈜|주식회사");
    private static final Pattern NON_SEARCHABLE = Pattern.compile("[^0-9a-z가-힣]");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String searchName;

    private String industry;

    @Column(nullable = false)
    private int employeeCount;

    @Column(nullable = false)
    private boolean itRelated;

    public static CompanyCatalogEntry create(String name, String industry, int employeeCount, boolean itRelated) {
        CompanyCatalogEntry entry = new CompanyCatalogEntry();
        entry.name = name;
        entry.searchName = normalizeSearchText(name);
        entry.industry = industry;
        entry.employeeCount = employeeCount;
        entry.itRelated = itRelated;
        return entry;
    }

    // 전각 문자를 반각으로 맞추고 법인 형태, 공백, 기호를 지운 뒤 소문자로 바꾼다. 사용자가 입력한 검색어도 같은 규칙으로 맞춘다.
    // 지원하지 않는 문자(%, _ 포함)가 지워지므로 LIKE 검색어에 그대로 쓸 수 있다. 남는 글자가 없으면 null이다.
    // 적재 스크립트(scripts/build_company_directory.py)도 같은 규칙으로 search_name을 만든다.
    public static String normalizeSearchText(String text) {
        if (text == null) {
            return null;
        }
        String compatible = Normalizer.normalize(text, Normalizer.Form.NFKC);
        String withoutForm = CORPORATE_FORM.matcher(compatible.toLowerCase(Locale.ROOT)).replaceAll("");
        String normalized = NON_SEARCHABLE.matcher(withoutForm).replaceAll("");
        return normalized.isEmpty() ? null : normalized;
    }

    // 이름이 검색어와 가까운 정도다. 정확 일치 0, 접두어 일치 1, 부분 일치 2, 일치하지 않으면 NO_MATCH다.
    public static int rankMatch(String searchText, String name) {
        String target = normalizeSearchText(name);
        if (target == null || !target.contains(searchText)) {
            return NO_MATCH;
        }
        if (target.equals(searchText)) {
            return 0;
        }
        return target.startsWith(searchText) ? 1 : 2;
    }
}
