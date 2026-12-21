package com.settleup.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.entity.CurrencyExchangeRate;
import com.settleup.repository.CurrencyExchangeRateRepository;

@Service
public class CurrencyService {

    public static final String BASE_CURRENCY = "INR";

    public record ExchangeRateRequest(String fromCurrency, String toCurrency, BigDecimal rate) {
    }

    public record ExchangeRateResponse(
            Long id, String fromCurrency, String toCurrency, BigDecimal rate, Instant updatedAt) {
    }

    public record ConversionResult(
            String currency,
            BigDecimal originalAmount,
            BigDecimal exchangeRate,
            BigDecimal convertedAmountInBase
    ) {
    }

    private final CurrencyExchangeRateRepository rateRepository;

    public CurrencyService(CurrencyExchangeRateRepository rateRepository) {
        this.rateRepository = rateRepository;
    }

    public String validateCurrencyCode(String rawCurrency) {
        if (rawCurrency == null || rawCurrency.isBlank()) {
            return BASE_CURRENCY;
        }
        String code = rawCurrency.trim().toUpperCase(Locale.ROOT);
        try {
            Currency.getInstance(code);
            return code;
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unsupported or invalid ISO 4217 currency code: " + rawCurrency
            );
        }
    }

    public int getFractionDigits(String currencyCode) {
        int digits = Currency.getInstance(currencyCode).getDefaultFractionDigits();
        return Math.max(digits, 0);
    }

    @Transactional
    public ExchangeRateResponse upsertRate(String fromRaw, String toRaw, BigDecimal rate) {
        String from = validateCurrencyCode(fromRaw);
        String to = validateCurrencyCode(toRaw);
        if (from.equals(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and target currencies must differ");
        }
        if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Exchange rate must be greater than zero");
        }

        BigDecimal normalizedRate = rate.setScale(6, RoundingMode.HALF_UP);
        CurrencyExchangeRate entity = rateRepository.findByFromCurrencyAndToCurrency(from, to)
                .map(existing -> {
                    existing.setRate(normalizedRate);
                    return existing;
                })
                .orElseGet(() -> new CurrencyExchangeRate(from, to, normalizedRate));

        CurrencyExchangeRate saved = rateRepository.save(entity);
        return new ExchangeRateResponse(
                saved.getId(), saved.getFromCurrency(), saved.getToCurrency(), saved.getRate(), saved.getUpdatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<ExchangeRateResponse> getAllRates() {
        return rateRepository.findAll().stream()
                .map(r -> new ExchangeRateResponse(
                        r.getId(), r.getFromCurrency(), r.getToCurrency(), r.getRate(), r.getUpdatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public ConversionResult convertToBase(
            BigDecimal originalAmount,
            String rawCurrency,
            BigDecimal explicitRate) {

        String currency = validateCurrencyCode(rawCurrency);
        if (originalAmount == null || originalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
        }

        int fractionDigits = getFractionDigits(currency);
        if (originalAmount.stripTrailingZeros().scale() > fractionDigits) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Amount for " + currency + " cannot have more than " + fractionDigits + " decimal places"
            );
        }

        if (BASE_CURRENCY.equals(currency)) {
            BigDecimal normalized = originalAmount.setScale(2, RoundingMode.UNNECESSARY);
            return new ConversionResult(BASE_CURRENCY, normalized, BigDecimal.ONE.setScale(6), normalized);
        }

        BigDecimal rate = explicitRate;
        if (rate == null) {
            rate = rateRepository.findByFromCurrencyAndToCurrency(currency, BASE_CURRENCY)
                    .map(CurrencyExchangeRate::getRate)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Exchange rate not found for " + currency + " -> " + BASE_CURRENCY
                    ));
        } else if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Exchange rate must be greater than zero");
        }

        BigDecimal normalizedRate = rate.setScale(6, RoundingMode.HALF_UP);
        BigDecimal converted = originalAmount.multiply(normalizedRate).setScale(2, RoundingMode.HALF_UP);

        return new ConversionResult(
                currency,
                originalAmount.setScale(fractionDigits, RoundingMode.UNNECESSARY),
                normalizedRate,
                converted
        );
    }
}
