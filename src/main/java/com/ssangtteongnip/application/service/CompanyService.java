package com.ssangtteongnip.application.service;

import com.ssangtteongnip.application.service.dto.CompanyResponse;
import com.ssangtteongnip.application.service.dto.CompanyReviewResponse;
import com.ssangtteongnip.application.service.request.CompanyRequest;
import com.ssangtteongnip.domain.company.Company;
import com.ssangtteongnip.domain.company.CompanyCatalogEntry;
import com.ssangtteongnip.domain.company.CompanyCatalogRepository;
import com.ssangtteongnip.domain.company.CompanyRepository;
import com.ssangtteongnip.domain.company.RegisteredCompanies;
import com.ssangtteongnip.domain.review.CompanyReviewRating;
import com.ssangtteongnip.domain.review.CompanyReviewRatings;
import com.ssangtteongnip.domain.review.ReviewRepository;
import com.ssangtteongnip.global.exception.BusinessException;
import com.ssangtteongnip.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final ReviewRepository reviewRepository;
    private final CompanyCatalogRepository catalogRepository;

    @Transactional
    public CompanyResponse register(CompanyRequest request) {
        RegisteredCompanies registered = new RegisteredCompanies(companyRepository.findAll());
        if (registered.contains(request.name())) {
            throw new BusinessException(ErrorCode.COMPANY_ALREADY_EXISTS);
        }
        Company saved = saveWithCatalogIndustry(
                Company.create(request.name(), request.industry(), request.website()));
        return CompanyResponse.attachRating(saved, CompanyReviewRating.none(saved.getId()));
    }

    // 표기만 다른 이름까지 같은 회사로 보고 찾는다. 없으면 이름만으로 새로 등록한다.
    @Transactional
    public Company findOrRegister(String name) {
        RegisteredCompanies registered = new RegisteredCompanies(companyRepository.findAll());
        return registered.findCompany(name)
                .orElseGet(() -> saveWithCatalogIndustry(Company.create(name, null, null)));
    }

    private Company saveWithCatalogIndustry(Company company) {
        catalogRepository.findBySearchName(CompanyCatalogEntry.normalizeSearchText(company.getName()))
                .ifPresent(company::fillBlankIndustry);
        return saveUnlessNameTaken(company);
    }

    // 다른 요청이 같은 이름을 먼저 등록했다면 저장 시점에 유니크 제약 위반이 나므로 중복 오류로 바꾼다.
    private Company saveUnlessNameTaken(Company company) {
        try {
            return companyRepository.save(company);
        } catch (DataIntegrityViolationException e) {
            // companies의 유니크 제약은 이름 두 개뿐이다. 길이 초과 같은 다른 위반은 그대로 던진다.
            String cause = NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            if (cause != null && cause.toLowerCase(Locale.ROOT).contains("unique")) {
                throw new BusinessException(ErrorCode.COMPANY_ALREADY_EXISTS);
            }
            throw e;
        }
    }

    public List<CompanyResponse> findAll() {
        List<CompanyReviewRating> ratingsFromDb = reviewRepository.findRatings();
        CompanyReviewRatings reviewRatings = new CompanyReviewRatings(ratingsFromDb);
        List<Company> companies = companyRepository.findAll();

        return companies.stream()
                .map(company -> {
                    CompanyReviewRating rating = reviewRatings.findCompanyRating(company);
                    return CompanyResponse.attachRating(company, rating);
                })
                .toList();
    }

    public Company findById(Long id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));
    }

    public CompanyResponse findDetail(Long id) {
        Company company = findById(id);
        CompanyReviewRating rating = reviewRepository.findRating(id)
                .orElse(CompanyReviewRating.none(id));
        return CompanyResponse.attachRating(company, rating);
    }

    // 회사는 모든 사용자가 함께 쓰므로 바꾼 업종은 모두에게 보인다.
    @Transactional
    public CompanyResponse changeIndustry(Long id, String industry) {
        findById(id).changeIndustry(industry);
        return findDetail(id);
    }

    public List<CompanyReviewResponse> findReviews(Long id) {
        findById(id);
        return reviewRepository.findNewestRatedReviews(id).stream()
                .map(CompanyReviewResponse::convert)
                .toList();
    }
}
