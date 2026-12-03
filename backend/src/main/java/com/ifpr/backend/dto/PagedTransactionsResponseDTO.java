package com.ifpr.backend.dto;

import java.util.List;

public record PagedTransactionsResponseDTO(
        List<TransactionResponseDTO> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last
) {
}
