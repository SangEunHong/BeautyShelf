package com.beautyshelf.ocr;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductOcrParserTest {
    private final ProductOcrParser parser = new ProductOcrParser();

    @Test
    void parsesHeraFixtureConservatively() {
        ProductOcrRawResponse response = parser.parse("""
            LMK058 EXP
            20281108
            The
            연화시간 무선
            부산은 아름다운
            혁신의 기준입니다
            HERA
            BLACK SU
            FOUNDATION
            헤라
            블랙 쿠션 파운데이션
            SPF 34/PA++
            17N1 IVORY
            [REFILL]
            자외선 차단 기능성 화장품
            제조 및 책임판매:
            (주)아모레퍼시픽
            """, "GOOGLE_VISION");

        assertThat(response.detectedFields().brand().value()).isEqualTo("HERA");
        assertThat(response.detectedFields().productName().value()).isEqualTo("블랙 쿠션 파운데이션");
        assertThat(response.detectedFields().shadeName().value()).isEqualTo("17N1 IVORY");
        assertThat(response.detectedFields().expirationDate().value()).isEqualTo("2028-11-08");
        assertThat(response.detectedFields().periodAfterOpeningMonths()).isNull();
        assertThat(response.detectedCount()).isEqualTo(4);
    }

    @Test
    void parsesSupportedExpirationFormatsAndRejectsInvalidDates() {
        assertThat(parser.parse("EXP 2028.03.15", "GOOGLE_VISION").detectedFields().expirationDate().value()).isEqualTo("2028-03-15");
        assertThat(parser.parse("사용기한 2028년 11월 8일까지", "GOOGLE_VISION").detectedFields().expirationDate().value()).isEqualTo("2028-11-08");
        assertThat(parser.parse("유통기한\n2028/11/08", "GOOGLE_VISION").detectedFields().expirationDate().value()).isEqualTo("2028-11-08");
        assertThat(parser.parse("EXP 2028-02-31", "GOOGLE_VISION").detectedFields().expirationDate()).isNull();
        assertThat(parser.parse("20281108", "GOOGLE_VISION").detectedFields().expirationDate()).isNull();
    }

    @Test
    void parsesPaoAndShadeOnlyWithConservativeContexts() {
        ProductOcrRawResponse response = parser.parse("PAO 12M\n21N IVORY", "GOOGLE_VISION");
        assertThat(response.detectedFields().periodAfterOpeningMonths().value()).isEqualTo("12");
        assertThat(response.detectedFields().shadeName().value()).isEqualTo("21N IVORY");
    }

    @Test
    void doesNotTreatManufacturerPhoneOrNoiseAsProductFields() {
        ProductOcrRawResponse response = parser.parse("제조 및 책임판매: (주)아모레퍼시픽\n고객센터 080-1234-5678\n연화시간 무선", "GOOGLE_VISION");
        assertThat(response.detectedFields().brand()).isNull();
        assertThat(response.detectedFields().productName()).isNull();
        assertThat(response.detectedCount()).isZero();
    }

    @Test
    void returnsNullFieldsForEmptyText() {
        ProductOcrRawResponse response = parser.parse("", "GOOGLE_VISION");
        assertThat(response.detectedFields().brand()).isNull();
        assertThat(response.detectedFields().productName()).isNull();
        assertThat(response.detectedCount()).isZero();
    }
}
