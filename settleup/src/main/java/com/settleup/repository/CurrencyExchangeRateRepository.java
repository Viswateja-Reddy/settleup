package com.settleup.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.settleup.entity.CurrencyExchangeRate;

public interface CurrencyExchangeRateRepository extends JpaRepository<CurrencyExchangeRate, Long> {

    Optional<CurrencyExchangeRate> findByFromCurrencyAndToCurrency(
            String fromCurrency, String toCurrency);
}
