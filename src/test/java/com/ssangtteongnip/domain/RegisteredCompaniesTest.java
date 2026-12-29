package com.ssangtteongnip.domain;

import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.company.CompanyCatalogEntry;
import com.ssangtteongnip.domain.company.RegisteredCompanies;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RegisteredCompaniesTest {

    private Company company(Long id, String name) {
        Company company = Company.create(name, null, null);
        ReflectionTestUtils.setField(company, "id", id);
        return company;
    }

    private final RegisteredCompanies registered =
            new RegisteredCompanies(List.of(company(1L, "(주)메인라인")));

    @ParameterizedTest
    @ValueSource(strings = {"메인라인", "주식회사 메인라인", "㈜ 메인 라인"})
    void 표기만_다른_이름은_등록된_회사로_본다(String name) {
        assertThat(registered.contains(name)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"메인라인ジャパン", "메인&라인", "메인라인."})
    void 기호나_다른_문자가_더_있으면_다른_회사다(String name) {
        assertThat(registered.contains(name)).isFalse();
    }

    @Test
    void 이름이_다르면_등록되지_않은_회사다() {
        assertThat(registered.contains("메인라인소프트")).isFalse();
    }

    @Test
    void 카탈로그_회사에_표기가_다른_등록_회사의_id를_붙인다() {
        CompanyCatalogEntry entry = CompanyCatalogEntry.create("메인라인", null, 10, true);

        assertThat(registered.findCompanyId(entry)).isEqualTo(1L);
    }

    @Test
    void 카탈로그_후보에_없는_등록_회사를_검색어로_찾는다() {
        assertThat(registered.findUnlisted("메인", List.of()))
                .extracting(Company::getName).containsExactly("(주)메인라인");
    }

    @Test
    void 카탈로그_후보에_이미_있는_등록_회사는_따로_찾지_않는다() {
        CompanyCatalogEntry entry = CompanyCatalogEntry.create("메인라인", null, 10, true);

        assertThat(registered.findUnlisted("메인", List.of(entry))).isEmpty();
    }
}
