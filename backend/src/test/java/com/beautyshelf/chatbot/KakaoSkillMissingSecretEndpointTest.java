package com.beautyshelf.chatbot;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
@TestPropertySource(properties = "app.kakao.chatbot.skill-secret=")
class KakaoSkillMissingSecretEndpointTest {

    @Autowired private MockMvc mockMvc;
    @MockBean private KakaoChatbotService chatbotService;
    @MockBean private JwtTokenProvider jwtTokenProvider;
    @MockBean private CustomUserDetailsService customUserDetailsService;

    @Test
    void missingConfiguredSecretFailsClosedEvenWhenHeaderIsPresent() throws Exception {
        mockMvc.perform(post("/api/chatbot/kakao/skill")
                .header(KakaoSkillAuthenticationInterceptor.HEADER_NAME, "test-only-secret-with-at-least-32-characters")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());

        verifyNoInteractions(chatbotService);
    }
}
