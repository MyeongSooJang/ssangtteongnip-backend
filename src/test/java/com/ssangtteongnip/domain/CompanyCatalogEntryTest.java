package com.ssangtteongnip.domain;

import com.ssangtteongnip.domain.company.CompanyCatalogEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyCatalogEntryTest {

    @ParameterizedTest
    @ValueSource(strings = {"(주)카카오", "㈜카카오", "주식회사 카카오", "카카오 ", "카 카 오"})
    void 법인_형태와_공백은_검색용_이름에서_제거된다(String name) {
        assertThat(CompanyCatalogEntry.create(name, null, 1, false).getSearchName()).isEqualTo("카카오");
    }

    @Test
    void 검색어의_와일드카드_문자는_제거된다() {
        assertThat(CompanyCatalogEntry.normalizeSearchText("카%카_오")).isEqualTo("카카오");
    }

    @Test
    void 지울_것만_있는_검색어는_빈_값이_된다() {
        assertThat(CompanyCatalogEntry.normalizeSearchText("(주) %")).isNull();
    }

    @Test
    void 전각_문자는_반각_소문자로_맞춘다() {
        assertThat(CompanyCatalogEntry.normalizeSearchText("ＡＢＣ코리아")).isEqualTo("abc코리아");
    }
}
