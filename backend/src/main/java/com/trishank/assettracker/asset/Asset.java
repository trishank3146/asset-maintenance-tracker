package com.trishank.assettracker.asset;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A physical asset that needs maintenance, for example an HVAC unit or a generator. */
@Entity
@Table(name = "assets")
public class Asset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique label printed on the asset, e.g. HVAC-0001. */
    @Column(name = "asset_tag", nullable = false, unique = true, length = 30)
    private String assetTag;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AssetType type;

    @Column(nullable = false, length = 120)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AssetStatus status = AssetStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Criticality criticality;

    @Column(name = "install_date")
    private LocalDate installDate;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Asset() {
        // required by JPA
    }

    public Asset(String assetTag, String name, AssetType type, String location, Criticality criticality,
                 LocalDate installDate, LocalDateTime createdAt) {
        this.assetTag = assetTag;
        this.name = name;
        this.type = type;
        this.location = location;
        this.criticality = criticality;
        this.installDate = installDate;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getAssetTag() { return assetTag; }
    public String getName() { return name; }
    public AssetType getType() { return type; }
    public String getLocation() { return location; }
    public AssetStatus getStatus() { return status; }
    public Criticality getCriticality() { return criticality; }
    public LocalDate getInstallDate() { return installDate; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setId(Long id) { this.id = id; }
    public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
    public void setName(String name) { this.name = name; }
    public void setType(AssetType type) { this.type = type; }
    public void setLocation(String location) { this.location = location; }
    public void setStatus(AssetStatus status) { this.status = status; }
    public void setCriticality(Criticality criticality) { this.criticality = criticality; }
    public void setInstallDate(LocalDate installDate) { this.installDate = installDate; }
}
