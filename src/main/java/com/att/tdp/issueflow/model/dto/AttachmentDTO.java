package com.att.tdp.issueflow.model.dto;

import com.att.tdp.issueflow.model.entity.Attachment;

public class AttachmentDTO {

    private String id;
    private String ticketId;
    private String filename;
    private String contentType;

    public AttachmentDTO() {
    }

    public AttachmentDTO(Attachment attachment) {
        this.id = attachment.getId();
        this.ticketId = attachment.getTicket().getId();
        this.filename = attachment.getFilename();
        this.contentType = attachment.getContentType();
    }

    public String getId() {
        return id;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getFilename() {
        return filename;
    }

    public String getContentType() {
        return contentType;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setTicketId(String ticketId) {
        this.ticketId = ticketId;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }
}