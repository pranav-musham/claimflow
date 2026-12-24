package com.claimflow.common.web;

import org.springframework.data.domain.Page;

import java.util.List;

// our own stable API shape instead of serializing Spring's internal Page class
public record PageResponse<T>(List<T> content, int page, int size,
                              long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}