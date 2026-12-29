package com.ssangtteongnip.infrastructure;

import com.ssangtteongnip.domain.company.CompanyCatalogEntry;
import com.ssangtteongnip.infrastructure.persistence.CompanyCatalogJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CompanyCatalogRepositoryTest {

    @Autowired CompanyCatalogJpaRepository catalogRepository;

    private void save(String name, int employeeCount, boolean itRelated) {
        catalogRepository.saveAndFlush(CompanyCatalogEntry.create(name, null, employeeCount, itRelated));
    }

    private void saveSameKeywordCompanies(String keyword, int count) {
        for (int i = 0; i < count; i++) {
            save(keyword + i, 1, true);
        }
    }

    private List<String> search(String keyword) {
        return catalogRepository.findClosestTenMatches(CompanyCatalogEntry.normalizeSearchText(keyword))
                .stream().map(CompanyCatalogEntry::getName).toList();
    }

    @Test
    void 정확_일치가_접두어_일치보다_접두어_일치가_부분_일치보다_먼저_나온다() {
        save("대한카카오", 1000, true);
        save("카카오뱅크", 100, true);
        save("카카오", 1, false);

        assertThat(search("카카오")).containsExactly("카카오", "카카오뱅크", "대한카카오");
    }

    @Test
    void 같은_순위에서는_직원이_적어도_IT_회사가_먼저_나온다() {
        save("카카오식품", 1000, false);
        save("카카오랩", 5, true);

        assertThat(search("카카오")).containsExactly("카카오랩", "카카오식품");
    }

    @Test
    void 같은_순위의_IT_회사는_직원이_많은_순이다() {
        save("카카오랩", 5, true);
        save("카카오페이", 500, true);

        assertThat(search("카카오")).containsExactly("카카오페이", "카카오랩");
    }

    @Test
    void 후보는_최대_10건까지만_반환한다() {
        saveSameKeywordCompanies("카카오", 12);

        assertThat(search("카카오")).hasSize(10);
    }

    @Test
    void 검색용_이름이_같은_회사를_찾는다() {
        save("카카오", 1, true);

        assertThat(catalogRepository.findBySearchName("카카오")).map(CompanyCatalogEntry::getName).contains("카카오");
    }
}
