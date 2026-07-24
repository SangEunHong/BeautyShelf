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
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "acquisition_events")
public class AcquisitionEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private AcquisitionEventType type;

    @Column(name = "counts_as_repurchase", nullable = false)
    private boolean countsAsRepurchase;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected AcquisitionEvent() {
    }

    private AcquisitionEvent(Product product, AcquisitionEventType type, boolean countsAsRepurchase) {
        this.product = product;
        this.type = type;
        if (countsAsRepurchase && type != AcquisitionEventType.ADDITIONAL) {
            throw new IllegalArgumentException("Only ADDITIONAL events can count as repurchases.");
        }
        this.countsAsRepurchase = countsAsRepurchase;
    }

    public static AcquisitionEvent initial(Product product) {
        return new AcquisitionEvent(product, AcquisitionEventType.INITIAL, false);
    }

    public static AcquisitionEvent additional(Product product, boolean countsAsRepurchase) {
        return new AcquisitionEvent(product, AcquisitionEventType.ADDITIONAL, countsAsRepurchase);
    }

    public static AcquisitionEvent legacy(Product product) {
        return new AcquisitionEvent(product, AcquisitionEventType.LEGACY, false);
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public AcquisitionEventType getType() {
        return type;
    }

    public boolean isCountsAsRepurchase() {
        return countsAsRepurchase;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
