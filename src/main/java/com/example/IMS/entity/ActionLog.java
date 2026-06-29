package com.example.IMS.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity
@Table(name = "action_logs")
public class ActionLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long actionGroupId;

    @Column(nullable = false, length = 30)
    private String actionType;

    @Column(nullable = false, length = 100)
    private String targetTable;

    private Long targetId;

    @Lob
    private String beforeDataJson;

    @Lob
    private String afterDataJson;

    @Column(nullable = false)
    private boolean undoable;

    private LocalDateTime undoneAt;

    private Long undoneBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private Long createdBy;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private Long updatedBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getActionGroupId() { return actionGroupId; }
    public void setActionGroupId(Long actionGroupId) { this.actionGroupId = actionGroupId; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getBeforeDataJson() { return beforeDataJson; }
    public void setBeforeDataJson(String beforeDataJson) { this.beforeDataJson = beforeDataJson; }
    public String getAfterDataJson() { return afterDataJson; }
    public void setAfterDataJson(String afterDataJson) { this.afterDataJson = afterDataJson; }
    public boolean isUndoable() { return undoable; }
    public void setUndoable(boolean undoable) { this.undoable = undoable; }
    public LocalDateTime getUndoneAt() { return undoneAt; }
    public void setUndoneAt(LocalDateTime undoneAt) { this.undoneAt = undoneAt; }
    public Long getUndoneBy() { return undoneBy; }
    public void setUndoneBy(Long undoneBy) { this.undoneBy = undoneBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
}
