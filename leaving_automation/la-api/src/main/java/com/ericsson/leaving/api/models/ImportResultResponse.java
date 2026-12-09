package com.ericsson.leaving.api.models;

import java.util.List;

public class ImportResultResponse<T> {
    private List<T> importResults;

    private List<RowError> errors;

    public List<T> getImportResults() {
        return importResults;
    }

    public void setImportResults(List<T> importResults) {
        this.importResults = importResults;
    }

    public List<RowError> getErrors() {
        return errors;
    }

    public void setErrors(List<RowError> errors) {
        this.errors = errors;
    }
}
