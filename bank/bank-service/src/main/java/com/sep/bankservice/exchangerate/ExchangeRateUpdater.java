package com.sep.bankservice.exchangerate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Downloads the official middle exchange rates of the National Bank of Serbia (kurs.resenje.org, no API key) and
 * saves them in exchange_rate, at startup and once a day. If the API is not available the last saved rates stay
 * in use (ExchangeRateService takes the latest rate up to today).
 */
@Slf4j
@Component
public class ExchangeRateUpdater {

    /** One currency from the API: RSD for "parity" units (1, or 100 for e.g. JPY and HUF). */
    record ApiRate(String code, LocalDate date, int parity,
                   @JsonProperty("exchange_middle") BigDecimal exchangeMiddle) {
    }

    record ApiResponse(List<ApiRate> rates) {
    }

    private final ExchangeRateRepository rates;
    // public internet API: the JDK trust store, not the one that trusts only our CA
    private final RestClient restClient = RestClient.create();

    @Value("${bank.exchange-rate-url}")
    private String url;

    public ExchangeRateUpdater(ExchangeRateRepository rates) {
        this.rates = rates;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        update();
    }

    // NBS publishes the rates in the morning, the API takes them at 8:00
    @Scheduled(cron = "0 30 8 * * *", zone = "Europe/Belgrade")
    public void update() {
        ApiResponse response;
        try {
            response = restClient.get().uri(url).retrieve().body(ApiResponse.class);
        } catch (RestClientException e) {
            log.warn("Exchange rates not downloaded, the last saved rates are used: {}", e.getMessage());
            return;
        }
        if (response == null || response.rates() == null) {
            log.warn("Exchange rate API returned no rates");
            return;
        }
        int saved = 0;
        for (ApiRate r : response.rates()) {
            if (r.code() == null || r.date() == null || r.exchangeMiddle() == null || r.parity() <= 0) {
                continue;
            }
            ExchangeRate rate = new ExchangeRate();
            rate.setId(new ExchangeRateId(r.code(), r.date()));
            rate.setRate(r.exchangeMiddle().divide(BigDecimal.valueOf(r.parity()), 6, RoundingMode.HALF_UP));
            // save() updates the row if the rate for this currency and day already exists
            rates.save(rate);
            saved++;
        }
        log.info("Exchange rates updated: {} currencies", saved);
    }
}
