package com.jambridge.collaboration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

@Entity
@Table(
        name = "opportunity_role_requirements",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_opp_role_req",
                columnNames = {"opportunity_id", "musical_role"}
        )
)
public class OpportunityRoleRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opportunity_id", nullable = false)
    private Opportunity opportunity;

    @Column(name = "musical_role", nullable = false, length = 80)
    private String musicalRole;

    @Column(name = "open_positions", nullable = false)
    private int openPositions;

    @Column(name = "filled_positions", nullable = false)
    private int filledPositions = 0;

    protected OpportunityRoleRequirement() {
    }

    public OpportunityRoleRequirement(String musicalRole, int openPositions) {
        this.musicalRole = musicalRole;
        this.openPositions = openPositions;
    }

    public boolean hasRemainingPositions() {
        return filledPositions < openPositions;
    }

    public int getRemainingPositions() {
        return Math.max(openPositions - filledPositions, 0);
    }

    public void incrementFilledPositions() {
        if (!hasRemainingPositions()) {
            throw new IllegalStateException("No remaining positions for role " + musicalRole);
        }
        this.filledPositions += 1;
    }

    void setOpportunity(Opportunity opportunity) {
        this.opportunity = opportunity;
    }

    public UUID getId() {
        return id;
    }

    public Opportunity getOpportunity() {
        return opportunity;
    }

    public String getMusicalRole() {
        return musicalRole;
    }

    public void setMusicalRole(String musicalRole) {
        this.musicalRole = musicalRole;
    }

    public int getOpenPositions() {
        return openPositions;
    }

    public void setOpenPositions(int openPositions) {
        this.openPositions = openPositions;
    }

    public int getFilledPositions() {
        return filledPositions;
    }
}
