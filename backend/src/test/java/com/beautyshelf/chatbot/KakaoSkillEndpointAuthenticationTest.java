package com.beautyshelf.chatbot;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.security.CustomUserDetailsService;
import com.beautyshelf.security.JwtAccessDeniedHandler;
import com.beautyshelf.security.JwtAuthenticationEntryPoint;
import com.beautyshelf.security.JwtAuthenticationFilter;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = KakaoChatbotController.class)
@Import({KakaoSkillWebMvcConfig.class, KakaoSkillAuthenticationInterceptor.class,
    SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class})
@TestPropertySource(properties = "app.kakao.chatbot.skill-secret=test-only-secret-with-at-least-32-characters")
class KakaoSkillEndpointAuthenticationTest {

    private static final String SKILL_PATH = "/api/chatbot/kakao/skill";
    private static final String VALID_SECRET = "test-only-secret-with-at-least-32-characters";

    @Autowired private MockMvc mockMvc;
    @MockBean private KakaoChatbotService chatbotService;
    @MockBean private JwtTokenProvider jwtTokenProvider;
    @MockBean private CustomUserDetailsService customUserDetailsService;

    @Test
    void missingHeaderRejectsKnownBotUserKeyBeforeServiceCall() throws Exception {
        mockMvc.perform(post(SKILL_PATH).contentType(MediaType.APPLICATION_JSON)
                .content(payload("내 제품 목록")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("INVALID_CHATBOT_REQUEST"));

        verifyNoInteractions(chatbotService);
    }

    @Test
    void wrongOrBlankHeaderRejectsWithoutServiceCall() throws Exception {
        for (String supplied : new String[] {"wrong-value", ""}) {
            mockMvc.perform(post(SKILL_PATH).header(KakaoSkillAuthenticationInterceptor.HEADER_NAME, supplied)
                    .contentType(MediaType.APPLICATION_JSON).content(payload("내 제품 목록")))
                .andExpect(status().isForbidden());
        }

        verifyNoInteractions(chatbotService);
    }

    @Test
    void invalidHeaderRejectsBeforeMalformedBodyIsParsed() throws Exception {
        mockMvc.perform(post(SKILL_PATH).header(KakaoSkillAuthenticationInterceptor.HEADER_NAME, "wrong-value")
                .contentType(MediaType.APPLICATION_JSON).content("{bad-json"))
            .andExpect(status().isForbidden());

        verifyNoInteractions(chatbotService);
    }

    @Test
    void validHeaderPreservesKakaoSkillResponse() throws Exception {
        when(chatbotService.handleSkill(any(KakaoSkillRequest.class)))
            .thenReturn(KakaoSkillResponse.textWithWebButton(
                "제품 목록", "https://example.test", "https://example.test/fallback.png"
            ));

        mockMvc.perform(post(SKILL_PATH).header(KakaoSkillAuthenticationInterceptor.HEADER_NAME, VALID_SECRET)
                .contentType(MediaType.APPLICATION_JSON).content(payload("내 제품 목록")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value("2.0"))
            .andExpect(jsonPath("$.template.outputs[0].simpleText.text").value("제품 목록"))
            .andExpect(jsonPath("$.template.outputs[1].basicCard.thumbnail.imageUrl")
                .value("https://example.test/fallback.png"));

        verify(chatbotService).handleSkill(any(KakaoSkillRequest.class));
    }

    @Test
    void validHeaderStillUsesExistingMalformedPayloadPolicy() throws Exception {
        mockMvc.perform(post(SKILL_PATH).header(KakaoSkillAuthenticationInterceptor.HEADER_NAME, VALID_SECRET)
                .contentType(MediaType.APPLICATION_JSON).content("{bad-json"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(chatbotService);
    }

    @Test
    void unauthenticatedStateChangingCommandsCannotReachService() throws Exception {
        for (String utterance : new String[] {"간편등록 토너", "연결 해제", "연결 ABC123"}) {
            mockMvc.perform(post(SKILL_PATH).contentType(MediaType.APPLICATION_JSON).content(payload(utterance)))
                .andExpect(status().isForbidden());
        }

        verifyNoInteractions(chatbotService);
    }

    private String payload(String utterance) {
        return """
            {"intent":{"name":"테스트"},"userRequest":{"utterance":"%s",
            "user":{"id":"known-bot-user","type":"botUserKey"}}}
            """.formatted(utterance);
    }
}
