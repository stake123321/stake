package com.example.demo;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@Service
public class TelegramService {

    private static final Logger log = LoggerFactory.getLogger(TelegramService.class);
    private static final int MAX_MESSAGE_LENGTH = 4096;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String botToken;
    private final String chatId;

    public TelegramService(
            ObjectMapper objectMapper,
            @Value("${telegram.bot.token}") String botToken,
            @Value("${telegram.bot.chat-id}") String chatId) {
        this.objectMapper = objectMapper;
        this.botToken = botToken == null ? "" : botToken.trim();
        this.chatId = chatId == null ? "" : chatId.trim();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        if (this.botToken.isBlank() || this.chatId.isBlank()) {
            String missing = this.botToken.isBlank() && this.chatId.isBlank()
                    ? "TELEGRAM_BOT_TOKEN and TELEGRAM_BOT_CHAT_ID"
                    : this.botToken.isBlank() ? "TELEGRAM_BOT_TOKEN" : "TELEGRAM_BOT_CHAT_ID";
            throw new IllegalStateException(
                    "Telegram notifications are required, but missing: " + missing);
        }
        log.info("Telegram notifications ENABLED for chat ID {}", this.chatId);
    }

    public void sendMessage(String message) {
        if (botToken.isBlank() || chatId.isBlank()) {
            throw new IllegalStateException(
                    "Telegram bot token or chat ID is not configured");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Telegram message payload must not be blank");
        }

        URI endpoint = URI.create("https://api.telegram.org/bot" + botToken + "/sendMessage");

        for (int offset = 0; offset < message.length(); ) {
            int end = Math.min(offset + MAX_MESSAGE_LENGTH, message.length());
            if (end < message.length() && Character.isHighSurrogate(message.charAt(end - 1))) {
                end--;
            }
            String chunk = message.substring(offset, end);
            offset = end;

            try {
                String body = objectMapper.writeValueAsString(Map.of(
                        "chat_id", chatId,
                        "text", chunk
                ));

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(endpoint)
                        .timeout(Duration.ofSeconds(15))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    String err = "Telegram API returned status " + response.statusCode()
                            + " for chat " + chatId + ": " + response.body();
                    log.error(err);
                    throw new IllegalStateException(err);
                }
                log.info("Telegram notification sent to chat {} (status {})", chatId, response.statusCode());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Interrupted while sending message to Telegram", e);
                throw new IllegalStateException("Interrupted while sending message to Telegram", e);
            } catch (IllegalStateException e) {
                throw e;
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "" : e.getMessage().replace(botToken, "***");
                log.error("Failed to send message to Telegram ({}: {})",
                        e.getClass().getSimpleName(), msg);
                throw new IllegalStateException(
                        "Failed to send message to Telegram (" + e.getClass().getSimpleName() + ": " + msg + ")");
            }
        }
    }
}
