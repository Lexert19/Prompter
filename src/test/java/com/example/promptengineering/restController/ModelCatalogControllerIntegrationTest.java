package com.example.promptengineering.restController;

import com.example.promptengineering.BaseIntegrationTest;
import com.example.promptengineering.dto.AddCatalogModelRequest;
import com.example.promptengineering.dto.AddedModelResponse;
import com.example.promptengineering.dto.CatalogModelDto;
import com.example.promptengineering.dto.openrouter.OpenRouterCatalogResponse;
import com.example.promptengineering.dto.openrouter.OpenRouterModelData;
import com.example.promptengineering.entity.Model;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.repository.ModelRepository;
import com.example.promptengineering.repository.UserRepository;
import com.example.promptengineering.service.ModelCatalogService;
import com.example.promptengineering.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ModelCatalogExternalApiIntegrationTest extends BaseIntegrationTest {

    private static final String CATALOG_URL = "https://openrouter.ai/api/v1/models";
    private static final String BASE_URL = "/api/models/catalog";
    private static final String CHAT_URL = "https://openrouter.ai/api/v1/chat/completions";
    private static final String PROVIDER = "OPENROUTER";
    private static final int MIN_EXPECTED_MODELS = 20;

    @Autowired private RestTemplate restTemplate;
    @Autowired private ModelCatalogService catalogService;
    @Autowired private UserRepository userRepository;
    @Autowired private ModelRepository modelRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserService userService;
    @Autowired private ObjectMapper objectMapper;

    private OpenRouterCatalogResponse cachedRawResponse;

    private User testUser;
    private RequestPostProcessor asTestUser;

    @BeforeEach
    void setUp() {

        if (cachedRawResponse == null) {
            cachedRawResponse = restTemplate.getForObject(
                    CATALOG_URL, OpenRouterCatalogResponse.class);
        }

        String email = "ext-" + UUID.randomUUID() + "@test.com";
        User u = new User();
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode("password"));
        testUser = userRepository.save(u);
        asTestUser = user(userService.loadUserByUsername(email));
    }

    @AfterEach
    void tearDown() {
        if (testUser != null) {
            modelRepository.findByUser(testUser).forEach(modelRepository::delete);
            userRepository.delete(testUser);
        }
    }

    @Test
    void realApi_returnsParseableCatalogResponse() {
        assertThat(cachedRawResponse)
                .as("OpenRouter /models must return a body deserializable into "
                        + "OpenRouterCatalogResponse")
                .isNotNull();
        assertThat(cachedRawResponse.data())
                .as("Response must contain a non-empty 'data' array")
                .isNotNull().isNotEmpty();
        assertThat(cachedRawResponse.data().size())
                .as("OpenRouter should expose at least %d models", MIN_EXPECTED_MODELS)
                .isGreaterThan(MIN_EXPECTED_MODELS);
    }

    @Test
    void realApi_modelEntriesHaveExpectedShape() {
        assertThat(cachedRawResponse).isNotNull();
        List<OpenRouterModelData> models = cachedRawResponse.data();
        assertThat(models).isNotEmpty();

        long fullyPopulated = models.stream()
                .filter(m -> m.id() != null && !m.id().isBlank())
                .filter(m -> m.name() != null && !m.name().isBlank())
                .filter(m -> m.pricing() != null)
                .filter(m -> m.pricing().prompt() != null)
                .filter(m -> m.pricing().completion() != null)
                .count();

        assertThat(fullyPopulated)
                .as("At least half of the entries should have id/name/pricing populated")
                .isGreaterThan(models.size() / 2);
    }

    @Test
    void realApi_containsKnownModelFamilies() {
        assertThat(cachedRawResponse).isNotNull();
        assertThat(cachedRawResponse.data())
                .as("Catalog should still contain at least one GPT-family model")
                .anyMatch(m -> m.id() != null && m.id().toLowerCase().contains("gpt"));
        assertThat(cachedRawResponse.data())
                .as("Catalog should still contain at least one Claude-family model")
                .anyMatch(m -> m.id() != null && m.id().toLowerCase().contains("claude"));
    }

    @Test
    void realApi_pricingFieldsAreNumericStrings() {
        assertThat(cachedRawResponse).isNotNull();
        long parsable = cachedRawResponse.data().stream()
                .filter(m -> m.pricing() != null)
                .filter(m -> m.pricing().prompt() != null && !m.pricing().prompt().isBlank())
                .filter(m -> {
                    try {
                        new java.math.BigDecimal(m.pricing().prompt());
                        new java.math.BigDecimal(m.pricing().completion());
                        return true;
                    } catch (RuntimeException e) {
                        return false;
                    }
                })
                .count();

        assertThat(parsable)
                .as("Every entry with pricing should have BigDecimal-parsable prices")
                .isGreaterThan(cachedRawResponse.data().size() / 2);
    }

    @Test
    void catalogService_catalogReturnsUsableDtosFromRealApi() {
        List<CatalogModelDto> models = catalogService.catalog();

        assertThat(models)
                .as("catalog() must return a non-empty list from the real API")
                .isNotEmpty();
        assertThat(models)
                .as("Every DTO produced by the real download must be fully usable")
                .allSatisfy(dto -> {
                    assertThat(dto.id()).isNotBlank();
                    assertThat(dto.name()).isNotBlank();
                    assertThat(dto.provider()).isEqualTo(PROVIDER);
                    assertThat(dto.promptPrice()).isGreaterThanOrEqualTo(0.0);
                    assertThat(dto.completionPrice()).isGreaterThanOrEqualTo(0.0);
                    assertThat(dto.type()).isIn("text", "vision");
                });
    }

    @Test
    void catalogService_shortNameStripsProviderPrefix() {
        assertThat(catalogService.catalog())
                .as("At least one real model should have a name without a ':' prefix")
                .anySatisfy(dto -> assertThat(dto.name()).doesNotContain(": "));
    }

    @Test
    void catalogService_searchReturnsResultsForCommonTerms() {
        assertThat(catalogService.search("gpt")).isNotEmpty();
        assertThat(catalogService.search("claude")).isNotEmpty();
    }

    @Test
    void catalogService_searchIsCaseInsensitive() {
        assertThat(catalogService.search("CLAUDE"))
                .as("Search must be case-insensitive")
                .containsExactlyElementsOf(catalogService.search("claude"));
    }

    @Test
    void catalogService_findByIdRoundTrips() {
        List<CatalogModelDto> catalog = catalogService.catalog();
        assertThat(catalog).isNotEmpty();
        CatalogModelDto sample = catalog.getFirst();

        assertThat(catalogService.findById(sample.id()))
                .isPresent().get()
                .extracting(CatalogModelDto::id).isEqualTo(sample.id());
    }

    @Test
    void catalogService_findByIdUnknownReturnsEmpty() {
        assertThat(catalogService.findById("nonexistent/definitely-not-a-model"))
                .isEmpty();
    }

    @Test
    void controllerGet_returnsRealCatalog() throws Exception {
        MvcResult result = mockMvc
                .perform(get(BASE_URL).with(asTestUser))
                .andExpect(status().isOk())
                .andReturn();

        CatalogModelDto[] models = objectMapper.readValue(
                result.getResponse().getContentAsString(), CatalogModelDto[].class);

        assertThat(models).isNotEmpty();
        assertThat(models).allSatisfy(dto -> {
            assertThat(dto.id()).isNotBlank();
            assertThat(dto.provider()).isEqualTo(PROVIDER);
        });
    }

    @Test
    void controllerGet_withQuery_filtersRealCatalog() throws Exception {
        MvcResult result = mockMvc
                .perform(get(BASE_URL).param("query", "gpt").with(asTestUser))
                .andExpect(status().isOk())
                .andReturn();

        CatalogModelDto[] models = objectMapper.readValue(
                result.getResponse().getContentAsString(), CatalogModelDto[].class);

        assertThat(models).isNotEmpty();
        assertThat(models).allSatisfy(dto -> {
            String haystack = (dto.id() + " " + dto.name() + " " + dto.description())
                    .toLowerCase();
            assertThat(haystack).contains("gpt");
        });
    }

    @Test
    void controllerPost_addsModelFromRealCatalog() throws Exception {
        List<CatalogModelDto> catalog = catalogService.catalog();
        assertThat(catalog).isNotEmpty();
        CatalogModelDto target = catalog.getFirst();

        String json = objectMapper.writeValueAsString(
                new AddCatalogModelRequest(target.id()));

        mockMvc.perform(post(BASE_URL)
                        .with(csrf()).with(asTestUser)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(target.id()))
                .andExpect(jsonPath("$.displayName").value(target.name()))
                .andExpect(jsonPath("$.provider").value(PROVIDER))
                .andExpect(jsonPath("$.url").value(CHAT_URL))
                .andExpect(jsonPath("$.type").value(target.type()));

        List<Model> saved = modelRepository.findByUser(testUser);
        assertThat(saved).hasSize(1);
        Model model = saved.getFirst();
        assertThat(model.getName()).isEqualTo(target.id());
        assertThat(model.getText()).isEqualTo(target.name());
        assertThat(model.getProvider()).isEqualTo(PROVIDER);
        assertThat(model.getUrl()).isEqualTo(CHAT_URL);
        assertThat(model.getType()).isEqualTo(target.type());
        assertThat(model.getPointsPerInput()).isEqualTo(target.promptPrice());
        assertThat(model.getPointsPerOutput()).isEqualTo(target.completionPrice());
    }

    @Test
    void controllerPost_mapsRealPricesAndType() throws Exception {
        CatalogModelDto paid = catalogService.catalog().stream()
                .filter(m -> m.promptPrice() > 0.0 || m.completionPrice() > 0.0)
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "No paid model found in the real catalog - unexpected"));

        String json = objectMapper.writeValueAsString(
                new AddCatalogModelRequest(paid.id()));

        MvcResult result = mockMvc.perform(post(BASE_URL)
                        .with(csrf()).with(asTestUser)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn();

        AddedModelResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(), AddedModelResponse.class);

        assertThat(response.pointsPerInput()).isEqualTo(paid.promptPrice());
        assertThat(response.pointsPerOutput()).isEqualTo(paid.completionPrice());
        assertThat(response.type()).isEqualTo(paid.type());
    }

    @Test
    void controllerPost_withUnknownRealCatalogId_returns4xxAndDoesNotPersist()
            throws Exception {
        assertThat(catalogService.catalog())
                .as("Real API must be reachable for this test to be meaningful")
                .isNotEmpty();

        String json = objectMapper.writeValueAsString(
                new AddCatalogModelRequest("nonexistent/definitely-not-a-model"));

        MvcResult result = mockMvc.perform(post(BASE_URL)
                        .with(csrf()).with(asTestUser)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isBetween(400, 499);
        assertThat(modelRepository.findByUser(testUser)).isEmpty();
    }
}