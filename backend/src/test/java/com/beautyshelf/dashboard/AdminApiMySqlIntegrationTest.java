package com.beautyshelf.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.category.Category;
import com.beautyshelf.category.CategoryRepository;
import com.beautyshelf.chatbot.KakaoChatbotUser;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.product.Product;
import com.beautyshelf.product.AcquisitionEvent;
import com.beautyshelf.product.AcquisitionEventRepository;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductType;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.social.SocialAccount;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Rollback
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_ADMIN_INTEGRATION", matches = "true")
class AdminApiMySqlIntegrationTest {

    @DynamicPropertySource
    static void configureIntegrationOnlyProperties(DynamicPropertyRegistry registry) {
        String databaseUrl = requiredIntegrationEnvironment("ADMIN_INTEGRATION_DB_URL");
        if (!databaseUrl.contains("/beautyshelf_admin_integration_")) {
            throw new IllegalStateException("ADMIN_INTEGRATION_DB_URL must target a beautyshelf_admin_integration_ database.");
        }

        registry.add("spring.datasource.url", () -> databaseUrl);
        registry.add("app.jwt.secret", () -> requiredIntegrationEnvironment("ADMIN_INTEGRATION_JWT_SECRET"));
        registry.add("app.account-withdrawal.hmac-secret", () -> requiredIntegrationEnvironment("ADMIN_INTEGRATION_HMAC_SECRET"));
        registry.add("app.admin.bootstrap.enabled", () -> "false");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private AcquisitionEventRepository acquisitionEventRepository;

    @Autowired
    private KakaoChatbotUserRepository chatbotUserRepository;

    @Autowired
    private SocialAccountRepository socialAccountRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User activeLocalUser;
    private User suspendedLocalUser;
    private User activeKakaoUser;
    private User activeAdmin;
    private User suspendedAdmin;
    private Category rootCategory;
    private Category usedCategory;
    private Category inactiveCategory;
    private Category unusedCategory;

    @BeforeEach
    void setUpFixture() {
        rootCategory = categoryRepository.saveAndFlush(new Category(null, "Admin Integration Root", 900));
        usedCategory = categoryRepository.saveAndFlush(new Category(rootCategory.getId(), "Admin Integration Used", 1));
        inactiveCategory = categoryRepository.saveAndFlush(new Category(rootCategory.getId(), "Admin Integration Inactive", 2));
        inactiveCategory.deactivate();
        unusedCategory = categoryRepository.saveAndFlush(new Category(rootCategory.getId(), "Admin Integration Unused", 3));

        activeLocalUser = saveUser("admin-it-alice@example.com", "Alice Admin IT", LoginType.LOCAL);
        suspendedLocalUser = saveUser("admin-it-suspended@example.com", "Suspended Admin IT", LoginType.LOCAL);
        suspendedLocalUser.suspend("fixture");
        suspendedLocalUser = userRepository.saveAndFlush(suspendedLocalUser);
        activeKakaoUser = saveUser("admin-it-kakao@example.com", "Kakao Admin IT", LoginType.KAKAO);
        socialAccountRepository.saveAndFlush(new SocialAccount(
            activeKakaoUser,
            SocialProvider.KAKAO,
            "integration-kakao-provider-id",
            activeKakaoUser.getEmail()
        ));

        activeAdmin = userRepository.saveAndFlush(User.createAdmin(
            "admin-it-admin@example.com",
            "encoded",
            "Integration Admin"
        ));
        suspendedAdmin = userRepository.saveAndFlush(User.createAdmin(
            "admin-it-suspended-admin@example.com",
            "encoded",
            "Suspended Integration Admin"
        ));
        suspendedAdmin.suspend("fixture");
        suspendedAdmin = userRepository.saveAndFlush(suspendedAdmin);

        chatbotUserRepository.saveAndFlush(new KakaoChatbotUser(
            activeLocalUser,
            "integration-bot-user-key",
            LocalDateTime.of(2026, 7, 21, 10, 0)
        ));
        saveProductWithAllUsageStatuses(activeLocalUser, usedCategory);
        setCreatedAt(activeLocalUser, LocalDateTime.of(2026, 7, 18, 10, 0));
        setCreatedAt(activeKakaoUser, LocalDateTime.of(2026, 7, 19, 10, 0));
        setCreatedAt(suspendedLocalUser, LocalDateTime.of(2026, 7, 20, 10, 0));
    }

    @Test
    void temporaryDatabaseHasAllMigrationsAndUsesSafeName() {
        String databaseName = jdbcTemplate.queryForObject("select database()", String.class);

        assertThat(databaseName).startsWith("beautyshelf_admin_integration_");
        assertThat(flyway.info().applied()).hasSize(30);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("30");
    }

    @Test
    void dashboardExecutesMySqlAggregationsWithCurrentUsersOnly() throws Exception {
        mockMvc.perform(adminGet("/api/admin/dashboard"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.userStatistics.currentUsers").value(3))
            .andExpect(jsonPath("$.data.userStatistics.activeUsers").value(2))
            .andExpect(jsonPath("$.data.userStatistics.suspendedUsers").value(1))
            .andExpect(jsonPath("$.data.userStatistics.localUsers").value(2))
            .andExpect(jsonPath("$.data.userStatistics.kakaoUsers").value(1))
            .andExpect(jsonPath("$.data.userStatistics.chatbotConnectedUsers").value(1))
            .andExpect(jsonPath("$.data.productUnitStatistics.totalProductUnits").value(4))
            .andExpect(jsonPath("$.data.productUnitStatistics.statusCounts.UNOPENED").value(1))
            .andExpect(jsonPath("$.data.productUnitStatistics.statusCounts.IN_USE").value(1))
            .andExpect(jsonPath("$.data.productUnitStatistics.statusCounts.FINISHED").value(1))
            .andExpect(jsonPath("$.data.productUnitStatistics.statusCounts.DISCARDED").value(1))
            .andExpect(jsonPath("$.data.categoryStatistics.inactiveCategories").value(1))
            .andExpect(jsonPath("$.data.recentUsers[0].email").value(suspendedLocalUser.getEmail()));
    }

    @Test
    void userListUsesMySqlCaseInsensitiveSearchFiltersPaginationAndBatchCounts() throws Exception {
        mockMvc.perform(adminGet("/api/admin/users")
                .param("query", " ALICE ")
                .param("loginType", "LOCAL")
                .param("status", "ACTIVE")
                .param("page", "0")
                .param("size", "1")
                .param("sort", "createdAt,desc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.totalElements").value(1))
            .andExpect(jsonPath("$.data.totalPages").value(1))
            .andExpect(jsonPath("$.data.content[0].email").value(activeLocalUser.getEmail()))
            .andExpect(jsonPath("$.data.content[0].productCount").value(1))
            .andExpect(jsonPath("$.data.content[0].productUnitCount").value(4))
            .andExpect(jsonPath("$.data.content[0].chatbotConnected").value(true));

        mockMvc.perform(adminGet("/api/admin/users")
                .param("query", "kAkAo aDmIn")
                .param("loginType", "KAKAO")
                .param("status", "ACTIVE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.totalElements").value(1))
            .andExpect(jsonPath("$.data.content[0].email").value(activeKakaoUser.getEmail()));

        mockMvc.perform(adminGet("/api/admin/users").param("size", "101"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error.code").value("INVALID_PAGE_REQUEST"));
    }

    @Test
    void userDetailAndStatusChangesUseRealSecurityAndUpdateSql() throws Exception {
        MvcResult detail = mockMvc.perform(adminGet("/api/admin/users/" + activeLocalUser.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.productCount").value(1))
            .andExpect(jsonPath("$.data.productUnitCount").value(4))
            .andExpect(jsonPath("$.data.productUnitStatusCounts.FINISHED").value(1))
            .andExpect(jsonPath("$.data.productUnitStatusCounts.DISCARDED").value(1))
            .andExpect(jsonPath("$.data.socialConnected").value(false))
            .andReturn();
        assertThat(detail.getResponse().getContentAsString())
            .doesNotContain("password")
            .doesNotContain("providerUserId")
            .doesNotContain("botUserKey")
            .doesNotContain("identifierHash");

        mockMvc.perform(adminGet("/api/admin/users/" + activeAdmin.getId()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error.code").value("USER_NOT_FOUND"));
        mockMvc.perform(adminGet("/api/admin/users/99999999"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error.code").value("USER_NOT_FOUND"));

        mockMvc.perform(adminPatch("/api/admin/users/" + activeLocalUser.getId() + "/status", """
            {"status":"SUSPENDED","reason":"integration policy"}
            """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("SUSPENDED"))
            .andExpect(jsonPath("$.data.statusReason").value("integration policy"));
        flushAndClear();

        mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, bearer(activeLocalUser)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("ACCOUNT_SUSPENDED"));

        mockMvc.perform(adminPatch("/api/admin/users/" + activeLocalUser.getId() + "/status", """
            {"status":"ACTIVE"}
            """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("ACTIVE"))
            .andExpect(jsonPath("$.data.statusReason").doesNotExist());
        flushAndClear();
        LocalDateTime statusChangedAt = userRepository.findById(activeLocalUser.getId()).orElseThrow().getStatusChangedAt();

        mockMvc.perform(adminPatch("/api/admin/users/" + activeLocalUser.getId() + "/status", """
            {"status":"ACTIVE"}
            """))
            .andExpect(status().isOk());
        flushAndClear();
        assertThat(userRepository.findById(activeLocalUser.getId()).orElseThrow().getStatusChangedAt())
            .isEqualTo(statusChangedAt);

        mockMvc.perform(adminPatch("/api/admin/users/" + activeAdmin.getId() + "/status", """
            {"status":"SUSPENDED","reason":"not allowed"}
            """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error.code").value("ADMIN_TARGET_NOT_ALLOWED"));
        mockMvc.perform(adminPatch("/api/admin/users/" + suspendedLocalUser.getId() + "/status", """
            {"status":"WITHDRAWN"}
            """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error.code").value("INVALID_USER_STATUS"));
    }

    @Test
    void categoryApisRespectMySqlUniqueFkAndLifecycleRules() throws Exception {
        MvcResult createdRoot = mockMvc.perform(adminPost("/api/admin/categories", """
            {"name":"Admin Integration API Root","displayOrder":950}
            """))
            .andExpect(status().isCreated())
            .andReturn();
        Long apiRootId = jsonId(createdRoot);

        MvcResult createdChild = mockMvc.perform(adminPost("/api/admin/categories", """
            {"parentId":%d,"name":"Admin Integration API Child","displayOrder":1}
            """.formatted(apiRootId)))
            .andExpect(status().isCreated())
            .andReturn();
        Long apiChildId = jsonId(createdChild);

        mockMvc.perform(adminPost("/api/admin/categories", """
            {"parentId":%d,"name":"Admin Integration Third Level","displayOrder":1}
            """.formatted(apiChildId)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error.code").value("CATEGORY_DEPTH_EXCEEDED"));
        mockMvc.perform(adminPost("/api/admin/categories", """
            {"name":"ADMIN INTEGRATION ROOT","displayOrder":999}
            """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error.code").value("CATEGORY_NAME_DUPLICATED"));

        mockMvc.perform(adminPatch("/api/admin/categories/" + rootCategory.getId(), """
            {"active":false}
            """))
            .andExpect(status().isOk());
        flushAndClear();
        assertThat(categoryRepository.findById(inactiveCategory.getId()).orElseThrow().isActive()).isFalse();
        mockMvc.perform(adminPatch("/api/admin/categories/" + inactiveCategory.getId(), """
            {"active":true}
            """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error.code").value("CATEGORY_PARENT_INACTIVE"));
        mockMvc.perform(adminPatch("/api/admin/categories/" + rootCategory.getId(), """
            {"active":true}
            """))
            .andExpect(status().isOk());
        flushAndClear();
        assertThat(categoryRepository.findById(inactiveCategory.getId()).orElseThrow().isActive()).isFalse();

        mockMvc.perform(adminPatch("/api/admin/categories/order", """
            {"parentId":%d,"items":[{"id":%d,"displayOrder":3},{"id":%d,"displayOrder":2}]}
            """.formatted(rootCategory.getId(), usedCategory.getId(), unusedCategory.getId())))
            .andExpect(status().isOk());
        flushAndClear();
        assertThat(categoryRepository.findById(usedCategory.getId()).orElseThrow().getDisplayOrder()).isEqualTo(3);
        mockMvc.perform(adminPatch("/api/admin/categories/order", """
            {"parentId":%d,"items":[{"id":%d,"displayOrder":1},{"id":%d,"displayOrder":1}]}
            """.formatted(rootCategory.getId(), usedCategory.getId(), apiRootId)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error.code").value("CATEGORY_ORDER_SCOPE_MISMATCH"));
        assertThat(categoryRepository.findById(usedCategory.getId()).orElseThrow().getDisplayOrder()).isEqualTo(3);

        mockMvc.perform(delete("/api/admin/categories/" + rootCategory.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(activeAdmin)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error.code").value("CATEGORY_HAS_CHILDREN"));
        mockMvc.perform(delete("/api/admin/categories/" + usedCategory.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(activeAdmin)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error.code").value("CATEGORY_IN_USE"));
        mockMvc.perform(delete("/api/admin/categories/" + unusedCategory.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(activeAdmin)))
            .andExpect(status().isNoContent());

        Category fallbackChild = findFallbackChild();
        mockMvc.perform(adminPatch("/api/admin/categories/" + fallbackChild.getId(), """
            {"name":"Internal renamed"}
            """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error.code").value("CATEGORY_PROTECTED"));

        mockMvc.perform(adminGet("/api/admin/categories"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray());
        mockMvc.perform(get("/api/categories"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data..children[?(@.name == 'Admin Integration Inactive')]").isEmpty());
    }

    @Test
    void actualSecurityFilterReturnsJsonForAnonymousUserAndSuspendedAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/api/admin/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(activeLocalUser)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/api/admin/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(suspendedAdmin)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("ACCOUNT_SUSPENDED"));
    }

    private User saveUser(String email, String nickname, LoginType loginType) {
        return userRepository.saveAndFlush(new User(
            email,
            "encoded",
            nickname,
            loginType,
            true,
            true,
            false,
            LocalDateTime.of(2026, 7, 1, 10, 0),
            LocalDateTime.of(2026, 7, 1, 10, 0),
            null
        ));
    }

    private void saveProductWithAllUsageStatuses(User user, Category category) {
        Product product = new Product(
            user,
            category,
            ProductType.NORMAL,
            "Integration Brand",
            "Integration Product",
            "No. 1",
            null,
            BigDecimal.TEN,
            "shelf",
            null
        );
        ProductUnit unopened = new ProductUnit(LocalDate.of(2027, 1, 1), "shelf", null);
        ProductUnit inUse = new ProductUnit(
            LocalDate.of(2027, 2, 1),
            UsageStatus.IN_USE,
            LocalDate.of(2026, 7, 1),
            "shelf",
            null
        );
        ProductUnit finished = new ProductUnit(LocalDate.of(2027, 3, 1), "shelf", null);
        finished.finish();
        ProductUnit discarded = new ProductUnit(LocalDate.of(2027, 4, 1), "shelf", null);
        discarded.discard();
        productRepository.saveAndFlush(product);
        AcquisitionEvent event = acquisitionEventRepository.saveAndFlush(AcquisitionEvent.initial(product));
        product.addAcquisitionEvent(event);
        ReflectionTestUtils.setField(unopened, "acquisitionEvent", event);
        ReflectionTestUtils.setField(inUse, "acquisitionEvent", event);
        ReflectionTestUtils.setField(finished, "acquisitionEvent", event);
        ReflectionTestUtils.setField(discarded, "acquisitionEvent", event);
        product.addUnit(unopened);
        product.addUnit(inUse);
        product.addUnit(finished);
        product.addUnit(discarded);
        productRepository.saveAndFlush(product);
    }

    private void setCreatedAt(User user, LocalDateTime createdAt) {
        jdbcTemplate.update(
            "update users set created_at = ? where id = ?",
            Timestamp.valueOf(createdAt),
            user.getId()
        );
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder adminGet(String path) {
        return get(path).header(HttpHeaders.AUTHORIZATION, bearer(activeAdmin));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder adminPost(String path, String content) {
        return post(path)
            .header(HttpHeaders.AUTHORIZATION, bearer(activeAdmin))
            .contentType(MediaType.APPLICATION_JSON)
            .content(content);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder adminPatch(String path, String content) {
        return patch(path)
            .header(HttpHeaders.AUTHORIZATION, bearer(activeAdmin))
            .contentType(MediaType.APPLICATION_JSON)
            .content(content);
    }

    private String bearer(User user) {
        return "Bearer " + jwtTokenProvider.createToken(user.getId(), user.getEmail(), user.getAuthVersion());
    }

    private Long jsonId(MvcResult result) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsByteArray());
        return root.at("/data/id").longValue();
    }

    private Category findFallbackChild() {
        List<Category> categories = categoryRepository.findAllByOrderByDisplayOrderAscIdAsc();
        Category root = categories.stream()
            .filter(category -> category.getParentId() == null)
            .filter(category -> "미분류".equals(category.getName()))
            .findFirst()
            .orElseThrow();
        return categories.stream()
            .filter(category -> root.getId().equals(category.getParentId()))
            .filter(category -> "미분류".equals(category.getName()))
            .min(Comparator.comparing(Category::getId))
            .orElseThrow();
    }

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private static String requiredIntegrationEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be configured for the MySQL integration test.");
        }
        return value;
    }
}
