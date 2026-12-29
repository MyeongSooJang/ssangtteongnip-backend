package com.ssangtteongnip.domain.company;

import java.util.List;
import java.util.Optional;

public interface CompanyCatalogRepository {
    Optional<CompanyCatalogEntry> findBySearchName(String searchName);

    // keyword는 CompanyCatalogEntry.normalizeSearchText로 정규화한 값이어야 한다.
    // 정확 일치, 접두어 일치, 부분 일치 순이고 같은 순위에서는 IT 회사, 직원이 많은 회사 순이다.
    List<CompanyCatalogEntry> findClosestTenMatches(String keyword);
}
