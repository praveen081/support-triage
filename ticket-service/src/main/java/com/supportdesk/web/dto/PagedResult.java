package com.supportdesk.web.dto;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

public record PagedResult<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

    public static <E, T> PagedResult<T> from(Page<E> page, Function<E, T> mapper) {
        return new PagedResult<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
