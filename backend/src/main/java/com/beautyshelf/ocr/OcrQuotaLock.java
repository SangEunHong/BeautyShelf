package com.beautyshelf.ocr;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ocr_quota_lock")
class OcrQuotaLock {
    @Id
    private Long id;

    protected OcrQuotaLock() { }
}
