package com.beautyshelf.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "admin_audit_logs")
public class AdminAuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 100) private String actorName;
    @Column(nullable = false, length = 255) private String actorEmail;
    @Column(nullable = false, length = 30) private String area;
    @Column(nullable = false, length = 100) private String action;
    @Column(nullable = false, length = 255) private String target;
    @Column(length = 1000) private String detail;
    @Column(nullable = false) private LocalDateTime createdAt;

    protected AdminAuditLog() { }
    public AdminAuditLog(String actorName, String actorEmail, String area, String action, String target, String detail) {
        this.actorName = actorName; this.actorEmail = actorEmail; this.area = area; this.action = action;
        this.target = target; this.detail = detail; this.createdAt = LocalDateTime.now();
    }
    public Long getId() { return id; }
    public String getActorName() { return actorName; }
    public String getActorEmail() { return actorEmail; }
    public String getArea() { return area; }
    public String getAction() { return action; }
    public String getTarget() { return target; }
    public String getDetail() { return detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
