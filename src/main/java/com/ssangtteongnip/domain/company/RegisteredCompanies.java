package com.ssangtteongnip.domain.company;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 이미 등록된 회사 모음. 법인 형태·공백·기호·대소문자만 다른 이름은 같은 회사로 본다.
public class RegisteredCompanies {

    private final Map<String, Company> companyByKey = new LinkedHashMap<>();

    public RegisteredCompanies(List<Company> companies) {
        for (Company company : companies) {
            companyByKey.putIfAbsent(keyOf(company.getName()), company);
        }
    }

    public boolean contains(String name) {
        return companyByKey.containsKey(keyOf(name));
    }

    // 등록된 회사면 회사 id를, 아직 등록되지 않았으면 null을 반환한다.
    public Long findCompanyId(CompanyCatalogEntry entry) {
        Company company = companyByKey.get(entry.getSearchName());
        return company == null ? null : company.getId();
    }

    // 이름에 검색어가 들어 있지만 카탈로그 후보에는 없는 등록 회사를 반환한다.
    public List<Company> findUnlisted(String searchText, List<CompanyCatalogEntry> matches) {
        List<String> listedKeys = matches.stream().map(CompanyCatalogEntry::getSearchName).toList();
        return companyByKey.entrySet().stream()
                .filter(registered -> registered.getKey().contains(searchText))
                .filter(registered -> !listedKeys.contains(registered.getKey()))
                .map(Map.Entry::getValue)
                .toList();
    }

    private static String keyOf(String name) {
        String key = CompanyCatalogEntry.normalizeSearchText(name);
        return key == null ? name : key;
    }
}
