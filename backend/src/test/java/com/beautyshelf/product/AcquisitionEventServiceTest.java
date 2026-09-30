package com.beautyshelf.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.category.Category;
import com.beautyshelf.category.CategoryRepository;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class AcquisitionEventServiceTest {

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ProductUnitRepository productUnitRepository = mock(ProductUnitRepository.class);
    private final AcquisitionEventRepository acquisitionEventRepository = mock(AcquisitionEventRepository.class);
    private final ProductStatusLogRepository productStatusLogRepository = mock(ProductStatusLogRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final ProductService productService = new ProductService(
        productRepository,
        productUnitRepository,
        acquisitionEventRepository,
        productStatusLogRepository,
        userRepository,
        categoryRepository
    );

    @Test
    void newProductCreatesOneInitialEventForAllUnitsInTheRequest() {
        User user = new User("event@example.com", "password", "event", LoginType.LOCAL);
        Category category = activeCategory(1L, "Base");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            if (product.getId() == null) {
                ReflectionTestUtils.setField(product, "id", 100L);
            }
            return product;
        });
        when(acquisitionEventRepository.save(any(AcquisitionEvent.class))).thenAnswer(invocation -> {
            AcquisitionEvent event = invocation.getArgument(0);
            ReflectionTestUtils.setField(event, "id", 300L);
            return event;
        });

        productService.createProduct(1L, new ProductCreateRequest(
            ProductType.NORMAL,
            "Brand",
            "Product",
            null,
            1L,
            3,
            null,
            null,
            null,
            null,
            List.of(unitRequest(), unitRequest(), unitRequest())
        ));

        ArgumentCaptor<AcquisitionEvent> eventCaptor = ArgumentCaptor.forClass(AcquisitionEvent.class);
        verify(acquisitionEventRepository).save(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getType()).isEqualTo(AcquisitionEventType.INITIAL);
        assertThat(eventCaptor.getValue().isCountsAsRepurchase()).isFalse();
        assertThat(eventCaptor.getValue().getProduct().getUnits())
            .allSatisfy(unit -> assertThat(unit.getAcquisitionEvent()).isSameAs(eventCaptor.getValue()));
    }

    @Test
    void additionalSameProductAdditionDoesNotReuseInitialEvent() {
        Product product = product(100L);
        AcquisitionEvent initial = event(product, 300L, AcquisitionEventType.INITIAL);
        product.addAcquisitionEvent(initial);
        when(productRepository.findByIdAndUserIdForUpdate(100L, 1L)).thenReturn(Optional.of(product));
        when(acquisitionEventRepository.save(any(AcquisitionEvent.class))).thenAnswer(invocation -> {
            AcquisitionEvent event = invocation.getArgument(0);
            ReflectionTestUtils.setField(event, "id", 301L);
            return event;
        });
        when(productUnitRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<ProductUnitResponse> units = productService.addProductUnits(1L, 100L, bulkRequest(2, false));

        assertThat(units).hasSize(2);
        ArgumentCaptor<AcquisitionEvent> eventCaptor = ArgumentCaptor.forClass(AcquisitionEvent.class);
        ArgumentCaptor<Iterable<ProductUnit>> unitCaptor = ArgumentCaptor.forClass(Iterable.class);
        verify(acquisitionEventRepository).save(eventCaptor.capture());
        verify(productUnitRepository).saveAll(unitCaptor.capture());
        assertThat(eventCaptor.getValue()).isNotSameAs(initial);
        assertThat(eventCaptor.getValue().getType()).isEqualTo(AcquisitionEventType.ADDITIONAL);
        assertThat(eventCaptor.getValue().isCountsAsRepurchase()).isFalse();
        assertThat(units).extracting(ProductUnitResponse::isExplicitRepurchase).containsOnly(false);
        unitCaptor.getValue().forEach(unit -> assertThat(unit.getAcquisitionEvent()).isSameAs(eventCaptor.getValue()));
    }

    @Test
    void additionalSameProductAdditionCreatesOneEventPerRequestRegardlessOfQuantity() {
        Product product = product(100L);
        AtomicLong eventIds = new AtomicLong(400L);
        when(productRepository.findByIdAndUserIdForUpdate(100L, 1L)).thenReturn(Optional.of(product));
        when(acquisitionEventRepository.save(any(AcquisitionEvent.class))).thenAnswer(invocation -> {
            AcquisitionEvent event = invocation.getArgument(0);
            ReflectionTestUtils.setField(event, "id", eventIds.getAndIncrement());
            return event;
        });
        when(productUnitRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<ProductUnitResponse> repurchasedUnits = productService.addProductUnits(1L, 100L, bulkRequest(3, true));
        List<ProductUnitResponse> regularUnits = productService.addProductUnits(1L, 100L, bulkRequest(2, false));

        ArgumentCaptor<AcquisitionEvent> eventCaptor = ArgumentCaptor.forClass(AcquisitionEvent.class);
        ArgumentCaptor<Iterable<ProductUnit>> unitCaptor = ArgumentCaptor.forClass(Iterable.class);
        verify(acquisitionEventRepository, org.mockito.Mockito.times(2)).save(eventCaptor.capture());
        verify(productUnitRepository, org.mockito.Mockito.times(2)).saveAll(unitCaptor.capture());
        assertThat(eventCaptor.getAllValues()).allSatisfy(event -> assertThat(event.getType()).isEqualTo(AcquisitionEventType.ADDITIONAL));
        assertThat(eventCaptor.getAllValues()).extracting(AcquisitionEvent::isCountsAsRepurchase)
            .containsExactly(true, false);
        assertThat(repurchasedUnits).extracting(ProductUnitResponse::isExplicitRepurchase).containsOnly(true);
        assertThat(regularUnits).extracting(ProductUnitResponse::isExplicitRepurchase).containsOnly(false);
        List<ProductUnit> createdUnits = new java.util.ArrayList<>();
        unitCaptor.getAllValues().forEach(units -> units.forEach(createdUnits::add));
        assertThat(createdUnits).extracting(ProductUnit::getAcquisitionEvent).containsExactly(
            eventCaptor.getAllValues().get(0),
            eventCaptor.getAllValues().get(0),
            eventCaptor.getAllValues().get(0),
            eventCaptor.getAllValues().get(1),
            eventCaptor.getAllValues().get(1)
        );
    }

    @Test
    void deletingTheLastUnitRemovesItsEmptyAcquisitionEvent() {
        Product product = product(100L);
        AcquisitionEvent additional = event(product, 400L, AcquisitionEventType.ADDITIONAL);
        ProductUnit unit = new ProductUnit(LocalDate.of(2027, 12, 31), UsageStatus.UNOPENED, null, null, null);
        ReflectionTestUtils.setField(unit, "id", 500L);
        product.addUnit(unit);
        unit.assignAcquisitionEvent(additional);
        product.selectFeaturedUnit(unit);
        when(productUnitRepository.findByIdAndProductUserId(500L, 1L)).thenReturn(Optional.of(unit));
        when(productUnitRepository.countByAcquisitionEventId(400L)).thenReturn(0L);

        productService.deleteProductUnit(1L, 500L);

        verify(productUnitRepository).flush();
        verify(acquisitionEventRepository).delete(additional);
        assertThat(product.getUnits()).doesNotContain(unit);
        assertThat(unit.getProduct()).isNull();
        assertThat(product.getFeaturedProductUnitId()).isNull();
    }

    @Test
    void selectingFeaturedUnitPersistsTheSelectedUnitOnItsProduct() {
        Product product = product(100L);
        ProductUnit first = unit(product, 500L);
        ProductUnit second = unit(product, 501L);
        when(productRepository.findByIdAndUserIdForUpdate(100L, 1L)).thenReturn(Optional.of(product));

        ProductDetailResponse response = productService.selectFeaturedProductUnit(1L, 100L, 501L);

        assertThat(product.getFeaturedProductUnitId()).isEqualTo(501L);
        assertThat(response.featuredProductUnitId()).isEqualTo(501L);
        assertThat(response.nearestExpirationDate()).isEqualTo(second.getExpirationDate());
        assertThat(response.units()).extracting(ProductUnitResponse::id).containsExactly(first.getId(), second.getId());
    }

    @Test
    void selectingAnotherProductsUnitIsRejected() {
        Product product = product(100L);
        Product otherProduct = product(101L);
        unit(otherProduct, 501L);
        when(productRepository.findByIdAndUserIdForUpdate(100L, 1L)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> productService.selectFeaturedProductUnit(1L, 100L, 501L))
            .isInstanceOf(ProductUnitNotFoundException.class);
    }

    private ProductUnitRequest unitRequest() {
        return new ProductUnitRequest(LocalDate.of(2027, 12, 31), UsageStatus.UNOPENED, null, null, null);
    }

    private ProductUnitBulkCreateRequest bulkRequest(int quantity, boolean countsAsRepurchase) {
        return new ProductUnitBulkCreateRequest(
            LocalDate.of(2027, 12, 31),
            quantity,
            UsageStatus.UNOPENED,
            null,
            null,
            null,
            countsAsRepurchase
        );
    }

    private Product product(Long id) {
        Product product = new Product(
            new User("owner@example.com", "password", "owner", LoginType.LOCAL),
            activeCategory(1L, "Base"),
            ProductType.NORMAL,
            "Brand",
            "Product",
            null,
            null,
            null,
            null,
            null
        );
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    private AcquisitionEvent event(Product product, Long id, AcquisitionEventType type) {
        AcquisitionEvent event = switch (type) {
            case INITIAL -> AcquisitionEvent.initial(product);
            case ADDITIONAL -> AcquisitionEvent.additional(product, false);
            case LEGACY -> AcquisitionEvent.legacy(product);
        };
        ReflectionTestUtils.setField(event, "id", id);
        return event;
    }

    private ProductUnit unit(Product product, Long id) {
        ProductUnit unit = new ProductUnit(LocalDate.of(2027, 12, 31), UsageStatus.UNOPENED, null, null, null);
        ReflectionTestUtils.setField(unit, "id", id);
        product.addUnit(unit);
        return unit;
    }

    private Category activeCategory(Long id, String name) {
        Category category = mock(Category.class);
        when(category.getId()).thenReturn(id);
        when(category.getName()).thenReturn(name);
        when(category.isActive()).thenReturn(true);
        return category;
    }
}
