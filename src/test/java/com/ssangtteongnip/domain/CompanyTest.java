package com.ssangtteongnip.domain;

import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.company.CompanyCatalogEntry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyTest {

    @Test
    void create_회사를_생성한다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");

        assertThat(company.getName()).isEqualTo("카카오");
        assertThat(company.getIndustry()).isEqualTo("IT");
        assertThat(company.getWebsite()).isEqualTo("https://kakao.com");
    }

    @Test
    void update_회사_정보를_수정한다() {
        Company company = Company.create("카카오", "IT", "https://kakao.com");
        company.reviseInfo("카카오뱅크", "핀테크", "https://kakaobank.com");

        assertThat(company.getName()).isEqualTo("카카오뱅크");
        assertThat(company.getIndustry()).isEqualTo("핀테크");
        assertThat(company.getWebsite()).isEqualTo("https://kakaobank.com");
    }

    @Test
    void 업종을_바꾸면_앞뒤_공백을_떼고_저장한다() {
        Company company = Company.create("카카오", "정보 제공업", null);

        company.changeIndustry("  메신저 '카카오톡' 운영 ");

        assertThat(company.getIndustry()).isEqualTo("메신저 '카카오톡' 운영");
    }

    @Test
    void 빈_업종으로_바꾸면_업종을_지운다() {
        Company company = Company.create("카카오", "정보 제공업", null);

        company.changeIndustry("   ");

        assertThat(company.getIndustry()).isNull();
    }

    @Test
    void 업종이_비어_있으면_카탈로그_업종을_채운다() {
        Company company = Company.create("카카오", " ", null);

        company.fillBlankIndustry(CompanyCatalogEntry.create("카카오", "정보 제공업", 10, true));

        assertThat(company.getIndustry()).isEqualTo("정보 제공업");
    }

    @Test
    void 직접_적은_업종은_카탈로그_업종으로_바꾸지_않는다() {
        Company company = Company.create("카카오", "메신저 서비스", null);

        company.fillBlankIndustry(CompanyCatalogEntry.create("카카오", "정보 제공업", 10, true));

        assertThat(company.getIndustry()).isEqualTo("메신저 서비스");
    }
}
