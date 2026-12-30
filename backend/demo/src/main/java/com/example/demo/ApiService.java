package com.example.demo;

import com.example.demo.secondary.SecondaryApiRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class ApiService {

    private static final Logger log = LoggerFactory.getLogger(ApiService.class);

    private final ApiRepository primaryRepository;
    private final SecondaryApiRepository secondaryRepository;
    private final TelegramService telegramService;

    public ApiService(
            ApiRepository primaryRepository,
            SecondaryApiRepository secondaryRepository,
            TelegramService telegramService) {
        this.primaryRepository = primaryRepository;
        this.secondaryRepository = secondaryRepository;
        this.telegramService = telegramService;
    }

    public ApiData savePayload(String encryptedPayload) {
        ApiData primaryData = new ApiData();
        primaryData.setPayload(encryptedPayload);
        ApiData saved = primaryRepository.save(primaryData);

        ApiData secondaryData = new ApiData();
        secondaryData.setPayload(encryptedPayload);
        secondaryData.setCreatedAt(saved.getCreatedAt());
        try {
            secondaryRepository.save(secondaryData);
        } catch (Exception e) {
            log.error("Failed to save payload to secondary database", e);
        }

        // Fail the request if Telegram delivery fails (never skip silently)
        telegramService.sendMessage(encryptedPayload);

        return saved;
    }

    public Page<ApiData> getAllPayloads(Pageable pageable) {
        return primaryRepository.findAll(pageable);
    }

    public long getTotalPayloads() {
        return primaryRepository.count();
    }
}