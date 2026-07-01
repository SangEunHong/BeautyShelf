package com.beautyshelf.chatbot;

import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chatbot/kakao")
public class KakaoChatbotController {

    private final KakaoChatbotService kakaoChatbotService;

    public KakaoChatbotController(KakaoChatbotService kakaoChatbotService) {
        this.kakaoChatbotService = kakaoChatbotService;
    }

    @PostMapping("/connection-code")
    public ApiResponse<ChatbotConnectionCodeResponse> issueConnectionCode(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(kakaoChatbotService.issueConnectionCode(principal.userId()));
    }

    @PostMapping("/skill")
    public KakaoSkillResponse skill(@RequestBody KakaoSkillRequest request) {
        return kakaoChatbotService.handleSkill(request);
    }

    @PostMapping("/disconnect")
    public ApiResponse<Void> disconnect(@AuthenticationPrincipal AuthenticatedUser principal) {
        kakaoChatbotService.disconnect(principal.userId());
        return ApiResponse.ok(null);
    }

    @GetMapping("/channel-url")
    public ApiResponse<KakaoChannelUrlResponse> channelUrl() {
        return ApiResponse.ok(kakaoChatbotService.getChannelUrl());
    }
}
