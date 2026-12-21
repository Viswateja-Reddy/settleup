package com.settleup.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.settleup.dto.ApiResponse;
import com.settleup.service.CurrencyService;
import com.settleup.service.CurrencyService.ExchangeRateResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/currencies")
public class CurrencyController {

    public record RateRequest(
            @NotBlank @Size(min = 3, max = 3) String fromCurrency,
            @NotBlank @Size(min = 3, max = 3) String toCurrency,
            @NotNull @DecimalMin("0.000001") BigDecimal rate
    ) {
    }

    private final CurrencyService currencyService;

    public CurrencyController(CurrencyService currencyService) {
        this.currencyService = currencyService;
    }

    @GetMapping("/rates")
    public ResponseEntity<ApiResponse<List<ExchangeRateResponse>>> getRates() {
        return ResponseEntity.ok(
                new ApiResponse<>(true, "Exchange rates fetched successfully", currencyService.getAllRates(), Instant.now())
        );
    }

    @PutMapping("/rates")
    public ResponseEntity<ApiResponse<ExchangeRateResponse>> upsertRate(
            @Valid @RequestBody RateRequest request) {
        ExchangeRateResponse rate = currencyService.upsertRate(
                request.fromCurrency(), request.toCurrency(), request.rate()
        );
        return ResponseEntity.ok(
                new ApiResponse<>(true, "Exchange rate saved successfully", rate, Instant.now())
        );
    }
}
