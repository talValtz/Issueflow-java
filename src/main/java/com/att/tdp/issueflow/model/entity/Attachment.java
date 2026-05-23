package com.att.tdp.issueflow.model.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "attachments")
public class Attachment extends BaseEntity {

    private Ticket ticket;
    private String filename;
    private String contentType;
    private long fileSize;
    private String storagePath;
    private boolean deleted = false;
    private LocalDateTime createdAt;

    public Attachment() {
    }

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", nullable = false)
    public Ticket getTicket() {
        return ticket;
    }

    @Column(nullable = false)
    public String getFilename() {
        return filename;
    }

    @Column(nullable = false)
    public String getContentType() {
        return contentType;
    }

    @Column(nullable = false)
    public long getFileSize() {
        return fileSize;
    }

    @Column(nullable = false)
    public String getStoragePath() {
        return storagePath;
    }

    @Column(nullable = false)
    public boolean isDeleted() {
        return deleted;
    }

    @Column(nullable = false, updatable = false)
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setTicket(Ticket ticket) {
        this.ticket = ticket;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}