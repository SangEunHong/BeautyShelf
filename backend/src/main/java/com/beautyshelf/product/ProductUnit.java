package com.beautyshelf.product;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "product_units")
public class ProductUnit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acquisition_event_id", nullable = false)
    private AcquisitionEvent acquisitionEvent;

    @Column(name = "expiration_date", nullable = false)
    private LocalDate expirationDate;

    @Column(name = "registered_date", nullable = false, updatable = false)
    private LocalDate registeredDate;

    @Column(name = "opened_date")
    private LocalDate openedDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "usage_status", nullable = false, length = 30)
    private UsageStatus usageStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "usage_deadline_policy", nullable = false, length = 30)
    private UsageDeadlinePolicy usageDeadlinePolicy = UsageDeadlinePolicy.RECOMMENDED_DATE;

    @Column(name = "usage_deadline_selected_at")
    private LocalDateTime usageDeadlineSelectedAt;

    @Column(name = "storage_location", length = 100)
    private String storageLocation;

    @Column(columnDefinition = "TEXT")
    private String memo;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected ProductUnit() {
    }

    public ProductUnit(LocalDate expirationDate, String storageLocation, String memo) {
        this(expirationDate, UsageStatus.UNOPENED, null, storageLocation, memo);
    }

    public ProductUnit(
        LocalDate expirationDate,
        UsageStatus usageStatus,
        LocalDate openedDate,
        String storageLocation,
        String memo
    ) {
        this.expirationDate = expirationDate;
        this.storageLocation = storageLocation;
        this.memo = memo;
        applyInitialStatus(usageStatus, openedDate);
    }

    void assignProduct(Product product) {
        this.product = product;
    }

    void assignAcquisitionEvent(AcquisitionEvent acquisitionEvent) {
        this.acquisitionEvent = acquisitionEvent;
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public AcquisitionEvent getAcquisitionEvent() {
        return acquisitionEvent;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    public LocalDate getRegisteredDate() {
        return registeredDate;
    }

    public LocalDate getOpenedDate() {
        return openedDate;
    }

    public UsageStatus getUsageStatus() {
        return usageStatus;
    }

    public UsageDeadlinePolicy getUsageDeadlinePolicy() {
        return usageDeadlinePolicy;
    }

    public LocalDateTime getUsageDeadlineSelectedAt() {
        return usageDeadlineSelectedAt;
    }

    public String getStorageLocation() {
        return storageLocation;
    }

    public String getMemo() {
        return memo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void update(LocalDate expirationDate, UsageStatus usageStatus, String storageLocation, String memo) {
        this.expirationDate = expirationDate;
        this.usageStatus = usageStatus;
        this.storageLocation = storageLocation;
        this.memo = memo;
    }

    public UsageStatus open(LocalDate openedDate) {
        if (usageStatus != UsageStatus.UNOPENED) {
            throw new IllegalArgumentException("Only UNOPENED units can be opened.");
        }

        UsageStatus previousStatus = usageStatus;
        this.openedDate = openedDate;
        this.usageStatus = UsageStatus.IN_USE;
        return previousStatus;
    }

    private void applyInitialStatus(UsageStatus requestedStatus, LocalDate requestedOpenedDate) {
        UsageStatus initialStatus = requestedStatus == null ? UsageStatus.UNOPENED : requestedStatus;

        if (initialStatus == UsageStatus.UNOPENED) {
            usageStatus = UsageStatus.UNOPENED;
            openedDate = null;
            return;
        }

        if (initialStatus == UsageStatus.IN_USE) {
            if (requestedOpenedDate == null) {
                throw new IllegalArgumentException("openedDate is required when usageStatus is IN_USE.");
            }
            usageStatus = UsageStatus.IN_USE;
            openedDate = requestedOpenedDate;
            return;
        }

        throw new IllegalArgumentException("Only UNOPENED or IN_USE can be used for new product units.");
    }

    public UsageStatus finish() {
        validateCompletableStatus("finished");
        UsageStatus previousStatus = usageStatus;
        usageStatus = UsageStatus.FINISHED;
        return previousStatus;
    }

    public UsageStatus discard() {
        validateCompletableStatus("discarded");
        UsageStatus previousStatus = usageStatus;
        usageStatus = UsageStatus.DISCARDED;
        return previousStatus;
    }

    public void useUntilExpiration() {
        if (usageStatus != UsageStatus.UNOPENED && usageStatus != UsageStatus.IN_USE) {
            throw new IllegalStateException("Completed product units cannot change their usage deadline.");
        }
        if (expirationDate == null) {
            throw new IllegalStateException("An expiration date is required to continue using this product.");
        }
        if (usageDeadlinePolicy == UsageDeadlinePolicy.EXPIRATION_DATE) {
            return;
        }

        usageDeadlinePolicy = UsageDeadlinePolicy.EXPIRATION_DATE;
        usageDeadlineSelectedAt = LocalDateTime.now();
    }

    public void useRecommendedDate() {
        if (usageStatus != UsageStatus.UNOPENED && usageStatus != UsageStatus.IN_USE) {
            throw new IllegalStateException("Completed product units cannot change their usage deadline.");
        }
        if (usageDeadlinePolicy == UsageDeadlinePolicy.RECOMMENDED_DATE) {
            return;
        }

        usageDeadlinePolicy = UsageDeadlinePolicy.RECOMMENDED_DATE;
        usageDeadlineSelectedAt = LocalDateTime.now();
    }

    private void validateCompletableStatus(String actionName) {
        if (usageStatus != UsageStatus.UNOPENED && usageStatus != UsageStatus.IN_USE) {
            throw new IllegalArgumentException("Only UNOPENED or IN_USE units can be " + actionName + ".");
        }
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
        registeredDate = LocalDate.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
