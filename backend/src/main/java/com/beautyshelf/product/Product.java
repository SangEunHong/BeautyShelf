package com.beautyshelf.product;

import com.beautyshelf.category.Category;
import com.beautyshelf.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_type", nullable = false, length = 30)
    private ProductType productType;

    @Column(length = 100)
    private String brand;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "shade_name", length = 100)
    private String shadeName;

    @Column(name = "period_after_opening_months")
    private Integer periodAfterOpeningMonths;

    @Column(name = "default_price", precision = 12, scale = 2)
    private BigDecimal defaultPrice;

    @Column(name = "default_storage_location", length = 100)
    private String defaultStorageLocation;

    @Column(columnDefinition = "TEXT")
    private String memo;

    @Column(name = "image_url", length = 1000)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "image_source_type", length = 30)
    private ProductImageSourceType imageSourceType;

    @Column(name = "image_source_url", length = 1000)
    private String imageSourceUrl;

    @Column(name = "image_product_id", length = 100)
    private String imageProductId;

    @Column(name = "featured_product_unit_id")
    private Long featuredProductUnitId;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductUnit> units = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AcquisitionEvent> acquisitionEvents = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Product() {
    }

    public Product(
        User user,
        Category category,
        ProductType productType,
        String brand,
        String productName,
        String shadeName,
        Integer periodAfterOpeningMonths,
        BigDecimal defaultPrice,
        String defaultStorageLocation,
        String memo
    ) {
        this.user = user;
        this.category = category;
        this.productType = productType;
        this.brand = brand;
        this.productName = productName;
        this.shadeName = shadeName;
        this.periodAfterOpeningMonths = periodAfterOpeningMonths;
        this.defaultPrice = defaultPrice;
        this.defaultStorageLocation = defaultStorageLocation;
        this.memo = memo;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Category getCategory() {
        return category;
    }

    public ProductType getProductType() {
        return productType;
    }

    public String getBrand() {
        return brand;
    }

    public String getProductName() {
        return productName;
    }

    public String getShadeName() {
        return shadeName;
    }

    public Integer getPeriodAfterOpeningMonths() {
        return periodAfterOpeningMonths;
    }

    public BigDecimal getDefaultPrice() {
        return defaultPrice;
    }

    public String getDefaultStorageLocation() {
        return defaultStorageLocation;
    }

    public String getMemo() {
        return memo;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public ProductImageSourceType getImageSourceType() {
        return imageSourceType;
    }

    public String getImageSourceUrl() {
        return imageSourceUrl;
    }

    public String getImageProductId() {
        return imageProductId;
    }

    public Long getFeaturedProductUnitId() {
        return featuredProductUnitId;
    }

    public List<ProductUnit> getUnits() {
        return units;
    }

    public List<AcquisitionEvent> getAcquisitionEvents() {
        return acquisitionEvents;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void addUnit(ProductUnit unit) {
        units.add(unit);
        unit.assignProduct(this);
    }

    public void removeUnit(ProductUnit unit) {
        units.remove(unit);
        unit.assignProduct(null);
    }

    public void selectFeaturedUnit(ProductUnit unit) {
        if (unit == null || unit.getProduct() != this || unit.getId() == null) {
            throw new IllegalArgumentException("The featured product unit must belong to this product.");
        }
        featuredProductUnitId = unit.getId();
    }

    public void clearFeaturedUnitIfMatches(Long unitId) {
        if (unitId != null && unitId.equals(featuredProductUnitId)) {
            featuredProductUnitId = null;
        }
    }

    public void addAcquisitionEvent(AcquisitionEvent acquisitionEvent) {
        acquisitionEvents.add(acquisitionEvent);
    }

    public void update(
        Category category,
        ProductType productType,
        String brand,
        String productName,
        String shadeName,
        Integer periodAfterOpeningMonths,
        BigDecimal defaultPrice,
        String defaultStorageLocation,
        String memo
    ) {
        this.category = category;
        this.productType = productType;
        this.brand = brand;
        this.productName = productName;
        this.shadeName = shadeName;
        this.periodAfterOpeningMonths = periodAfterOpeningMonths;
        this.defaultPrice = defaultPrice;
        this.defaultStorageLocation = defaultStorageLocation;
        this.memo = memo;
    }

    public void updateImage(
        String imageUrl,
        ProductImageSourceType imageSourceType,
        String imageSourceUrl,
        String imageProductId
    ) {
        this.imageUrl = imageUrl;
        this.imageSourceType = imageSourceType;
        this.imageSourceUrl = imageSourceUrl;
        this.imageProductId = imageProductId;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
