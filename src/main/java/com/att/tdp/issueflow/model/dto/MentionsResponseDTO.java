package com.att.tdp.issueflow.model.dto;

import java.util.List;

public class MentionsResponseDTO {

    private List<CommentDTO> data;
    private long total;
    private int page;

    public MentionsResponseDTO() {
    }

    public MentionsResponseDTO(List<CommentDTO> data, long total, int page) {
        this.data = data;
        this.total = total;
        this.page = page;
    }

    public List<CommentDTO> getData() {
        return data;
    }

    public long getTotal() {
        return total;
    }

    public int getPage() {
        return page;
    }

    public void setData(List<CommentDTO> data) {
        this.data = data;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public void setPage(int page) {
        this.page = page;
    }
}