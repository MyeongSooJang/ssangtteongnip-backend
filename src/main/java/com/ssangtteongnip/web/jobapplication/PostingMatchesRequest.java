package com.ssangtteongnip.web.jobapplication;

import com.ssangtteongnip.application.service.request.AppliedPostingRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PostingMatchesRequest(
        @NotEmpty @Size(max = 1000) List<@NotNull @Valid AppliedPostingRequest> postings
) {}
