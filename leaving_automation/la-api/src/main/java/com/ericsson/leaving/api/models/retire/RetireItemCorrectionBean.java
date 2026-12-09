package com.ericsson.leaving.api.models.retire;

import java.sql.Date;

import org.springframework.format.annotation.DateTimeFormat;

import com.fasterxml.jackson.annotation.JsonProperty;

// Body of the admin correction endpoints on /retire/items. Each endpoint reads the fields it owns:
// actual-date takes actualRetireDate, fesco-result takes fescoReviewResult and the optional comment.
// The accepted values are checked by the service against the item's own record, not by annotations.
public class RetireItemCorrectionBean {
    @DateTimeFormat(pattern = "yyyy-MM-dd", fallbackPatterns = "yyyy/M/d")
    @JsonProperty
    private Date actualRetireDate;

    @JsonProperty
    private String fescoReviewResult;

    @JsonProperty
    private String comment;

    public Date getActualRetireDate() {
        return actualRetireDate;
    }

    public void setActualRetireDate(Date actualRetireDate) {
        this.actualRetireDate = actualRetireDate;
    }

    public String getFescoReviewResult() {
        return fescoReviewResult;
    }

    public void setFescoReviewResult(String fescoReviewResult) {
        this.fescoReviewResult = fescoReviewResult;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
