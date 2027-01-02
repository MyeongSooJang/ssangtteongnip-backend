package com.ssangtteongnip.web.company;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 빈 문자열은 업종을 지운다는 뜻이다.
public record CompanyIndustryRequest(
        @NotNull(message = "업종을 입력해주세요.")
        @Size(max = 255, message = "업종은 255자까지 입력할 수 있습니다.")
        String industry
) {}
