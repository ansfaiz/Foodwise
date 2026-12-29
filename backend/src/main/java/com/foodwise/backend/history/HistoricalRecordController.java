package com.foodwise.backend.history;

import com.foodwise.backend.common.tenant.TenantContextService;
import com.foodwise.backend.exception.CoreApiException;
import com.foodwise.backend.exception.CoreErrorCodes;
import com.foodwise.backend.history.dto.HistoricalRecordDto;
import com.foodwise.backend.history.dto.HistoricalRecordPageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/historical-records")
@RequiredArgsConstructor
public class HistoricalRecordController {

    private final HistoricalConsumptionRecordRepository hcrRepository;
    private final TenantContextService tenantContextService;

    @GetMapping
    public ResponseEntity<HistoricalRecordPageResponse> listRecords(
            @RequestParam(defaultValue = "false") boolean mlEligibleOnly,
            @RequestParam(defaultValue = "false") boolean requirePredictionLineage,
            @RequestParam(required = false) Long dishId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        if (page < 0 || size < 1 || size > 500) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                    "page must be >= 0 and size must be between 1 and 500.");
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new CoreApiException(HttpStatus.BAD_REQUEST, CoreErrorCodes.VALIDATION_FAILED,
                    "fromDate must not be after toDate.");
        }
        Long orgId = tenantContextService.requireCurrentTenant().organizationId();
        Page<HistoricalConsumptionRecord> result = hcrRepository.searchRecords(
                orgId,
                mlEligibleOnly,
                requirePredictionLineage,
                dishId,
                fromDate,
                toDate,
                PageRequest.of(page, size)
        );

        return ResponseEntity.ok(new HistoricalRecordPageResponse(
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getContent().stream().map(HistoricalRecordDto::from).toList()
        ));
    }
}
