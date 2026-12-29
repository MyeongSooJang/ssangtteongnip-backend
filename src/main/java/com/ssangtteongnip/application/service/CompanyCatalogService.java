package com.ssangtteongnip.application.service;

import com.ssangtteongnip.application.service.dto.CompanyCandidateResponse;
import com.ssangtteongnip.domain.company.CompanyCatalogEntry;
import com.ssangtteongnip.domain.company.CompanyCatalogRepository;
import com.ssangtteongnip.domain.company.CompanyRepository;
import com.ssangtteongnip.domain.company.RegisteredCompanies;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CompanyCatalogService {

    private static final int MAX_CANDIDATES = 10;

    private final CompanyCatalogRepository catalogRepository;
    private final CompanyRepository companyRepository;

    // 카탈로그에 없는 등록 회사를 먼저, 이어서 입력한 글자와 가까운 카탈로그 회사를 준다. 등록된 회사는 companyId를 함께 준다.
    public List<CompanyCandidateResponse> findCandidates(String keyword) {
        String searchText = CompanyCatalogEntry.normalizeSearchText(keyword);
        if (searchText == null) {
            return List.of();
        }
        List<CompanyCatalogEntry> matches = catalogRepository.findClosestTenMatches(searchText);
        RegisteredCompanies registered = new RegisteredCompanies(companyRepository.findAll());
        Stream<CompanyCandidateResponse> unlisted = registered.findUnlisted(searchText, matches).stream()
                .map(CompanyCandidateResponse::convert);
        Stream<CompanyCandidateResponse> listed = matches.stream()
                .map(entry -> {
                    Long companyId = registered.findCompanyId(entry);
                    return CompanyCandidateResponse.attachCompanyId(entry, companyId);
                });
        return Stream.concat(unlisted, listed)
                .limit(MAX_CANDIDATES)
                .toList();
    }
}
