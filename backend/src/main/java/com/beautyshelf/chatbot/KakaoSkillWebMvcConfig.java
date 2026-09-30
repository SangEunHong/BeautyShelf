package com.beautyshelf.chatbot;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class KakaoSkillWebMvcConfig implements WebMvcConfigurer {

    private final KakaoSkillAuthenticationInterceptor authenticationInterceptor;

    public KakaoSkillWebMvcConfig(KakaoSkillAuthenticationInterceptor authenticationInterceptor) {
        this.authenticationInterceptor = authenticationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authenticationInterceptor).addPathPatterns("/api/chatbot/kakao/skill");
    }
}
