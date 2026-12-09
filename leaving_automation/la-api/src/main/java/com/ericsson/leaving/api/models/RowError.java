package com.ericsson.leaving.api.models;

import java.util.ArrayList;
import java.util.List;

public class RowError {
    private final int rowIndex;
    private List<ValueError> valueErrors = new ArrayList<>();

    public RowError(int rowIndex) {
        this.rowIndex = rowIndex;
    }

    public int getRowIndex() {
        return rowIndex;
    }

    public List<ValueError> getValueErrors() {
        return valueErrors;
    }

    public void setValueErrors(List<ValueError> valueErrors) {
        this.valueErrors = valueErrors;
    }

    public RowError addValueError(ValueError error) {
        this.valueErrors.add(error);
        return this;
    }

    public RowError addValueError(String fieldName, String message) {
        this.valueErrors.add(new ValueError(fieldName, message));
        return this;
    }

    public boolean hasError() {
        return !this.valueErrors.isEmpty();
    }

    public static class ValueError {
        private String fieldName;
        private String message;

        public ValueError(String fieldName, String message) {
            this.fieldName = fieldName;
            this.message = message;
        }

        public String getFieldName() {
            return fieldName;
        }

        public void setFieldName(String fieldName) {
            this.fieldName = fieldName;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}
