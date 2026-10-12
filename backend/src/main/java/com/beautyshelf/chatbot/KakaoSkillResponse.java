package com.beautyshelf.chatbot;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record KakaoSkillResponse(
    String version,
    Template template
) {

    private static final String VERSION = "2.0";

    public static KakaoSkillResponse textWithWebButton(String text, String webAppUrl, String thumbnailImageUrl) {
        return textWithBasicCard(
            text,
            "BeautyShelf",
            "웹앱에서 제품 목록과 상세 정보를 확인할 수 있어요.",
            List.of(Button.webLink("웹앱 열기", webAppUrl)),
            thumbnailImageUrl
        );
    }

    public static KakaoSkillResponse textWithBasicCard(
        String text,
        String cardTitle,
        String cardDescription,
        List<Button> buttons,
        String thumbnailImageUrl
    ) {
        return new KakaoSkillResponse(
            VERSION,
            new Template(
                List.of(
                    Output.simpleText(text),
                    Output.basicCard(new BasicCard(
                        cardTitle,
                        cardDescription,
                        new Thumbnail(thumbnailImageUrl),
                        buttons
                    ))
                ),
                null
            )
        );
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Template(
        List<Output> outputs,
        List<QuickReply> quickReplies
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Output(
        SimpleText simpleText,
        BasicCard basicCard
    ) {
        static Output simpleText(String text) {
            return new Output(new SimpleText(text), null);
        }

        static Output basicCard(BasicCard basicCard) {
            return new Output(null, basicCard);
        }
    }

    public record SimpleText(String text) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record BasicCard(
        String title,
        String description,
        Thumbnail thumbnail,
        List<Button> buttons
    ) {
    }

    public record Thumbnail(String imageUrl) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Button(
        String action,
        String label,
        String webLinkUrl,
        String messageText
    ) {
        public static Button webLink(String label, String webLinkUrl) {
            return new Button("webLink", label, webLinkUrl, null);
        }

        public static Button message(String label, String messageText) {
            return new Button("message", label, null, messageText);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record QuickReply(
        String action,
        String label,
        String messageText
    ) {
    }
}
