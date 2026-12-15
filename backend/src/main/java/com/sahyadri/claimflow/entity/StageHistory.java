package com.sahyadri.claimflow.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "stage_history")
public class StageHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "stage_history_id")
    private Long stageHistoryId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    @Column(name = "from_stage", length = 40)
    private String fromStage;

    @Column(name = "to_stage", nullable = false, length = 40)
    private String toStage;

    @Column(name = "changed_by_user_id")
    private Long changedByUserId;

    @Column(name = "remarks", columnDefinition = "text")
    private String remarks;

    @Column(name = "changed_at", nullable = false)
    private OffsetDateTime changedAt;

    public Long getStageHistoryId() { return stageHistoryId; }
    public void setStageHistoryId(Long stageHistoryId) { this.stageHistoryId = stageHistoryId; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getClaimId() { return claimId; }
    public void setClaimId(Long claimId) { this.claimId = claimId; }

    public String getFromStage() { return fromStage; }
    public void setFromStage(String fromStage) { this.fromStage = fromStage; }

    public String getToStage() { return toStage; }
    public void setToStage(String toStage) { this.toStage = toStage; }

    public Long getChangedByUserId() { return changedByUserId; }
    public void setChangedByUserId(Long changedByUserId) { this.changedByUserId = changedByUserId; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public OffsetDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(OffsetDateTime changedAt) { this.changedAt = changedAt; }
}
