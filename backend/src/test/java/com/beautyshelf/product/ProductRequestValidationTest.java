package com.beautyshelf.product;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.common.error.GlobalExceptionHandler;
import com.beautyshelf.productimage.ProductImageController;
import com.beautyshelf.productimage.ProductImageService;
import com.beautyshelf.security.AuthenticatedUser;
import com.beautyshelf.user.UserRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/** Real MVC binding + Bean Validation; services/external image requests are mocked. */
class ProductRequestValidationTest {
    private final ProductService products = mock(ProductService.class);
    private final ProductImageService images = mock(ProductImageService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        validator.afterPropertiesSet();
        var principal = new AuthenticatedUser(1L, "qa@example.com", "unused", UserRole.USER);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
        mvc = MockMvcBuilders.standaloneSetup(new ProductController(products), new ProductImageController(images))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .setValidator(validator)
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        validator.close();
    }

    @Test
    void normalCreateAndUpdateReachExistingServices() throws Exception {
        accepted(HttpMethod.POST, "/api/products", product());
        accepted(HttpMethod.PATCH, "/api/products/10", product());
        verify(products).createProduct(eq(1L), any(ProductCreateRequest.class));
        verify(products).updateProduct(eq(1L), eq(10L), any(ProductUpdateRequest.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"productName", "brand", "shadeName", "defaultStorageLocation"})
    void oversizedStringsFailBeforeCreateOrUpdateService(String field) throws Exception {
        var body = product();
        body.put(field, "가".repeat(field.equals("productName") ? 256 : 101));
        rejected(HttpMethod.POST, "/api/products", body);
        rejected(HttpMethod.PATCH, "/api/products/10", body);
        verifyNoInteractions(products, images);
    }

    @Test
    void varcharBoundariesAndZeroNumericValuesAreAccepted() throws Exception {
        var body = product();
        body.put("productName", "가".repeat(255));
        for (String field : List.of("brand", "shadeName", "defaultStorageLocation")) {
            body.put(field, "가".repeat(100));
        }
        body.put("periodAfterOpeningMonths", 0);
        body.put("defaultPrice", 0);
        accepted(HttpMethod.POST, "/api/products", body);
        body.put("defaultPrice", "9999999999.99");
        accepted(HttpMethod.PATCH, "/api/products/10", body);
    }

    @Test
    void optionalNullAndBlankFieldsKeepExistingPolicy() throws Exception {
        var body = product();
        body.put("productType", "SAMPLE");
        body.put("brand", null);
        for (String field : List.of("shadeName", "periodAfterOpeningMonths", "defaultPrice", "defaultStorageLocation", "memo")) {
            body.put(field, null);
        }
        accepted(HttpMethod.POST, "/api/products", body);
        body.put("brand", "");
        body.put("shadeName", "");
        body.put("defaultStorageLocation", "   ");
        body.put("memo", "");
        accepted(HttpMethod.PATCH, "/api/products/10", body);
    }

    @Test
    void negativePeriodAndPricesOrDecimalOverflowAreRejected() throws Exception {
        var body = product();
        body.put("periodAfterOpeningMonths", -1);
        rejected(HttpMethod.POST, "/api/products", body);
        rejected(HttpMethod.PATCH, "/api/products/10", body);
        body.put("periodAfterOpeningMonths", null);
        for (String price : List.of("-0.01", "10000000000", "1.001")) {
            body.put("defaultPrice", price);
            rejected(HttpMethod.POST, "/api/products", body);
            rejected(HttpMethod.PATCH, "/api/products/10", body);
        }
        verifyNoInteractions(products, images);
    }

    @Test
    void quantityLimitsRemainSpecificToExistingEndpoints() throws Exception {
        var body = product();
        for (int quantity : List.of(-1, 0)) {
            body.put("quantity", quantity);
            rejected(HttpMethod.POST, "/api/products", body);
        }
        var bulk = unit();
        for (int quantity : List.of(-1, 0, 51)) {
            bulk.put("quantity", quantity);
            rejected(HttpMethod.POST, "/api/products/10/units/bulk", bulk);
        }
        verifyNoInteractions(products);
        for (int quantity : List.of(1, 50)) {
            bulk.put("quantity", quantity);
            accepted(HttpMethod.POST, "/api/products/10/units/bulk", bulk);
        }
    }

    @Test
    void nestedAndStandaloneUnitStorageLengthsAreValidated() throws Exception {
        var unit = unit();
        unit.put("storageLocation", "가".repeat(101));
        unit.put("quantity", 1);
        var body = product();
        body.put("units", List.of(unit));
        rejected(HttpMethod.POST, "/api/products", body);
        rejected(HttpMethod.POST, "/api/products/10/units", unit);
        rejected(HttpMethod.POST, "/api/products/10/units/bulk", unit);
        rejected(HttpMethod.PATCH, "/api/product-units/20", unit);
        verifyNoInteractions(products);
        unit.put("storageLocation", "가".repeat(100));
        accepted(HttpMethod.POST, "/api/products/10/units", unit);
        accepted(HttpMethod.PATCH, "/api/product-units/20", unit);
    }

    @Test
    void textCapacityUsesUtf8BytesWithoutArbitraryCharacterLimit() throws Exception {
        var body = product();
        // MySQL TEXT: 65,535 bytes; preserve ASCII capacity and count Korean/emoji bytes correctly.
        for (String memo : List.of("a".repeat(65_535), "가".repeat(21_845), "😀".repeat(16_383))) {
            body.put("memo", memo);
            accepted(HttpMethod.POST, "/api/products", body);
        }
        for (String memo : List.of("a".repeat(65_536), "가".repeat(21_846), "😀".repeat(16_384))) {
            body.put("memo", memo);
            rejected(HttpMethod.POST, "/api/products", body);
            rejected(HttpMethod.PATCH, "/api/products/10", body);
            var unit = unit();
            unit.put("memo", memo);
            unit.put("quantity", 1);
            body.put("memo", null);
            body.put("units", List.of(unit));
            rejected(HttpMethod.POST, "/api/products", body);
            rejected(HttpMethod.POST, "/api/products/10/units", unit);
            rejected(HttpMethod.POST, "/api/products/10/units/bulk", unit);
            rejected(HttpMethod.PATCH, "/api/product-units/20", unit);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "data:text/html,test", "file:///tmp/a", "ftp://example.com/a",
        "jar:https://example.com/a!/b", "/image.jpg", "//example.com/a", "https:/image.jpg", "https:///a", "https://"})
    void unsafeSourceUrlsFailOnEveryImageWritePath(String sourceUrl) throws Exception {
        var body = image();
        body.put("sourceUrl", sourceUrl);
        for (String path : imagePaths()) {
            rejected(HttpMethod.POST, path, body);
        }
        verifyNoInteractions(products, images);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.com/image.jpg", "http://example.com/image.jpg", " HTTPS://example.com/a ", "", "   "})
    void httpSourcesAndOptionalBlankSourcesKeepExistingPolicy(String sourceUrl) throws Exception {
        var body = image();
        body.put("sourceUrl", sourceUrl);
        for (String path : imagePaths()) {
            accepted(HttpMethod.POST, path, body);
        }
    }

    @Test
    void omittedSourceAndImageStorageBoundariesAreAccepted() throws Exception {
        var body = image();
        String prefix = "https://example.com/";
        String maximumUrl = prefix + "a".repeat(1000 - prefix.length());
        body.put("imageUrl", maximumUrl);
        body.put("sourceUrl", maximumUrl);
        body.put("productId", "a".repeat(100));
        accepted(HttpMethod.POST, "/api/products/10/image/select", body);
        body.remove("sourceUrl");
        accepted(HttpMethod.POST, "/api/products/10/image/select", body);
        accepted(HttpMethod.POST, "/api/products/10/image/url", body);
    }

    @ParameterizedTest
    @ValueSource(strings = {"imageUrl", "sourceUrl", "productId"})
    void imageStringsCannotOverflowProductColumns(String field) throws Exception {
        var body = image();
        body.put(field, field.equals("productId") ? "a".repeat(101) : "https://example.com/" + "a".repeat(1000));
        rejected(HttpMethod.POST, "/api/products/10/image/select", body);
        if (!field.equals("productId")) {
            rejected(HttpMethod.POST, "/api/products/10/image/url", body);
            rejected(HttpMethod.POST, "/api/product-images/validate-url", body);
        }
        verifyNoInteractions(products, images);
    }

    private Map<String, Object> product() {
        var body = new LinkedHashMap<String, Object>();
        body.put("productType", "NORMAL");
        body.put("brand", "Brand");
        body.put("productName", "Product");
        body.put("categoryId", 1);
        body.put("quantity", 1);
        body.put("units", new ArrayList<>(List.of(unit())));
        return body;
    }

    private Map<String, Object> unit() {
        var body = new LinkedHashMap<String, Object>();
        body.put("expirationDate", "2027-09-30");
        body.put("usageStatus", "UNOPENED");
        return body;
    }

    private Map<String, Object> image() {
        return new LinkedHashMap<>(Map.of("imageUrl", "https://example.com/image.jpg"));
    }

    private List<String> imagePaths() {
        return List.of("/api/products/10/image/select", "/api/products/10/image/url", "/api/product-images/validate-url");
    }

    private void accepted(HttpMethod method, String path, Map<String, Object> body) throws Exception {
        mvc.perform(request(method, path).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body)))
            .andExpect(status().isOk());
    }

    private void rejected(HttpMethod method, String path, Map<String, Object> body) throws Exception {
        mvc.perform(request(method, path).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }
}
