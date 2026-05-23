package com.att.tdp.issueflow.model.dto;

import java.util.List;

public class ImportTicketsResultDTO {

    private int created;
    private int failed;
    private List<String> errors;

    public ImportTicketsResultDTO() {
    }

    public ImportTicketsResultDTO(int created, int failed, List<String> errors) {
        this.created = created;
        this.failed = failed;
        this.errors = errors;
    }

    public int getCreated() {
        return created;
    }

    public int getFailed() {
        return failed;
    }

    public List<String> getErrors() {
        return errors;
    }

    public void setCreated(int created) {
        this.created = created;
    }

    public void setFailed(int failed) {
        this.failed = failed;
    }

    public void setErrors(List<String> errors) {
        this.errors = errors;
    }
}