package com.sahyadri.claimflow.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "claim")
public class Claim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "claim_id")
    private Long claimId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "claim_number", length = 80)
    private String claimNumber;

    @Column(name = "policy_number", nullable = false, length = 80)
    private String policyNumber;

    @Column(name = "vehicle_reg_no", nullable = false, length = 40)
    private String vehicleRegNo;

    @Column(name = "date_of_loss", nullable = false)
    private LocalDate dateOfLoss;

    @Column(name = "reported_at", nullable = false)
    private OffsetDateTime reportedAt;

    @Column(name = "current_stage", nullable = false, length = 40)
    private String currentStage;

    @Column(name = "claim_type", nullable = false, length = 40)
    private String claimType = "OWN_DAMAGE";

    @Column(name = "idv_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal idvAmount;

    @Column(name = "assessed_parts_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal assessedPartsAmount = BigDecimal.ZERO;

    @Column(name = "depreciation_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal depreciationAmount = BigDecimal.ZERO;

    @Column(name = "labour_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal labourAmount = BigDecimal.ZERO;

    @Column(name = "excess_deducted_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal excessDeductedAmount = BigDecimal.ZERO;

    @Column(name = "approved_payout_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal approvedPayoutAmount = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public Long getClaimId() { return claimId; }
    public void setClaimId(Long claimId) { this.claimId = claimId; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }

    public String getClaimNumber() { return claimNumber; }
    public void setClaimNumber(String claimNumber) { this.claimNumber = claimNumber; }

    public String getPolicyNumber() { return policyNumber; }
    public void setPolicyNumber(String policyNumber) { this.policyNumber = policyNumber; }

    public String getVehicleRegNo() { return vehicleRegNo; }
    public void setVehicleRegNo(String vehicleRegNo) { this.vehicleRegNo = vehicleRegNo; }

    public LocalDate getDateOfLoss() { return dateOfLoss; }
    public void setDateOfLoss(LocalDate dateOfLoss) { this.dateOfLoss = dateOfLoss; }

    public OffsetDateTime getReportedAt() { return reportedAt; }
    public void setReportedAt(OffsetDateTime reportedAt) { this.reportedAt = reportedAt; }

    public String getCurrentStage() { return currentStage; }
    public void setCurrentStage(String currentStage) { this.currentStage = currentStage; }

    public BigDecimal getIdvAmount() { return idvAmount; }
    public void setIdvAmount(BigDecimal idvAmount) { this.idvAmount = idvAmount; }

    public BigDecimal getAssessedPartsAmount() { return assessedPartsAmount; }
    public void setAssessedPartsAmount(BigDecimal assessedPartsAmount) { this.assessedPartsAmount = assessedPartsAmount; }

    public BigDecimal getDepreciationAmount() { return depreciationAmount; }
    public void setDepreciationAmount(BigDecimal depreciationAmount) { this.depreciationAmount = depreciationAmount; }

    public BigDecimal getLabourAmount() { return labourAmount; }
    public void setLabourAmount(BigDecimal labourAmount) { this.labourAmount = labourAmount; }

    public BigDecimal getExcessDeductedAmount() { return excessDeductedAmount; }
    public void setExcessDeductedAmount(BigDecimal excessDeductedAmount) { this.excessDeductedAmount = excessDeductedAmount; }

    public BigDecimal getApprovedPayoutAmount() { return approvedPayoutAmount; }
    public void setApprovedPayoutAmount(BigDecimal approvedPayoutAmount) { this.approvedPayoutAmount = approvedPayoutAmount; }

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }

    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }

    public String getClaimType() { return claimType; }
    public void setClaimType(String claimType) { this.claimType = claimType; }
}