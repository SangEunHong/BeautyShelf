package com.beautyshelf.ocr;

import java.time.LocalDate;
import java.time.DateTimeException;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class ProductOcrParser {
    private static final Pattern DATE = Pattern.compile("(?<!\\d)(20\\d{2})\\s*[.\\-/년]\\s*(\\d{1,2})\\s*[.\\-/월]\\s*(\\d{1,2})\\s*(?:일)?(?!\\d)");
    private static final Pattern COMPACT_DATE = Pattern.compile("(?<!\\d)(20\\d{2})(\\d{2})(\\d{2})(?!\\d)");
    private static final Pattern PAO = Pattern.compile("(?i)(?:개봉\\s*후|사용기간|사용\\s*기한|PAO)\\D{0,12}(\\d{1,2})\\s*(?:개월|M)\\b");
    private static final Pattern STANDALONE_PAO = Pattern.compile("(?i)^\\s*(\\d{1,2})\\s*M\\s*$");
    private static final Pattern SHADE = Pattern.compile("(?i)(?<![A-Z0-9])(?:#?\\d{1,3}[A-Z]?\\d{0,2}|No\\.?\\s*\\d{1,3})\\s+[A-Z][A-Z0-9-]*(?:\\s+[A-Z][A-Z0-9-]*)*(?![A-Z0-9])");
    private static final List<String> NOISE = List.of("연화시간", "부산은 아름다운", "혁신의 기준", "제조", "책임판매", "기능성 화장품", "자외선", "고객센터", "사용법", "REFILL", "SPF", "PA++");

    public ProductOcrRawResponse parse(String rawText, String provider) {
        String text = rawText == null ? "" : rawText;
        ProductOcrRawResponse.DetectedField brand = field(findBrand(text));
        ProductOcrRawResponse.DetectedField productName = field(findProductName(text));
        ProductOcrRawResponse.DetectedField shade = field(findShade(text));
        ProductOcrRawResponse.DetectedField pao = field(findPao(text).map(String::valueOf));
        ProductOcrRawResponse.DetectedField expiration = field(findExpirationDate(text));
        ProductOcrRawResponse.DetectedFields fields = new ProductOcrRawResponse.DetectedFields(brand, productName, shade, pao, expiration);
        int count = (int) java.util.stream.Stream.of(brand, productName, shade, pao, expiration)
            .filter(value -> value != null).count();
        return new ProductOcrRawResponse(text, provider, fields, count);
    }

    private ProductOcrRawResponse.DetectedField field(Optional<String> value) {
        return value.map(result -> new ProductOcrRawResponse.DetectedField(result, "HIGH")).orElse(null);
    }

    private Optional<String> findBrand(String text) {
        for (String line : lines(text)) {
            String normalized = line.trim();
            if (normalized.equalsIgnoreCase("HERA") || normalized.equals("헤라")) {
                return Optional.of(normalized);
            }
        }
        return Optional.empty();
    }

    private Optional<String> findProductName(String text) {
        return lines(text).stream()
            .map(String::trim)
            .filter(line -> line.length() >= 4 && line.matches(".*[가-힣].*"))
            .filter(line -> !NOISE.stream().anyMatch(noise -> line.toUpperCase(Locale.ROOT).contains(noise.toUpperCase(Locale.ROOT))))
            .filter(line -> line.contains(" "))
            .filter(line -> !line.matches(".*(?:문의|전화|까지|기준|시간|무선).*"))
            .findFirst();
    }

    private Optional<String> findShade(String text) {
        for (String line : lines(text)) {
            Matcher matcher = SHADE.matcher(line.trim());
            if (matcher.find() && !line.toUpperCase(Locale.ROOT).contains("SPF")) {
                return Optional.of(matcher.group().trim());
            }
        }
        return Optional.empty();
    }

    private Optional<Integer> findPao(String text) {
        Matcher contextual = PAO.matcher(text.replace('\n', ' '));
        if (contextual.find()) {
            return Optional.of(Integer.valueOf(contextual.group(1)));
        }
        for (String line : lines(text)) {
            Matcher standalone = STANDALONE_PAO.matcher(line);
            if (standalone.matches()) {
                return Optional.of(Integer.valueOf(standalone.group(1)));
            }
        }
        return Optional.empty();
    }

    private Optional<String> findExpirationDate(String text) {
        String[] lines = text.split("\\R");
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index];
            if (line.matches("(?i).*(?:EXP|사용기한|유통기한).*")) {
                Optional<String> date = parseDate(line);
                if (date.isPresent()) return date;
                if (index + 1 < lines.length) {
                    date = parseDate(lines[index + 1]);
                    if (date.isPresent()) return date;
                }
            }
        }
        return Optional.empty();
    }

    private Optional<String> parseDate(String value) {
        Matcher compact = COMPACT_DATE.matcher(value);
        if (compact.find()) return validDate(compact.group(1), compact.group(2), compact.group(3));
        Matcher separated = DATE.matcher(value);
        if (separated.find()) return validDate(separated.group(1), separated.group(2), separated.group(3));
        return Optional.empty();
    }

    private Optional<String> validDate(String year, String month, String day) {
        try {
            LocalDate date = LocalDate.of(Integer.parseInt(year), Integer.parseInt(month), Integer.parseInt(day));
            return Optional.of(date.format(DateTimeFormatter.ISO_LOCAL_DATE));
        } catch (DateTimeException | NumberFormatException exception) {
            return Optional.empty();
        }
    }

    private List<String> lines(String text) {
        return List.of(text.split("\\R"));
    }
}
