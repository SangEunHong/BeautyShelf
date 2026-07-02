package com.beautyshelf.chatbot;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KakaoSkillRequest(
    Intent intent,
    UserRequest userRequest
) {

    public String utterance() {
        return userRequest == null ? "" : nullToBlank(userRequest.utterance());
    }

    public String intentName() {
        return intent == null ? "" : nullToBlank(intent.name());
    }

    public String botUserKey() {
        if (userRequest == null || userRequest.user() == null) {
            return null;
        }
        if (hasText(userRequest.user().id())) {
            return userRequest.user().id();
        }
        if (userRequest.user().properties() == null) {
            return null;
        }
        return userRequest.user().properties().get("botUserKey");
    }

    private static String nullToBlank(String value) {
        return value == null ? "" : value;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Intent(String id, String name) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UserRequest(
        String timezone,
        Map<String, String> params,
        Block block,
        String utterance,
        KakaoUser user
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Block(String id, String name) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record KakaoUser(
        String id,
        String type,
        Map<String, String> properties
    ) {
    }
}
