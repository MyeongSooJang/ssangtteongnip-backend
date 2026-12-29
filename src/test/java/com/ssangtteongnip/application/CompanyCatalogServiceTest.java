package com.ssangtteongnip.application;

import com.ssangtteongnip.application.service.CompanyCatalogService;
import com.ssangtteongnip.application.service.dto.CompanyCandidateResponse;
import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.company.CompanyCatalogEntry;
import com.ssangtteongnip.domain.company.CompanyCatalogRepository;
import com.ssangtteongnip.domain.company.CompanyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CompanyCatalogServiceTest {

    @Mock CompanyCatalogRepository catalogRepository;
    @Mock CompanyRepository companyRepository;
    @InjectMocks CompanyCatalogService service;

    private Company registeredCompany(Long id, String name) {
        Company company = Company.create(name, null, null);
        ReflectionTestUtils.setField(company, "id", id);
        return company;
    }

    private CompanyCatalogEntry entry(String name) {
        return CompanyCatalogEntry.create(name, null, 10, true);
    }

    @Test
    void 이미_등록된_회사는_회사_id와_함께_후보로_반환한다() {
        given(catalogRepository.findClosestTenMatches("카카오"))
                .willReturn(List.of(entry("카카오"), entry("카카오뱅크")));
        given(companyRepository.findAll()).willReturn(List.of(registeredCompany(7L, "(주)카카오")));

        List<CompanyCandidateResponse> candidates = service.findCandidates("카카오");

        assertThat(candidates).containsExactly(
                new CompanyCandidateResponse("카카오", 7L),
                new CompanyCandidateResponse("카카오뱅크", null));
    }

    @Test
    void 같은_순위에서는_카탈로그에_없는_등록_회사를_먼저_보여주고_10건까지만_반환한다() {
        List<CompanyCatalogEntry> tenMatches = IntStream.range(0, 10).mapToObj(i -> entry("카카오" + i)).toList();
        given(catalogRepository.findClosestTenMatches("카카오")).willReturn(tenMatches);
        given(companyRepository.findAll()).willReturn(List.of(registeredCompany(7L, "카카오랩")));

        List<CompanyCandidateResponse> candidates = service.findCandidates("카카오");

        assertThat(candidates).hasSize(10).first()
                .isEqualTo(new CompanyCandidateResponse("카카오랩", 7L));
    }

    @Test
    void 부분_일치하는_등록_회사는_정확_일치하는_카탈로그_회사보다_뒤에_온다() {
        given(catalogRepository.findClosestTenMatches("카카오")).willReturn(List.of(entry("카카오")));
        given(companyRepository.findAll()).willReturn(List.of(registeredCompany(7L, "대한카카오")));

        List<CompanyCandidateResponse> candidates = service.findCandidates("카카오");

        assertThat(candidates).extracting(CompanyCandidateResponse::name).containsExactly("카카오", "대한카카오");
    }

    @Test
    void 지울_것만_있는_검색어는_조회하지_않고_빈_목록을_반환한다() {
        List<CompanyCandidateResponse> candidates = service.findCandidates(" % ");

        assertThat(candidates).isEmpty();
        verifyNoInteractions(catalogRepository, companyRepository);
    }
}
